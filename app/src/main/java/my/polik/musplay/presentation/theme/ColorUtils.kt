package my.polik.musplay.presentation.theme

import androidx.compose.ui.graphics.Color
import android.graphics.Color as AndroidColor

/**
 * Turns a color from the album art into a dark but SATURATED background tint for
 * the player's "liquid" background. We work in HSV: keep the hue, and when there
 * is some color, raise the saturation up to [minSaturation] (so pale/near-white
 * covers don't collapse into gray) and set a low [value] at which white controls
 * on top stay readable. Gray/colorless covers (S≈0) aren't forced a color —
 * they stay neutrally dark.
 */
fun toBackgroundTint(argb: Int, value: Float, minSaturation: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    // There's a hue only if the source color is at least a bit saturated; otherwise hue is garbage.
    if (hsv[1] > 0.08f) {
        hsv[1] = maxOf(hsv[1], minSaturation).coerceIn(0f, 1f)
    }
    hsv[2] = value.coerceIn(0f, 1f)
    return Color(AndroidColor.HSVToColor(hsv))
}
