package my.polik.musplay.presentation.components

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import my.polik.musplay.service.MusicService

/**
 * Minimal haptics: a single short system tick (CLOCK_TICK — the most
 * delicate of the constants, without any "buzz"), respecting the settings toggle.
 * The pref is read on every tap — SharedPreferences are cached by the process,
 * so it's cheap, and turning it off takes effect instantly.
 */
class Haptics(private val context: Context, private val view: View) {
    fun tick() {
        val enabled = context
            .getSharedPreferences(MusicService.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(MusicService.KEY_HAPTICS_ENABLED, true)
        if (enabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { Haptics(context, view) }
}
