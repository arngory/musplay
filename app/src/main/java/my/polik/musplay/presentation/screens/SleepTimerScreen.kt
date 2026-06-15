package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.delay
import my.polik.musplay.R
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.service.MusicService
import my.polik.musplay.ui.viewmodel.PlayerViewModel

/**
 * Sleep timer v2: minute presets (with a volume fade at the end — in the service),
 * an "until end of track" mode, and a visible remaining time for an active timer.
 */
@Composable
fun SleepTimerScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit
) {
    val playbackState by playerViewModel.playbackState.collectAsState()
    val timer by MusicService.sleepTimerState.collectAsState()

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val options = listOf(15, 30, 45, 60)

    // Ticking remaining time of the active timer.
    var remainingMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(timer) {
        val finishAt = timer?.finishAtMs
        while (finishAt != null) {
            remainingMs = (finishAt - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1000)
        }
    }

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
            ScreenScaffold(
                scrollState = listState,
            ) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    contentPadding = contentPadding
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                        ) {
                            ListHeader(
                                modifier = Modifier.fillMaxWidth(),
                                transformation = SurfaceTransformation(transformationSpec),
                            ) {
                                Text(
                                    text = stringResource(R.string.sleep_timer),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                        }
                    }

                    val activeTimer = timer
                    if (activeTimer != null) {
                        item {
                            Text(
                                text = if (activeTimer.untilEndOfTrack) {
                                    stringResource(R.string.sleep_timer_end_of_track)
                                } else {
                                    stringResource(
                                        R.string.sleep_timer_remaining,
                                        formatPlaybackTime(remainingMs)
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                                    .transformedHeight(this, transformationSpec)
                            )
                        }
                    }

                    options.forEach { minutes ->
                        item {
                            Button(
                                onClick = {
                                    MusicService.instance?.setSleepTimer(minutes)
                                    onClose()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                            ) {
                                Text(stringResource(R.string.sleep_timer_minutes, minutes))
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                MusicService.instance?.setSleepUntilEndOfTrack()
                                onClose()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                        ) {
                            Text(stringResource(R.string.sleep_timer_end_of_track))
                        }
                    }

                    if (timer != null) {
                        item {
                            Button(
                                onClick = {
                                    MusicService.instance?.setSleepTimer(0)
                                    onClose()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                            ) {
                                Text(stringResource(R.string.sleep_timer_cancel))
                            }
                        }
                    }
                }
            }
        }
    }
}
