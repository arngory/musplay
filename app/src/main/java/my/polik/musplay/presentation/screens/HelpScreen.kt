package my.polik.musplay.presentation.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import my.polik.musplay.R
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.ui.viewmodel.PlayerViewModel

/**
 * Help: interaction tips grouped by section + an FAQ. Section titles
 * reuse the screens' own strings (library/playlists/queue/…) —
 * fewer translations, and the title always matches the real menu item.
 */
@Composable
fun HelpScreen(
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
                verticalArrangement = Arrangement.spacedBy(screenWidth * 0.02f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = screenWidth * 0.055f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                    Text(
                        text = stringResource(R.string.help),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                HelpSection(stringResource(R.string.help_player_title), stringResource(R.string.help_player_body))
                HelpSection(stringResource(R.string.library), stringResource(R.string.help_library_body))
                HelpSection(stringResource(R.string.playlists), stringResource(R.string.help_playlists_body))
                HelpSection(stringResource(R.string.queue), stringResource(R.string.help_queue_body))
                HelpSection(stringResource(R.string.wifi_upload), stringResource(R.string.help_wifi_body))
                HelpSection(stringResource(R.string.sleep_timer), stringResource(R.string.help_timer_body))

                HelpSection(stringResource(R.string.help_faq_title), null)
                HelpQA(stringResource(R.string.faq_scan_q), stringResource(R.string.faq_scan_a))
                HelpQA(stringResource(R.string.faq_wifi_q), stringResource(R.string.faq_wifi_a))
                HelpQA(stringResource(R.string.faq_delete_q), stringResource(R.string.faq_delete_a))

                Text(text = "", modifier = Modifier.padding(bottom = screenWidth * 0.09f))
            }
        }
    }
}

@Composable
private fun HelpSection(title: String, body: String?) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
    if (body != null) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HelpQA(question: String, answer: String) {
    Text(
        text = question,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
    )
    Text(
        text = answer,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
