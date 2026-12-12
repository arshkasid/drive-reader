package app.drivereader

import android.content.Intent
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.drivereader.core.DrivingState
import app.drivereader.driving.DrivingNotification
import app.drivereader.ui.DriveReaderNavHost
import app.drivereader.ui.Routes
import app.drivereader.ui.UiPrefs
import app.drivereader.ui.system.SystemStatus
import app.drivereader.ui.theme.DriveReaderTheme

/**
 * Single activity hosting all Compose screens.
 *
 * Intents:
 * - [TileService.ACTION_QS_TILE_PREFERENCES] (long press on the Quick Settings tile) opens Settings.
 * - [EXTRA_OPEN_SCREEN] with one of [SCREEN_HOME], [SCREEN_SETUP], [SCREEN_APPS], [SCREEN_SETTINGS]
 *   opens that screen.
 */
class MainActivity : ComponentActivity() {

    /** Screen requested by the latest intent, consumed by the nav host. */
    private var pendingRoute by mutableStateOf<String?>(null)

    private lateinit var startRoute: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        startRoute = savedInstanceState?.getString(STATE_START_ROUTE) ?: initialStartRoute()
        if (savedInstanceState == null) {
            pendingRoute = routeFor(intent)?.takeIf { it != startRoute }
        }

        setContent {
            DriveReaderTheme {
                DriveReaderNavHost(
                    startRoute = startRoute,
                    pendingRoute = pendingRoute,
                    onPendingRouteHandled = { pendingRoute = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Brings back the ongoing driving notification once POST_NOTIFICATIONS was granted
        // (dialog or system settings), or after the user swiped it away on Android 14+.
        if (DrivingState.isOn(this)) DrivingNotification.show(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFor(intent)?.let { pendingRoute = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The nav graph must keep the same start destination across recreation.
        outState.putString(STATE_START_ROUTE, startRoute)
    }

    private fun initialStartRoute(): String =
        if (!UiPrefs.setupDone(this) && !SystemStatus.hasNotificationAccess(this)) Routes.SETUP else Routes.HOME

    private fun routeFor(intent: Intent?): String? {
        if (intent == null) return null
        // Relaunched from Recents: the original deep link was already handled.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        if (intent.action == TileService.ACTION_QS_TILE_PREFERENCES) return Routes.SETTINGS
        return intent.getStringExtra(EXTRA_OPEN_SCREEN)?.takeIf { it in Routes.all }
    }

    companion object {
        /** String extra naming the screen to open. */
        const val EXTRA_OPEN_SCREEN = "app.drivereader.extra.OPEN_SCREEN"
        const val SCREEN_HOME = Routes.HOME
        const val SCREEN_SETUP = Routes.SETUP
        const val SCREEN_APPS = Routes.APPS
        const val SCREEN_SETTINGS = Routes.SETTINGS

        private const val STATE_START_ROUTE = "start_route"
    }
}
