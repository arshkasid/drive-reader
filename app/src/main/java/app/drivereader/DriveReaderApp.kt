package app.drivereader

import android.app.Application
import app.drivereader.core.DrivingState
import app.drivereader.core.Settings
import app.drivereader.core.Surfaces
import app.drivereader.driving.DrivingNotification
import app.drivereader.surfaces.SurfaceRefresherImpl

class DriveReaderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DrivingState.init(this)
        Settings.applyDefaultsIfNeeded(this)
        DrivingNotification.createChannel(this)
        Surfaces.refresher = SurfaceRefresherImpl()
    }
}
