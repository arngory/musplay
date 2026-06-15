package my.polik.musplay.service

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import my.polik.musplay.complication.MainComplicationService
import my.polik.musplay.tile.MainTileService

// ForwardingPlayer/AudioOffloadPreferences are marked @UnstableApi in media3 1.10 —
// a conscious opt-in.
@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {

    var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Initialize ExoPlayer with audio attributes for music
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // WAKE_MODE_LOCAL keeps a partial wake lock while playing: without it the
        // watch CPU throttles in doze and the audio pipeline underruns (crackling /
        // pitch warble after the app sits in the background for a while).
        // The AudioTrack buffer is the default: an experiment with a larger one
        // (600ms–1s) lengthened the "fast catch-up" after QEMU-audio sleep (the
        // HAL flushes the accumulated buffer in one jerk). Stock settings =
        // the behavior of regular players on real hardware.
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        exoPlayer = player

        // Audio offload: decoding moves to the DSP and the watch CPU sleeps
        // during playback — the key battery win on Wear. If the hardware can't
        // offload (the emulator can't), ExoPlayer falls back to the regular path
        // on its own; we don't require speed-change support, and at speed != 1
        // offload is simply not used.
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(
                AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
                    .build()
            )
            .build()

        // Saved playback speed (the Playback screen in settings).
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1f)
        if (savedSpeed != 1f) {
            player.setPlaybackSpeed(savedSpeed)
        }

        // Tiles/complications mirror the playback state — poke them on every
        // track/state change so they stay current in real time.
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                requestSurfacesUpdate()
                // Sleep timer "until end of track": pause at the track boundary.
                if (sleepTimerState.value?.untilEndOfTrack == true) {
                    player.pause()
                    clearSleepTimer()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                requestSurfacesUpdate()
            }
        })

        // Create MediaSession (via FlushOnResumePlayer — see its kdoc)
        mediaSession = MediaSession.Builder(this, FlushOnResumePlayer(player))
            .build()

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                if (prefs.getBoolean(KEY_AUTOPLAY_ON_CONNECT, false)) {
                    val hasNewSink = addedDevices?.any {
                        it.isSink && (it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET)
                    } == true
                    if (hasNewSink) {
                        exoPlayer?.play()
                    }
                }
            }
        }, null)
    }

    /**
     * Any start of playback from a non-playing state goes through an audio-sink
     * flush (a pinpoint seek to the current position). Reason: AudioFlinger
     * puts the output into standby after only ~3s of silence (this also applies
     * to a track prepared during queue restore but never actually played); on a
     * device that has dozed the presentation position is stuck, and at start the
     * framework substitutes it with the wall clock ("device stall time corrected"
     * in the AudioTrack logs) — ExoPlayer's clock jumps forward, and the renderer
     * audibly "catches up" (a sped-up rasp). After a flush the timestamp base is
     * fresh — nothing to catch up to. The cost is tens of milliseconds for
     * re-running the decoder, imperceptible. The wrapper sits BELOW MediaSession,
     * so it covers all sources of play commands: our own UI, Bluetooth/AVRCP,
     * the system media controls.
     */
    private class FlushOnResumePlayer(player: Player) : ForwardingPlayer(player) {
        override fun play() {
            flushBeforeResume()
            super.play()
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                flushBeforeResume()
            }
            super.setPlayWhenReady(playWhenReady)
        }

        // On the emulator's QEMU audio the flush itself causes an audible frame
        // drop; on real hardware it doesn't — and that's where the flush is needed.
        private val isEmulator = Build.FINGERPRINT.contains("generic") ||
            Build.MODEL.contains("Emulator")

        private fun flushBeforeResume() {
            if (!playWhenReady && currentMediaItem != null && !isEmulator) {
                seekTo(currentMediaItemIndex, currentPosition)
            }
        }
    }

    private fun requestSurfacesUpdate() {
        runCatching {
            TileService.getUpdater(this).requestUpdate(MainTileService::class.java)
            ComplicationDataSourceUpdateRequester.create(
                this,
                ComponentName(this, MainComplicationService::class.java)
            ).requestUpdateAll()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var sleepTimerJob: Job? = null

    /** The active sleep timer (null — off); the timer screen's UI reads from here. */
    data class SleepTimer(
        val finishAtMs: Long? = null,
        val untilEndOfTrack: Boolean = false
    )

    /**
     * Sleep timer v2: an N-minute mode (with a smooth volume fade over the last
     * [SLEEP_FADE_MS]) or "until end of track" (pause at the track boundary —
     * see the listener in onCreate).
     */
    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        exoPlayer?.volume = 1f
        if (minutes <= 0) {
            clearSleepTimer()
            return
        }
        val finishAt = System.currentTimeMillis() + minutes * 60_000L
        _sleepTimerState.value = SleepTimer(finishAtMs = finishAt)
        sleepTimerJob = serviceScope.launch {
            while (true) {
                val remaining = finishAt - System.currentTimeMillis()
                if (remaining <= 0) break
                exoPlayer?.volume = sleepFadeVolume(remaining, SLEEP_FADE_MS)
                delay(remaining.coerceAtMost(FADE_STEP_MS))
            }
            exoPlayer?.pause()
            exoPlayer?.volume = 1f
            clearSleepTimer()
        }
    }

    fun setSleepUntilEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        exoPlayer?.volume = 1f
        _sleepTimerState.value = SleepTimer(untilEndOfTrack = true)
    }

    private fun clearSleepTimer() {
        _sleepTimerState.value = null
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        serviceScope.cancel()
        clearSleepTimer()
        instance = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val PREFS_NAME = "musplay_prefs"
        const val KEY_AUTOPLAY_ON_CONNECT = "autoplay_on_connect"
        const val KEY_PLAYBACK_SPEED = "playback_speed"
        const val KEY_HAPTICS_ENABLED = "haptics_enabled"

        private const val SLEEP_FADE_MS = 20_000L
        private const val FADE_STEP_MS = 500L

        var instance: MusicService? = null
            private set

        fun getPlayer(): ExoPlayer? = instance?.exoPlayer

        private val _sleepTimerState = MutableStateFlow<SleepTimer?>(null)
        val sleepTimerState: StateFlow<SleepTimer?> = _sleepTimerState.asStateFlow()

        /**
         * Fade volume: 1.0 until the fade starts, then linearly to 0 over the
         * last [fadeMs]. A pure function — covered by a unit test.
         */
        fun sleepFadeVolume(remainingMs: Long, fadeMs: Long): Float =
            (remainingMs.coerceAtLeast(0L).toFloat() / fadeMs).coerceAtMost(1f)
    }
}
