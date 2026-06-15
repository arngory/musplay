package my.polik.musplay.presentation.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import my.polik.musplay.R
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import kotlin.math.roundToInt

/**
 * "Playback settings": there's no room on the main screen, so speed (and future
 * audio settings) live on a separate page reached from Settings.
 * Note: at speed != 1.0 audio offload is not used (ExoPlayer falls back to the
 * regular path on its own) — a conscious trade-off.
 */
@Composable
fun PlaybackSettingsScreen(
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val playbackState by playerViewModel.playbackState.collectAsState()

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = screenWidth * 0.105f, vertical = screenWidth * 0.035f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(screenWidth * 0.026f, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = screenWidth * 0.07f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                    Text(
                        text = stringResource(R.string.playback_settings),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Volume is also exposed via a touch slider: the main way is the
                // crown on the player screen (see RotaryVolume.kt), but the slider
                // is convenient and reliable on any firmware.
                Text(
                    text = stringResource(R.string.volume),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VolumeControl(screenWidth = screenWidth)

                Text(
                    text = stringResource(R.string.playback_speed),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SPEED_PRESETS.forEach { speed ->
                    val selected = kotlin.math.abs(playbackState.playbackSpeed - speed) < 0.01f
                    Button(
                        onClick = { playerViewModel.setPlaybackSpeed(speed) },
                        colors = if (selected) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(formatSpeed(speed))
                        }
                    }
                }

                // Bottom padding so the last button isn't clipped by the round mask.
                Text(text = "", modifier = Modifier.padding(bottom = screenWidth * 0.07f))
            }
        }
    }
}

/**
 * STREAM_MUSIC volume control via [AudioManager]: −/+ buttons and a thick
 * draggable/tappable bar. Fully touch-based — works on any firmware, unlike the
 * crown.
 */
@Composable
private fun VolumeControl(screenWidth: Dp) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    fun setVol(v: Int) {
        val clamped = v.coerceIn(0, maxVol)
        // FLAG_REMOVE_SOUND_AND_VIBRATE — no system click on every step.
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        volume = clamped
    }

    val buttonSize = screenWidth * 0.16f
    val barHeight = screenWidth * 0.07f

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(screenWidth * 0.02f)
    ) {
        VolumeStepButton("−", buttonSize) { setVol(volume - 1) }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(barHeight)
                .clip(RoundedCornerShape(percent = 50))
                .background(Color.White.copy(alpha = 0.18f))
                .pointerInput(maxVol) {
                    detectTapGestures { offset ->
                        setVol(((offset.x / size.width) * maxVol).roundToInt())
                    }
                }
                .pointerInput(maxVol) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        setVol(((change.position.x / size.width) * maxVol).roundToInt())
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(volume.toFloat() / maxVol)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        VolumeStepButton("+", buttonSize) { setVol(volume + 1) }
    }
}

@Composable
private fun VolumeStepButton(label: String, size: Dp, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private val SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/** 1.0 -> "1x", 1.25 -> "1.25x" */
internal fun formatSpeed(speed: Float): String {
    val asInt = speed.toInt()
    return if (speed == asInt.toFloat()) "${asInt}x" else "${speed}x"
}
