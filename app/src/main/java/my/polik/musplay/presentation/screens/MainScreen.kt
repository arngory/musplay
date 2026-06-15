package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.pager.VerticalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.VerticalPageIndicator
import kotlinx.coroutines.launch
import my.polik.musplay.repository.MusicRepository
import my.polik.musplay.ui.viewmodel.LibraryUiState
import my.polik.musplay.ui.viewmodel.LibraryViewModel
import my.polik.musplay.ui.viewmodel.PlayerViewModel

private sealed class MainSubScreen {
    object Library : MainSubScreen()
    object Queue : MainSubScreen()
    object Settings : MainSubScreen()
    object About : MainSubScreen()
    object SleepTimer : MainSubScreen()
    object Upload : MainSubScreen()
    object Playback : MainSubScreen()
    object Help : MainSubScreen()
    object Licenses : MainSubScreen()
}

/**
 * Hosts the player and menu as vertically swipeable pages (player is the home
 * page), plus full-screen sub-screens (library, queue, settings, about) that
 * are pushed on top and dismissed back to the pager.
 */
@Composable
fun MainScreen(
    libraryViewModel: LibraryViewModel,
    repository: MusicRepository,
    onResetAccess: () -> Unit,
    playerViewModel: PlayerViewModel = viewModel()
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val uiState by libraryViewModel.uiState.collectAsState()
    var subScreen by remember { mutableStateOf<MainSubScreen?>(null) }

    LaunchedEffect(uiState) {
        val state = uiState
        if (state is LibraryUiState.Loaded && state.tracks.isNotEmpty()) {
            playerViewModel.restoreQueueIfNeeded(state.tracks)
        }
    }

    when (subScreen) {
        MainSubScreen.Library -> {
            LibraryScreen(
                viewModel = libraryViewModel,
                playerViewModel = playerViewModel,
                onBack = { subScreen = null },
                onTrackSelected = { tracks, index ->
                    playerViewModel.playQueue(tracks, index)
                    subScreen = null
                    coroutineScope.launch { pagerState.animateScrollToPage(0) }
                }
            )
        }
        MainSubScreen.Queue -> {
            QueueScreen(
                viewModel = playerViewModel,
                onBack = { subScreen = null }
            )
        }
        MainSubScreen.Settings -> {
            SettingsScreen(
                libraryViewModel = libraryViewModel,
                playerViewModel = playerViewModel,
                repository = repository,
                onBack = { subScreen = null },
                onChangeSource = onResetAccess,
                onOpenUpload = { subScreen = MainSubScreen.Upload },
                onOpenPlayback = { subScreen = MainSubScreen.Playback }
            )
        }
        MainSubScreen.About -> {
            AboutScreen(
                playerViewModel = playerViewModel,
                onBack = { subScreen = null },
                onOpenHelp = { subScreen = MainSubScreen.Help },
                onOpenLicenses = { subScreen = MainSubScreen.Licenses }
            )
        }
        MainSubScreen.Help -> {
            HelpScreen(
                playerViewModel = playerViewModel,
                onBack = { subScreen = MainSubScreen.About }
            )
        }
        MainSubScreen.Licenses -> {
            LicensesScreen(
                playerViewModel = playerViewModel,
                onBack = { subScreen = MainSubScreen.About }
            )
        }
        MainSubScreen.SleepTimer -> {
            SleepTimerScreen(
                playerViewModel = playerViewModel,
                onClose = { subScreen = null }
            )
        }
        MainSubScreen.Upload -> {
            UploadScreen(
                playerViewModel = playerViewModel,
                onBack = { subScreen = MainSubScreen.Settings },
                onFilesReceived = {
                    // Files are already in MediaStore — just pull them into the library.
                    if (repository.useMediaStore.value) {
                        libraryViewModel.scanMediaStore()
                    } else {
                        repository.selectedFolderUri.value?.let { libraryViewModel.scanFolder(it) }
                    }
                }
            )
        }
        MainSubScreen.Playback -> {
            PlaybackSettingsScreen(
                playerViewModel = playerViewModel,
                onBack = { subScreen = MainSubScreen.Settings }
            )
        }
        null -> {
            // rotaryScrollableBehavior = null: disables the built-in crown
            // paging. In this mode VerticalPager wraps each page in
            // hierarchicalFocusGroup(currentPage == page), and the active page
            // claims rotary focus. Thanks to this, on the player (page 0) the
            // crown adjusts volume (rememberVolumeRotaryBehavior), and in the
            // menu (page 1) it scrolls the list, like in Huawei's native player.
            // Finger swiping between pages keeps working.
            AppScaffold {
                Box(modifier = Modifier.fillMaxSize()) {
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        rotaryScrollableBehavior = null
                    ) { page ->
                        when (page) {
                            0 -> PlayerScreen(
                                viewModel = playerViewModel,
                                onOpenQueue = { subScreen = MainSubScreen.Queue }
                            )
                            else -> MenuScreen(
                                playerViewModel = playerViewModel,
                                onOpenLibrary = { subScreen = MainSubScreen.Library },
                                onOpenSettings = { subScreen = MainSubScreen.Settings },
                                onOpenAbout = { subScreen = MainSubScreen.About },
                                onOpenSleepTimer = { subScreen = MainSubScreen.SleepTimer }
                            )
                        }
                    }
                    VerticalPageIndicator(
                        pagerState = pagerState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}
