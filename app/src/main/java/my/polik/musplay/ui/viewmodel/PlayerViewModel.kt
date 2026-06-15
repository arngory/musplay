package my.polik.musplay.ui.viewmodel

import android.app.Application
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.palette.graphics.Palette
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import my.polik.musplay.data.local.MusicDatabase
import my.polik.musplay.data.local.TrackEntity
import my.polik.musplay.presentation.theme.toBackgroundTint
import my.polik.musplay.repository.MusicRepository
import my.polik.musplay.service.MusicService
import my.polik.musplay.service.PlayerConnection
import android.util.Log

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private var mediaController: MediaController? = null
    private var playerListener: Player.Listener? = null
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    data class PlaybackState(
        val currentTrack: TrackEntity? = null,
        val isPlaying: Boolean = false,
        // The intent to "play" (playWhenReady): unlike isPlaying it doesn't twitch
        // during buffering/track changes — we draw the Play/Pause icon from it so
        // it doesn't flicker on start.
        val playWhenReady: Boolean = false,
        val progress: Long = 0,
        val duration: Long = 0,
        val isBuffering: Boolean = false,
        val shuffleModeEnabled: Boolean = false,
        val repeatMode: Int = Player.REPEAT_MODE_OFF,
        val queue: List<TrackEntity> = emptyList(),
        val currentIndex: Int = -1,
        val backgroundColors: List<Color> = emptyList(),
        val playbackSpeed: Float = 1f
    )

    private val trackDao = MusicDatabase.getInstance(application).trackDao()
    private val repository = MusicRepository.getInstance(application)

    private var restored = false
    private var pendingRestoreTracks: List<TrackEntity>? = null

    /**
     * In-memory snapshot of the library keyed by uri. Kept up to date by a single
     * Room flow collector so that [updatePlaybackState] never has to touch the DB —
     * the old per-second full-table query was constant background CPU/IO churn in
     * the same process that renders audio.
     */
    private var tracksByUri: Map<String, TrackEntity> = emptyMap()

    private var progressTicker: Job? = null
    private var lastSavedPositionMs = Long.MIN_VALUE

    init {
        viewModelScope.launch {
            trackDao.getAllTracks().collect { tracks ->
                tracksByUri = tracks.associateBy { it.uri }
                updatePlaybackState()
            }
        }
        setupMediaController()
    }

    private fun setupMediaController() {
        // One MediaController per process (PlayerConnection): a recreated
        // ViewModel must attach to the existing controller, never build a new
        // one and re-drive restore over a playing player.
        val future = PlayerConnection.controllerFuture(getApplication())
        future.addListener({
            mediaController = runCatching { future.get() }.getOrNull() ?: return@addListener
            setupPlayerListener()
            updatePlaybackState()
            pendingRestoreTracks?.let { tracks ->
                pendingRestoreTracks = null
                if (!restored) {
                    restored = true
                    restoreQueue(tracks)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    private fun setupPlayerListener() {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlaybackState()
                if (isPlaying) startProgressTicker() else stopProgressTicker()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // The Play/Pause icon is tied to playWhenReady — update right away,
                // without waiting for the actual isPlaying (buffering/track change).
                updatePlaybackState()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                updatePlaybackState()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                countedUri = null
                updatePlaybackState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updatePlaybackState()
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                updatePlaybackState()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                updatePlaybackState()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                updatePlaybackState()
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                // Artwork is parsed by the extractor and can arrive after the
                // item transition — the palette has to pick it up then.
                updatePlaybackState()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w("PlayerViewModel", "Playback error, skipping track", error)
                skipUnplayableTrack()
            }
        }
        playerListener = listener
        mediaController?.addListener(listener)
        updatePlaybackState()
        if (mediaController?.isPlaying == true) startProgressTicker()
    }

    /**
     * Lightweight 1s position ticker, running only while something is actually
     * playing. State changes outside of playback (pause, seek, track change…)
     * arrive through [Player.Listener] callbacks instead of polling.
     */
    private fun startProgressTicker() {
        if (progressTicker?.isActive == true) return
        progressTicker = viewModelScope.launch {
            while (true) {
                updatePlaybackState()
                delay(1000)
            }
        }
    }

    private fun stopProgressTicker() {
        progressTicker?.cancel()
        progressTicker = null
    }

    /**
     * The current track failed to play (deleted/permission lost). Drop it from
     * the queue and continue with the next one instead of stopping dead.
     */
    private fun skipUnplayableTrack() {
        val player = mediaController ?: return
        val badIndex = player.currentMediaItemIndex
        if (player.mediaItemCount > 1) {
            player.removeMediaItem(badIndex)
            player.prepare()
            player.play()
        } else {
            player.clearMediaItems()
        }
        updatePlaybackState()
    }

    private fun updatePlaybackState() {
        val player = mediaController ?: return
        val uri = player.currentMediaItem?.mediaId

        val queue = (0 until player.mediaItemCount).mapNotNull { index ->
            tracksByUri[player.getMediaItemAt(index).mediaId]
        }

        _playbackState.value = _playbackState.value.copy(
            currentTrack = uri?.let { tracksByUri[it] },
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            progress = player.currentPosition,
            duration = player.duration,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            shuffleModeEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = queue,
            currentIndex = player.currentMediaItemIndex,
            playbackSpeed = player.playbackParameters.speed
        )

        updateBackgroundPalette(uri, player.mediaMetadata.artworkData)
        savePositionThrottled(player, uri)
        countPlayIfDue(player, uri)
    }

    /**
     * Play statistics: a track counts as "played" once its position passes
     * min(30s, half the duration) while actually playing — at most once per
     * playthrough ([countedUri] resets on item transition, so a track on
     * repeat counts every loop).
     */
    private var countedUri: String? = null

    private fun countPlayIfDue(player: Player, uri: String?) {
        if (uri == null || !player.isPlaying || uri == countedUri) return
        val duration = player.duration
        if (duration <= 0) return
        val threshold = kotlin.math.min(PLAY_COUNT_THRESHOLD_MS, duration / 2)
        if (player.currentPosition >= threshold) {
            countedUri = uri
            viewModelScope.launch(Dispatchers.IO) {
                trackDao.incrementPlayCount(uri, System.currentTimeMillis())
            }
        }
    }

    /**
     * Persists the resume position at most every [SAVE_POSITION_INTERVAL_MS]
     * (plus immediately on pause) instead of on every state update.
     */
    private fun savePositionThrottled(player: Player, uri: String?) {
        if (uri == null || player.duration <= 0) return
        val position = player.currentPosition
        val farEnough = kotlin.math.abs(position - lastSavedPositionMs) >= SAVE_POSITION_INTERVAL_MS
        if (farEnough || !player.isPlaying) {
            lastSavedPositionMs = position
            repository.saveLastPlayback(uri, position)
            // Per-track resume position, same throttle (a DB write instead of
            // prefs, still at most every 5s / on pause).
            viewModelScope.launch(Dispatchers.IO) {
                trackDao.setLastPosition(uri, position)
            }
        }
    }

    private var paletteKey: String? = null

    /**
     * Derives a 2-color set for the liquid background from the current track's
     * album art. Artwork comes primarily from [MediaMetadata.artworkData]
     * (media3 parses covers itself, including ogg/opus where
     * [MediaMetadataRetriever] is unreliable), with the retriever as fallback.
     * Keyed by uri + artwork presence: the extractor may deliver artwork after
     * the item transition. Runs on IO on a downscaled bitmap — cheap for watch
     * hardware.
     *
     * Color strategy: saturated swatches win over dominant, otherwise
     * "artist covers" on white paper (e.g. a sketch with small color accents)
     * collapse into a colorless gray after darkening.
     */
    private fun updateBackgroundPalette(uri: String?, artwork: ByteArray?) {
        val key = uri?.let { "$it#${artwork != null}" }
        if (key == paletteKey) return
        paletteKey = key
        if (uri == null) {
            _playbackState.value = _playbackState.value.copy(backgroundColors = emptyList())
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val art = artwork ?: run {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(getApplication(), uri.toUri())
                        retriever.embeddedPicture
                    } finally {
                        retriever.release()
                    }
                }
                art?.let { bytes ->
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@let null
                    val scaled = bitmap.scale(64, 64)
                    val palette = Palette.from(scaled).generate()
                    // Take the MOST colorful swatches (saturation matters more than
                    // size — hence s² × population): on pale/near-white covers this
                    // is the accent color, not the dominant white that would give a
                    // gray, lifeless background. Then darken via HSV with a
                    // saturation boost (toBackgroundTint) — the hue survives even on pastels.
                    val ranked = palette.swatches.sortedByDescending { sw ->
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(sw.rgb, hsv)
                        hsv[1] * hsv[1] * sw.population
                    }
                    val primary = ranked.getOrNull(0)?.rgb
                        ?: palette.getDominantColor(0xFF2A2A2A.toInt())
                    val secondary = ranked.getOrNull(1)?.rgb ?: primary
                    listOf(
                        toBackgroundTint(primary, value = 0.34f, minSaturation = 0.55f),
                        toBackgroundTint(secondary, value = 0.18f, minSaturation = 0.5f)
                    )
                }
            }
            result.exceptionOrNull()?.let {
                Log.w("PlayerViewModel", "Palette extraction failed for $uri", it)
            }
            val colors = result.getOrNull() ?: emptyList()
            Log.d("PlayerViewModel", "Palette for $uri (artwork=${artwork != null}) -> $colors")

            _playbackState.value = _playbackState.value.copy(backgroundColors = colors)
        }
    }

    private fun TrackEntity.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(uri)
        .setUri(uri)
        .setMediaMetadata(
            androidx.media3.common.MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .build()
        )
        .build()

    /**
     * Plays the given list of tracks as a queue, starting from [startIndex].
     * Used when the user picks a track from the library.
     */
    fun playQueue(tracks: List<TrackEntity>, startIndex: Int) {
        if (tracks.isEmpty()) return
        restored = true
        val items = tracks.map { it.toMediaItem() }
        val start = startIndex.coerceIn(0, items.lastIndex)
        // Per-track resume: continue from the remembered position when the
        // track was left somewhere in the middle, otherwise from the top.
        val track = tracks[start]
        val resumeMs = track.lastPositionMs.takeIf {
            it > RESUME_EDGE_MS && track.duration > 0 && it < track.duration - RESUME_EDGE_MS
        } ?: 0L
        mediaController?.apply {
            setMediaItems(items, start, resumeMs)
            prepare()
            play()
        }
    }

    /** Removes the queue entry at [index] without interrupting playback. */
    fun removeQueueItem(index: Int) {
        val player = mediaController ?: return
        if (index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
            updatePlaybackState()
        }
    }

    /** Drops every queue entry with [uri] (track deleted from the device). */
    fun removeFromQueueByUri(uri: String) {
        val player = mediaController ?: return
        for (i in player.mediaItemCount - 1 downTo 0) {
            if (player.getMediaItemAt(i).mediaId == uri) {
                player.removeMediaItem(i)
            }
        }
        updatePlaybackState()
    }

    /** Moves the queue entry at [index] one step up or down. */
    fun moveQueueItem(index: Int, delta: Int) {
        val player = mediaController ?: return
        val target = index + delta
        if (index in 0 until player.mediaItemCount && target in 0 until player.mediaItemCount) {
            player.moveMediaItem(index, target)
            updatePlaybackState()
        }
    }

    /** Sets and persists the playback speed (restored by MusicService on start). */
    fun setPlaybackSpeed(speed: Float) {
        mediaController?.setPlaybackSpeed(speed)
        getApplication<Application>()
            .getSharedPreferences(MusicService.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit { putFloat(MusicService.KEY_PLAYBACK_SPEED, speed) }
        updatePlaybackState()
    }

    /**
     * Restores the last playback session (queue + position) once the
     * library has loaded, without starting playback.
     */
    fun restoreQueueIfNeeded(tracks: List<TrackEntity>) {
        if (restored || tracks.isEmpty()) return
        if (mediaController == null) {
            pendingRestoreTracks = tracks
            return
        }
        restored = true
        restoreQueue(tracks)
    }

    private fun restoreQueue(tracks: List<TrackEntity>) {
        val player = mediaController ?: return
        // Restore only into an EMPTY player. The service (and its queue) can
        // outlive the UI: a recreated ViewModel must never re-issue
        // setMediaItems/prepare/seek over a live queue — that audibly restarts
        // and corrupts ongoing playback.
        if (player.mediaItemCount > 0) {
            updatePlaybackState()
            return
        }
        val lastUri = repository.getLastTrackUri()
        val startIndex = tracks.indexOfFirst { it.uri == lastUri }.let { if (it >= 0) it else 0 }
        val items = tracks.map { it.toMediaItem() }
        player.apply {
            setMediaItems(items, startIndex, repository.getLastPositionMs())
            prepare()
            playWhenReady = false
        }
        updatePlaybackState()
    }

    fun toggleShuffle() {
        mediaController?.let {
            it.shuffleModeEnabled = !it.shuffleModeEnabled
            updatePlaybackState()
        }
    }

    fun cycleRepeatMode() {
        mediaController?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            updatePlaybackState()
        }
    }

    fun togglePlayPause() {
        mediaController?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun skipNext() {
        mediaController?.seekToNext()
    }

    fun skipPrev() {
        mediaController?.seekToPrevious()
    }

    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
    }

    /**
     * Relative ("lazy jog") seek used by the progress bar drag: shifts the
     * position by [deltaMs], clamped to the track bounds.
     */
    fun seekBy(deltaMs: Long) {
        mediaController?.let {
            val duration = it.duration
            if (duration <= 0) return
            it.seekTo((it.currentPosition + deltaMs).coerceIn(0L, duration))
            updatePlaybackState()
        }
    }

    /** Jumps to [index] within the current queue without changing it. */
    fun seekToQueueItem(index: Int) {
        mediaController?.apply {
            seekTo(index, 0L)
            play()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopProgressTicker()
        // The controller itself is process-wide (PlayerConnection) and is not
        // released here — only this ViewModel's listener is detached.
        playerListener?.let { mediaController?.removeListener(it) }
        playerListener = null
    }

    companion object {
        private const val SAVE_POSITION_INTERVAL_MS = 5_000L
        private const val PLAY_COUNT_THRESHOLD_MS = 30_000L

        // Resuming from a saved position only makes sense "from the middle":
        // near the track's edges we start from zero.
        private const val RESUME_EDGE_MS = 10_000L
    }
}
