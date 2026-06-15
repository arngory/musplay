package my.polik.musplay.presentation.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import my.polik.musplay.presentation.screens.MainScreen
import my.polik.musplay.presentation.screens.PermissionsScreen
import my.polik.musplay.presentation.screens.WelcomeScreen
import my.polik.musplay.repository.MusicRepository
import my.polik.musplay.ui.viewmodel.LibraryViewModel
import my.polik.musplay.ui.viewmodel.LibraryViewModelFactory

sealed class Screen(val route: String) {
    object Welcome : Screen("welcome")
    object Permissions : Screen("permissions")
    object Main : Screen("main")
}

@Composable
fun MusplayNavHost(repository: MusicRepository) {
    val navController = rememberNavController()
    val startDestination = if (repository.hasAccess()) Screen.Main.route else Screen.Welcome.route

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Welcome.route) {
            WelcomeScreen(
                onNext = { navController.navigate(Screen.Permissions.route) }
            )
        }

        composable(Screen.Permissions.route) {
            PermissionsScreen(
                repository = repository,
                onGranted = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Main.route) {
            val context = LocalContext.current
            val application = context.applicationContext as Application
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModelFactory(application, repository)
            )
            MainScreen(
                libraryViewModel = libraryViewModel,
                repository = repository,
                onResetAccess = {
                    repository.setFolder(null)
                    repository.setUseMediaStore(false)
                    navController.navigate(Screen.Welcome.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
