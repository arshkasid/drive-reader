package app.drivereader.ui.system

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Read-only checks of system state the app depends on, plus helpers that open the matching
 * system settings pages. Every check is cheap and safe to call on the main thread.
 */
object SystemStatus {
    private const val TAG = "DriveReaderUi"

    /** Notification listener access granted (the reader service can see notifications). */
    fun hasNotificationAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    /** The app may post notifications (runtime permission on 33+, app level switch on all versions). */
    fun notificationsEnabled(ctx: Context): Boolean =
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** POST_NOTIFICATIONS is a runtime permission only on Android 13 (API 33) and newer. */
    val postNotificationsIsRuntime: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun hasPostNotificationsPermission(ctx: Context): Boolean =
        !postNotificationsIsRuntime ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** BLUETOOTH_CONNECT is a runtime permission only on Android 12 (API 31) and newer. */
    val bluetoothConnectIsRuntime: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun hasBluetoothConnect(ctx: Context): Boolean =
        !bluetoothConnectIsRuntime ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    /** True when the app is exempt from battery optimization (unrestricted background use). */
    fun isIgnoringBatteryOptimizations(ctx: Context): Boolean {
        val power = ctx.getSystemService(PowerManager::class.java) ?: return true
        return power.isIgnoringBatteryOptimizations(ctx.packageName)
    }

    /** Opens the system list of apps with notification access. */
    fun openNotificationAccessSettings(ctx: Context) {
        launchFirst(
            ctx,
            Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            appDetailsIntent(ctx),
            Intent(SystemSettings.ACTION_SETTINGS),
        )
    }

    /** Opens this app's notification settings page. */
    fun openAppNotificationSettings(ctx: Context) {
        launchFirst(
            ctx,
            Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(SystemSettings.EXTRA_APP_PACKAGE, ctx.packageName),
            appDetailsIntent(ctx),
        )
    }

    /** Opens this app's "App info" page (permissions, battery, restricted settings menu). */
    fun openAppDetails(ctx: Context) {
        launchFirst(ctx, appDetailsIntent(ctx), Intent(SystemSettings.ACTION_SETTINGS))
    }

    /** Opens the system battery optimization list. Needs no special permission. */
    fun openBatteryOptimizationSettings(ctx: Context) {
        launchFirst(
            ctx,
            Intent(SystemSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appDetailsIntent(ctx),
        )
    }

    /** Opens the system Bluetooth settings (to pair the car or switch Bluetooth on). */
    fun openBluetoothSettings(ctx: Context) {
        launchFirst(ctx, Intent(SystemSettings.ACTION_BLUETOOTH_SETTINGS), Intent(SystemSettings.ACTION_SETTINGS))
    }

    private fun appDetailsIntent(ctx: Context): Intent =
        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))

    /** Starts the first intent that resolves. Settings pages differ between OEM builds. */
    private fun launchFirst(ctx: Context, vararg intents: Intent) {
        for (intent in intents) {
            if (ctx !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No activity for ${intent.action}", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "Not allowed to open ${intent.action}", e)
            }
        }
    }
}
