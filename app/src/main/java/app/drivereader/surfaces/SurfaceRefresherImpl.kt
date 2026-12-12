package app.drivereader.surfaces

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import app.drivereader.core.SurfaceRefresher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Refreshes every glanceable surface: all placed Toggle and Status widget instances, and the
 * Quick Settings tile. Safe to call from any thread, as often as needed: widget updates run off
 * the caller's thread, one at a time, and bursts of calls collapse into a single update.
 */
class SurfaceRefresherImpl : SurfaceRefresher {
    override fun refreshAll(ctx: Context) {
        val app = ctx.applicationContext
        DrivingTileService.requestUpdate(app)
        WidgetUpdater.request(app)
    }
}

internal object WidgetUpdater {
    private const val TAG = "WidgetUpdater"

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e ->
            Log.w(TAG, "Widget update failed", e)
        },
    )
    private val mutex = Mutex()
    private val pending = AtomicBoolean(false)

    fun request(app: Context) {
        // Already queued: that run will read the newest state, so this call adds nothing.
        if (!pending.compareAndSet(false, true)) return
        scope.launch {
            mutex.withLock {
                pending.set(false)
                update(app) { ToggleWidget().updateAll(app) }
                update(app) { StatusWidget().updateAll(app) }
            }
        }
    }

    private suspend fun update(app: Context, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One broken widget host must not stop the other widget or the caller.
            Log.w(TAG, "Widget update failed in ${app.packageName}", e)
        }
    }
}
