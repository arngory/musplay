package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.presentation.screens.components.TrackItem
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import androidx.compose.ui.res.stringResource
import my.polik.musplay.R

@Composable
fun QueueScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsState()

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    // A long press on a track reveals an action row beneath it
    // (up/down/remove); another long press or an action closes it.
    var editIndex by remember { mutableIntStateOf(-1) }

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
        ScreenScaffold(
            scrollState = listState,
        ) { contentPadding ->
            TransformingLazyColumn(
                contentPadding = contentPadding,
                state = listState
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
                                text = stringResource(R.string.queue),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                }

                if (playbackState.queue.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.queue_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                        )
                    }
                } else {
                    playbackState.queue.forEachIndexed { index, track ->
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                            ) {
                                TrackItem(
                                    track = track,
                                    isSelected = index == playbackState.currentIndex,
                                    onClick = { viewModel.seekToQueueItem(index) },
                                    onLongClick = {
                                        editIndex = if (editIndex == index) -1 else index
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (editIndex == index) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        IconButton(onClick = {
                                            viewModel.moveQueueItem(index, -1)
                                            editIndex = -1
                                        }) {
                                            Icon(
                                                Icons.Filled.KeyboardArrowUp,
                                                contentDescription = stringResource(R.string.queue_move_up)
                                            )
                                        }
                                        IconButton(onClick = {
                                            viewModel.moveQueueItem(index, 1)
                                            editIndex = -1
                                        }) {
                                            Icon(
                                                Icons.Filled.KeyboardArrowDown,
                                                contentDescription = stringResource(R.string.queue_move_down)
                                            )
                                        }
                                        IconButton(onClick = {
                                            viewModel.removeQueueItem(index)
                                            editIndex = -1
                                        }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = stringResource(R.string.queue_remove),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
