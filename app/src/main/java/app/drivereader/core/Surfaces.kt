package app.drivereader.core

import android.content.Context

/** Refreshes every glanceable surface (widgets, Quick Settings tile). */
interface SurfaceRefresher {
    fun refreshAll(ctx: Context)
}

object Surfaces {
    @Volatile
    var refresher: SurfaceRefresher? = null

    fun refreshAll(ctx: Context) = refresher?.refreshAll(ctx) ?: Unit
}
