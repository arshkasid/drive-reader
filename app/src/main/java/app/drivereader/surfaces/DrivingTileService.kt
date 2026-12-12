package app.drivereader.surfaces

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import app.drivereader.R
import app.drivereader.core.DrivingSnapshot
import app.drivereader.core.DrivingState
import app.drivereader.driving.DrivingModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings tile. Active while driving mode is on (also while paused, with a "Paused until"
 * subtitle). A tap toggles through [DrivingModeController] (turning on from a secure lock screen
 * asks to unlock first). A long press opens the app settings
 * via the QS_TILE_PREFERENCES intent filter on MainActivity.
 *
 * The tile is not an ACTIVE_TILE, so the system calls [onStartListening] whenever the panel
 * opens; [SurfaceRefresherImpl] also calls [requestUpdate] after every state change.
 */
class DrivingTileService : TileService() {

    private var scope: CoroutineScope? = null
    private var listening: Job? = null

    override fun onCreate() {
        super.onCreate()
        scope = MainScope()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        render(DrivingState.snapshot.value)
    }

    override fun onStartListening() {
        super.onStartListening()
        render(DrivingState.snapshot.value)
        listening?.cancel()
        // While the panel is open, follow state changes made elsewhere (notification, car, app).
        listening = scope?.launch {
            DrivingState.snapshot.collect { render(it) }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val turningOn = !DrivingState.isOn(applicationContext)
        if (turningOn && isSecure && isLocked) {
            // Turning on reads full messages aloud: require unlocking first, like the lock
            // screen hides message content. Turning off stays allowed while locked.
            unlockAndRun {
                DrivingModeController.setEnabled(applicationContext, true)
                render(DrivingState.snapshot.value)
            }
            return
        }
        DrivingModeController.setEnabled(applicationContext, turningOn)
        render(DrivingState.snapshot.value)
    }

    override fun onDestroy() {
        listening = null
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    private fun render(snapshot: DrivingSnapshot) {
        val tile = qsTile ?: return
        val mode = SurfaceStatus.mode(snapshot, System.currentTimeMillis())
        val label = getString(R.string.tile_label)
        val subtitle = when (mode) {
            SurfaceMode.ON -> getString(R.string.tile_subtitle_on)
            SurfaceMode.OFF -> getString(R.string.tile_subtitle_off)
            SurfaceMode.PAUSED -> getString(R.string.tile_subtitle_paused, formatClock(this, snapshot.pausedUntil))
        }

        tile.state = if (mode == SurfaceMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = label
            tile.subtitle = subtitle
        } else {
            // No subtitle before Android 10: show the pause end in the label instead.
            tile.label = if (mode == SurfaceMode.PAUSED) subtitle else label
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = subtitle
        }
        tile.contentDescription = label
        tile.updateTile()
    }

    companion object {
        private const val TAG = "DrivingTileService"

        /** Asks the system to bind the tile so it re-renders the current state. */
        fun requestUpdate(ctx: Context) {
            try {
                requestListeningState(ctx, ComponentName(ctx, DrivingTileService::class.java))
            } catch (e: RuntimeException) {
                // Some builds throw when the tile was never added; nothing to update then.
                Log.d(TAG, "requestListeningState failed", e)
            }
        }
    }
}
