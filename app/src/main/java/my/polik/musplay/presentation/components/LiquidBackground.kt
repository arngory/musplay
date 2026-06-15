package my.polik.musplay.presentation.components

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Track-change crossfade duration; the calm default. */
private const val COLOR_FADE_MS = 10_000

/**
 * Used instead of [COLOR_FADE_MS] when a new target arrives while the previous
 * fade is still running (user is skipping through tracks): finish fast and
 * unnoticeably instead of lagging many tracks behind.
 */
private const val COLOR_FADE_FAST_MS = 2_500

/**
 * "Liquid" album-palette background shared by the player and settings screens.
 *
 * Black base + two soft radial blobs in the (pre-darkened) palette colors.
 * While playing the blobs slowly drift along incommensurate sine paths — a
 * quiet, non-distracting shimmer. While paused they grow and dim (reads as
 * "more blurred") and gently pulse instead of drifting. The settings screen
 * uses exactly the paused state, so swiping between screens keeps visual
 * continuity.
 *
 * Track changes don't snap: blob colors crossfade to the new palette over
 * [COLOR_FADE_MS] (or [COLOR_FADE_FAST_MS] under rapid skipping — the fade
 * always starts from the currently drawn color, so there are no jumps either
 * way). A track without artwork fades to plain black the same way.
 *
 * Performance: every animated value is read ONLY inside drawBehind, so frames
 * are draw-pass invalidations without recomposition; animations run only when
 * there is something to show.
 */
@Composable
fun LiquidBackground(
    colors: List<Color>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val drift = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    // 0 = playing look, 1 = paused look; animated so the switch doesn't snap.
    val pausedness = remember { Animatable(if (isPlaying) 0f else 1f) }

    val target0 = colors.getOrNull(0) ?: Color.Black
    val target1 = colors.getOrNull(1) ?: Color.Black

    // Current blob colors; targets crossfade on track change.
    val blobColor0 = remember { Animatable(target0) }
    val blobColor1 = remember { Animatable(target1) }

    LaunchedEffect(target0, target1) {
        // Mid-fade retarget (rapid track skipping) → hurry up quietly.
        val durationMs = if (blobColor0.isRunning || blobColor1.isRunning) {
            COLOR_FADE_FAST_MS
        } else {
            COLOR_FADE_MS
        }
        val spec = tween<Color>(durationMs, easing = FastOutSlowInEasing)
        launch { blobColor0.animateTo(target0, spec) }
        launch { blobColor1.animateTo(target1, spec) }
    }

    LaunchedEffect(isPlaying) {
        pausedness.animateTo(if (isPlaying) 0f else 1f, tween(1400))
    }

    val hasColors = colors.size >= 2
    LaunchedEffect(isPlaying, hasColors) {
        if (!hasColors) return@LaunchedEffect
        if (isPlaying) {
            // Slow endless drift; +1.0 of phase per cycle, sines below use
            // incommensurate multipliers so the motion never visibly repeats.
            while (true) {
                drift.animateTo(drift.value + 1f, tween(17_000, easing = LinearEasing))
            }
        } else {
            // Gentle breathing while paused.
            while (true) {
                pulse.animateTo(1f, tween(3_400, easing = FastOutSlowInEasing))
                pulse.animateTo(0f, tween(3_400, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black)
                val c0 = blobColor0.value
                val c1 = blobColor1.value
                // Skip blob draws once faded fully to black (no covers at all).
                if (c0 != Color.Black || c1 != Color.Black) {
                    val t = drift.value * 2f * PI.toFloat()
                    val p = pausedness.value
                    // Paused: bigger and dimmer (= "blurrier") + breathing.
                    val breath = 1f + 0.07f * p * sin(pulse.value * PI.toFloat())
                    val alpha = lerp(0.50f, 0.34f, p)
                    val radius = lerp(0.72f, 1.05f, p) * breath

                    blob(
                        color = c0,
                        center = Offset(
                            size.width * (0.32f + 0.16f * sin(t * 0.91f)),
                            size.height * (0.28f + 0.14f * cos(t * 1.27f))
                        ),
                        radius = size.width * radius,
                        alpha = alpha
                    )
                    blob(
                        color = c1,
                        center = Offset(
                            size.width * (0.74f + 0.14f * cos(t * 0.73f)),
                            size.height * (0.74f + 0.15f * sin(t * 1.11f))
                        ),
                        radius = size.width * radius * 0.9f,
                        alpha = alpha * 0.9f
                    )
                }
            },
        content = content
    )
}

private fun DrawScope.blob(color: Color, center: Offset, radius: Float, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}
