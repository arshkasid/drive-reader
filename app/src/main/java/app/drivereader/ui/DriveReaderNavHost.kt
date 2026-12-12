package app.drivereader.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.drivereader.ui.apps.AppsRoute
import app.drivereader.ui.home.HomeRoute
import app.drivereader.ui.settings.SettingsRoute
import app.drivereader.ui.setup.SetupRoute

/**
 * App navigation. [startRoute] is [Routes.SETUP] on first launch without notification access,
 * otherwise [Routes.HOME]. [pendingRoute] is a screen requested by an intent (for example the
 * Quick Settings tile long press); it is opened once and then reported via [onPendingRouteHandled].
 */
@Composable
fun DriveReaderNavHost(
    startRoute: String,
    pendingRoute: String?,
    onPendingRouteHandled: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current

    LaunchedEffect(pendingRoute) {
        val route = pendingRoute ?: return@LaunchedEffect
        if (navController.currentDestination?.route != route) {
            navController.navigate(route) { launchSingleTop = true }
        }
        onPendingRouteHandled()
    }

    fun back() {
        if (!navController.popBackStack()) {
            // Only screen on the stack (opened straight from an intent): fall back to home.
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = startRoute, modifier = modifier) {
        composable(Routes.HOME) {
            HomeRoute(
                onOpenApps = { navController.navigate(Routes.APPS) { launchSingleTop = true } },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onOpenSetup = { navController.navigate(Routes.SETUP) { launchSingleTop = true } },
            )
        }
        composable(Routes.SETUP) {
            val isStart = navController.previousBackStackEntry == null
            SetupRoute(
                onBack = if (isStart) null else ({ back() }),
                onFinish = {
                    UiPrefs.setSetupDone(context, true)
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SETUP) { inclusive = true }
                        }
                    }
                },
            )
        }
        composable(Routes.APPS) {
            AppsRoute(onBack = { back() })
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(
                onBack = { back() },
                onOpenApps = { navController.navigate(Routes.APPS) { launchSingleTop = true } },
                onOpenSetup = { navController.navigate(Routes.SETUP) { launchSingleTop = true } },
            )
        }
    }
}
