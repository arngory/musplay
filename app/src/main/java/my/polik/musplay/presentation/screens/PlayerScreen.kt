package my.polik.musplay.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import my.polik.musplay.R
import my.polik.musplay.presentation.rememberVolumeController
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.presentation.components.rememberHaptics
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import androidx.compose.ui.res.stringResource

/** Full drag across the progress bar seeks by this much ("lazy jog"). */
private const val JOG_FULL_BAR_MS = 30_000L

@Composable
fun PlayerScreen(
    onOpenQueue: () -> Unit,
    viewModel: PlayerViewModel = viewModel()
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val currentTrack = playbackState.currentTrack

    val haptics = rememberHaptics()
    // Crown → volume. The pager in MainScreen gives rotary focus to the active
    // page (hierarchicalFocusGroup), and requestFocusOnHierarchyActive below
    // requests it for the player. rotaryScrollable with volumeController.behavior
    // turns the spinning into STREAM_MUSIC volume changes, and the controller
    // itself feeds the built-in volume slider (VolumeBar).
    val volumeController = rememberVolumeController()
    val volumeFocusRequester = remember { FocusRequester() }

    // The volume slider appears on change and smoothly fades out after a pause.
    var volumeBarVisible by remember { mutableStateOf(false) }
    LaunchedEffect(volumeController.changeCounter) {
        if (volumeController.changeCounter == 0L) return@LaunchedEffect
        volumeBarVisible = true
        kotlinx.coroutines.delay(1500)
        volumeBarVisible = false
    }
    val volumeBarAlpha by animateFloatAsState(
        targetValue = if (volumeBarVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (volumeBarVisible) 120 else 600),
        label = "volumeBarAlpha"
    )

    // All sizes are fractions of the screen width so the layout scales to any
    // watch. Both control rows are split into three equal ControlSlot columns,
    // which keeps prev/play/next and repeat/shuffle/queue on one vertical grid.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val playButtonSize = screenWidth * 0.30f
    val skipButtonSize = screenWidth * 0.18f
    val secondaryButtonSize = screenWidth * 0.16f
    val edgePadding = screenWidth * 0.07f

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = playbackState.isPlaying
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .requestFocusOnHierarchyActive()
                    .rotaryScrollable(
                        behavior = volumeController.behavior,
                        focusRequester = volumeFocusRequester
                    )
                    .padding(horizontal = edgePadding, vertical = screenWidth * 0.035f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: marquee "Track title - Artist" + dimmed time underneath
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (currentTrack != null) {
                            "${currentTrack.title} - " +
                                (currentTrack.artist ?: stringResource(R.string.unknown_artist))
                        } else {
                            stringResource(R.string.app_name)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        // Centers short text (the "musplay" fallback); ignored
                        // by basicMarquee once the title overflows and scrolls.
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = screenWidth * 0.09f,
                                end = screenWidth * 0.09f,
                                top = screenWidth * 0.105f
                            )
                            .basicMarquee()
                    )
                    if (currentTrack != null) {
                        Text(
                            text = "${formatPlaybackTime(playbackState.progress)} / " +
                                formatPlaybackTime(playbackState.duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.padding(top = screenWidth * 0.012f)
                        )
                    }
                }

                // Tap zones spanning from header to progress bar
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Invisible tap zones for prev/next
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = { haptics.tick(); viewModel.skipPrev() }
                                )
                        )
                        Spacer(modifier = Modifier.weight(0.8f)) // Safe area for play/pause button
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = { haptics.tick(); viewModel.skipNext() }
                                )
                        )
                    }

                    // Main transport controls: prev - play/pause - next
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControlSlot {
                            ControlButton(
                                onClick = { haptics.tick(); viewModel.skipPrev() },
                                size = skipButtonSize,
                                colors = toggleButtonColors(false)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_skip_previous),
                                    contentDescription = stringResource(R.string.previous_track),
                                    modifier = Modifier.size(skipButtonSize * 0.6f)
                                )
                            }
                        }

                        ControlSlot {
                            ControlButton(
                                onClick = { haptics.tick(); viewModel.togglePlayPause() },
                                size = playButtonSize,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                if (playbackState.playWhenReady) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_pause),
                                        contentDescription = stringResource(R.string.pause),
                                        modifier = Modifier.size(playButtonSize * 0.47f)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.play),
                                        modifier = Modifier.size(playButtonSize * 0.47f)
                                    )
                                }
                            }
                        }

                        ControlSlot {
                            ControlButton(
                                onClick = { haptics.tick(); viewModel.skipNext() },
                                size = skipButtonSize,
                                colors = toggleButtonColors(false)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_skip_next),
                                    contentDescription = stringResource(R.string.next_track),
                                    modifier = Modifier.size(skipButtonSize * 0.6f)
                                )
                            }
                        }
                    }
                }

                // The bar must sit VISUALLY midway between the play circle and
                // the secondary icons. The icons are inset into their row by
                // (0.16 - 0.088) / 2 ≈ 0.036 of screen width, so the lower gap
                // is 0.024 + 0.036 = 0.06 — same as the 0.06 above the bar.
                Spacer(modifier = Modifier.height(screenWidth * 0.06f))

                // Fat rounded progress bar with lazy jog-seek
                TrackProgressBar(
                    progress = playbackState.progress,
                    duration = playbackState.duration,
                    onSeekBy = { viewModel.seekBy(it) },
                    height = screenWidth * 0.07f,
                    modifier = Modifier.fillMaxWidth(0.78f)
                )

                Spacer(modifier = Modifier.height(screenWidth * 0.024f))

                // Secondary controls: repeat - shuffle - queue. Narrower than the
                // transport row so the side buttons don't crowd the round screen
                // edge.
                Row(
                    modifier = Modifier.fillMaxWidth(0.62f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlSlot {
                        ControlButton(
                            onClick = { haptics.tick(); viewModel.cycleRepeatMode() },
                            size = secondaryButtonSize,
                            colors = toggleButtonColors(playbackState.repeatMode != Player.REPEAT_MODE_OFF)
                        ) {
                            // Cycle OFF → ALL → ONE: the "single track" mode must
                            // differ by icon (repeat_one), otherwise the second tap
                            // looks like a click into nowhere.
                            Icon(
                                painter = painterResource(
                                    if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                                        R.drawable.ic_repeat_one
                                    } else {
                                        R.drawable.ic_repeat
                                    }
                                ),
                                contentDescription = stringResource(R.string.repeat),
                                modifier = Modifier.size(secondaryButtonSize * 0.55f)
                            )
                        }
                    }

                    ControlSlot {
                        ControlButton(
                            onClick = { haptics.tick(); viewModel.toggleShuffle() },
                            size = secondaryButtonSize,
                            colors = toggleButtonColors(playbackState.shuffleModeEnabled)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shuffle),
                                contentDescription = stringResource(R.string.shuffle),
                                modifier = Modifier.size(secondaryButtonSize * 0.55f)
                            )
                        }
                    }

                    ControlSlot {
                        ControlButton(
                            onClick = { haptics.tick(); onOpenQueue() },
                            size = secondaryButtonSize,
                            colors = toggleButtonColors(false)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = stringResource(R.string.queue),
                                modifier = Modifier.size(secondaryButtonSize * 0.55f)
                            )
                        }
                    }
                }
            }

            // The built-in volume slider on the left: a thin vertical "ruler"
            // that pops up on crown spin and smoothly fades; it can also be dragged.
            VolumeBar(
                volume = volumeController.volume,
                max = volumeController.max,
                alpha = volumeBarAlpha
            )
        }
    }
}

/**
 * The volume slider as an arc along the left edge of the round screen: thin,
 * rounded, following the watch's circle. A pure indicator (no gestures — taps in
 * the "previous track" zone pass through). Hidden when [alpha] == 0. Fills from
 * bottom to top: the arc's bottom = silence, the top = maximum.
 */
@Composable
private fun BoxScope.VolumeBar(volume: Int, max: Int, alpha: Float) {
    if (alpha <= 0.01f) return
    val fraction = if (max > 0) (volume.toFloat() / max).coerceIn(0f, 1f) else 0f
    val primary = MaterialTheme.colorScheme.primary

    Canvas(modifier = Modifier.fillMaxSize()) {
        // The arc is centered on 180° (the circle's leftmost point), with full SWEEP span.
        // 0° = 3 o'clock, clockwise — downward; 145°→215° passes through 180° (left).
        val sweep = 64f
        val startAngle = 180f - sweep / 2f
        val strokePx = size.width * 0.032f
        // A small inner inset from the edge so the arc isn't clipped by the mask.
        val inset = strokePx / 2f + size.width * 0.025f
        val topLeft = Offset(inset, inset)
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val cap = androidx.compose.ui.graphics.drawscope.Stroke(
            width = strokePx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )

        drawArc(
            color = Color.White.copy(alpha = 0.22f * alpha),
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = cap
        )
        if (fraction > 0f) {
            drawArc(
                color = primary.copy(alpha = alpha),
                startAngle = startAngle, // arc bottom; fill upward
                sweepAngle = sweep * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = cap
            )
        }
    }
}

/**
 * Fat fully-rounded progress bar: dim track, white fill. Horizontal drag is a
 * relative "lazy jog" — a full-bar swipe seeks by [JOG_FULL_BAR_MS], so seeking
 * is deliberate instead of jumpy.
 */
@Composable
private fun TrackProgressBar(
    progress: Long,
    duration: Long,
    onSeekBy: (Long) -> Unit,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val fraction = if (duration > 0) (progress.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.White.copy(alpha = 0.18f))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    onSeekBy((dragAmount / size.width * JOG_FULL_BAR_MS).toLong())
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(Color.White)
        )
    }
}

/** "1:04" / "1:02:33" — hours appear only when the track is that long. */
internal fun formatPlaybackTime(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L)) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Equal-width grid cell (one third of the row): keeps both control rows on the
 * same vertical axes and guarantees the middle slot is centered on screen.
 */
@Composable
private fun RowScope.ControlSlot(content: @Composable () -> Unit) {
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
        content()
    }
}

/**
 * Circular control button with the icon truly centered — the wear-m3 [Button]
 * left-aligns its content slot, so without the inner centering Box every icon
 * sits 8dp off to the left and the whole layout looks skewed.
 */
@Composable
private fun ControlButton(
    onClick: () -> Unit,
    size: Dp,
    colors: ButtonColors,
    icon: @Composable () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        colors = colors
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

@Composable
private fun toggleButtonColors(active: Boolean) = ButtonDefaults.buttonColors(
    containerColor = Color.Transparent,
    contentColor = if (active) MaterialTheme.colorScheme.primary else Color.White
)
