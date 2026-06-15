package my.polik.musplay.presentation.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.repository.MusicRepository
import my.polik.musplay.service.MusicService
import my.polik.musplay.ui.viewmodel.LibraryViewModel
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import androidx.compose.ui.res.stringResource
import my.polik.musplay.R

@Composable
fun SettingsScreen(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    repository: MusicRepository,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenPlayback: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val playbackState by playerViewModel.playbackState.collectAsState()
    AppScaffold {
        // Same liquid palette background as the player, but always in its
        // calm paused state — keeps the transition between screens seamless.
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            SettingsButton(stringResource(R.string.rescan_library)) {
                val folderUri = repository.selectedFolderUri.value
                if (folderUri != null) {
                    libraryViewModel.scanFolder(folderUri)
                } else if (repository.useMediaStore.value) {
                    libraryViewModel.scanMediaStore()
                }
            }

            SettingsButton(stringResource(R.string.wifi_upload), onClick = onOpenUpload)

            SettingsButton(stringResource(R.string.playback_settings), onClick = onOpenPlayback)

            val context = LocalContext.current
            val sharedPrefs = remember {
                context.getSharedPreferences(MusicService.PREFS_NAME, Context.MODE_PRIVATE)
            }

            var autoPlayEnabled by remember {
                mutableStateOf(sharedPrefs.getBoolean(MusicService.KEY_AUTOPLAY_ON_CONNECT, false))
            }
            SwitchButton(
                checked = autoPlayEnabled,
                onCheckedChange = { checked ->
                    autoPlayEnabled = checked
                    sharedPrefs.edit { putBoolean(MusicService.KEY_AUTOPLAY_ON_CONNECT, checked) }
                },
                label = {
                    Text(
                        text = stringResource(R.string.bt_autoplay),
                        maxLines = 2,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            var hapticsEnabled by remember {
                mutableStateOf(sharedPrefs.getBoolean(MusicService.KEY_HAPTICS_ENABLED, true))
            }
            SwitchButton(
                checked = hapticsEnabled,
                onCheckedChange = { checked ->
                    hapticsEnabled = checked
                    sharedPrefs.edit { putBoolean(MusicService.KEY_HAPTICS_ENABLED, checked) }
                },
                label = {
                    Text(
                        text = stringResource(R.string.haptics),
                        maxLines = 2,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onChangeSource,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.change_music_source),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Extra spacer so the last button clears the round screen's bottom edge.
            Text(text = "", modifier = Modifier.padding(bottom = screenWidth * 0.07f))
        }
        }
    }
}

/** A regular settings item: a neutral button with centered text. */
@Composable
private fun SettingsButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}
