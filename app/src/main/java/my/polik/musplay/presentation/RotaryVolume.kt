package my.polik.musplay.presentation

import android.content.Context
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.wear.compose.foundation.rotary.RotaryScrollableBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// How many crown-scroll "pixels" correspond to one volume step.
// Tuned after Horologist's logic (≈48 px per step at the small STREAM_MUSIC
// max typical of watches) — comfortable, without jumps.
private const val VOLUME_PIXELS_PER_STEP = 48f

/**
 * The single point of STREAM_MUSIC volume control on the player screen. Holds
 * the current/max value in Compose state (so the built-in volume slider in
 * [my.polik.musplay.presentation.screens.PlayerScreen] can show it and be
 * dragged) and exposes [behavior] for the crown.
 *
 * The crown adjusts volume like in Huawei's native player. So that rotary
 * focus reaches the player, the [VerticalPager] in MainScreen has its own
 * handler disabled (`rotaryScrollableBehavior = null`): the pager then wraps
 * each page in `hierarchicalFocusGroup(currentPage == page)`, and the active
 * page claims focus via `requestFocusOnHierarchyActive()`.
 */
class VolumeController(
    private val audioManager: AudioManager,
    private val view: View,
) {
    var max by mutableIntStateOf(
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    )
        private set

    var volume by mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
        private set

    /** Grows on every change — the player uses it to (re)show the slider. */
    var changeCounter by mutableLongStateOf(0L)
        private set

    // Leftover delta between crown events: the crown sends small chunks of
    // pixels, accumulate them up to a whole volume step.
    private var accumulated = 0f
    // Haptic throttling: on fast spins the vibration binder on every step would
    // hang the UI. No more than one tap per HAPTIC_MIN_INTERVAL_MS (limit — always).
    private var lastHapticMs = 0L

    val behavior: RotaryScrollableBehavior = object : RotaryScrollableBehavior {
        override suspend fun CoroutineScope.performScroll(
            timestampMillis: Long,
            delta: Float,
            inputDeviceId: Int,
            orientation: Orientation,
        ) {
            accumulated += delta
            val steps = (accumulated / VOLUME_PIXELS_PER_STEP).toInt()
            if (steps == 0) return
            accumulated -= steps * VOLUME_PIXELS_PER_STEP

            // Clockwise (positive delta) = louder.
            val target = (volume + steps).coerceIn(0, max)
            if (target != volume) {
                val atLimit = target == 0 || target == max
                // State updates immediately (the slider draws without delay); the
                // AudioService binder itself is moved off the main thread to avoid freezing the UI.
                volume = target
                withContext(Dispatchers.IO) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }
                val now = SystemClock.uptimeMillis()
                if (atLimit || now - lastHapticMs >= HAPTIC_MIN_INTERVAL_MS) {
                    lastHapticMs = now
                    view.performHapticFeedback(
                        if (atLimit) HapticFeedbackConstants.LONG_PRESS
                        else HapticFeedbackConstants.KEYBOARD_TAP
                    )
                }
            }
            // Always bump (even at the limit) — so the slider appears/stays extended.
            changeCounter++
        }
    }

    private companion object {
        const val HAPTIC_MIN_INTERVAL_MS = 40L
    }
}

/** A [VolumeController] bound to the [AudioManager] and the current View. */
@Composable
fun rememberVolumeController(): VolumeController {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    return remember(audioManager, view) { VolumeController(audioManager, view) }
}
