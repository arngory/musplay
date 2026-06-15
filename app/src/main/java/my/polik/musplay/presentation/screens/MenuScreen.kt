package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import my.polik.musplay.R
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import androidx.compose.ui.res.stringResource

@Composable
fun MenuScreen(
    playerViewModel: PlayerViewModel,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val playbackState by playerViewModel.playbackState.collectAsState()
    // Crown scrolling: the pager gives rotary focus to the active page, and
    // requestFocusOnHierarchyActive claims it for the menu. On the player,
    // scrolling adjusts volume instead (see PlayerScreen).
    val scrollState = rememberScrollState()
    val rotaryFocusRequester = remember { FocusRequester() }
    AppScaffold {
        // Calm paused-state liquid palette, same as Settings/Library/About —
        // every screen except the player itself keeps the same backdrop.
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .requestFocusOnHierarchyActive()
                .rotaryScrollable(
                    behavior = RotaryScrollableDefaults.behavior(scrollState),
                    focusRequester = rotaryFocusRequester
                )
                .verticalScroll(scrollState)
                .padding(horizontal = screenWidth * 0.07f, vertical = screenWidth * 0.035f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(screenWidth * 0.026f, Alignment.CenterVertically)
        ) {
            MenuButton(onClick = onOpenLibrary, icon = { painterResource(R.drawable.ic_music_note) }, label = stringResource(R.string.library))
            MenuButton(onClick = onOpenSleepTimer, icon = { painterResource(R.drawable.ic_timer) }, label = stringResource(R.string.sleep_timer))
            MenuButton(onClick = onOpenSettings, imageVector = Icons.Filled.Settings, label = stringResource(R.string.settings))
            MenuButton(onClick = onOpenAbout, imageVector = Icons.Filled.Info, label = stringResource(R.string.about))
        }
        }
    }
}

@Composable
private fun MenuButton(
    onClick: () -> Unit,
    label: String,
    imageVector: androidx.compose.ui.graphics.vector.ImageVector? = null,
    icon: (@Composable () -> androidx.compose.ui.graphics.painter.Painter)? = null
) {
    // Neutral fill: primary (orange) in this theme is reserved for
    // CTAs/active states, otherwise the menu turns into "mush".
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(0.9f),
        colors = androidx.wear.compose.material3.ButtonDefaults.buttonColors(
            containerColor = androidx.wear.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
            contentColor = androidx.wear.compose.material3.MaterialTheme.colorScheme.onSurface
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imageVector != null) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
            } else if (icon != null) {
                Icon(
                    painter = icon(),
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Text(label)
        }
    }
}
