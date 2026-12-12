package app.drivereader.ui.system

import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.drivereader.ui.UiPrefs

/**
 * Snapshot of one runtime permission for the UI.
 *
 * @property isRuntime false on Android versions where the permission does not exist as a runtime
 *   permission (it is then always treated as granted)
 * @property isBlocked the system stopped showing the dialog, so [request] most likely ends up in
 *   the app's system settings (it still tries the dialog first, in case the permission was reset)
 */
class RuntimePermission internal constructor(
    val permission: String,
    val isRuntime: Boolean,
    val isGranted: Boolean,
    val isBlocked: Boolean,
    private val onRequest: () -> Unit,
) {
    /** Shows the system permission dialog, or the app settings when the system will not show it. */
    fun request() = onRequest()
}

/**
 * Tracks [permission], which is a runtime permission from [sinceSdk] on. Status is re-read on
 * every [resumeTick] (see [rememberResumeTick]) and after each permission dialog result.
 */
@Composable
fun rememberRuntimePermission(permission: String, sinceSdk: Int, resumeTick: Int): RuntimePermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val isRuntime = Build.VERSION.SDK_INT >= sinceSdk
    var resultTick by remember { mutableIntStateOf(0) }
    // Captured when the dialog is requested; plain holders because they never drive the UI.
    val requestState = remember { RequestState() }

    val granted = remember(permission, resumeTick, resultTick) {
        !isRuntime ||
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
    val blocked = remember(permission, resumeTick, resultTick, granted) {
        !granted && UiPrefs.permissionBlocked(context, permission)
    }
    LaunchedEffect(permission, granted) {
        // Granted from system settings after being blocked: forget the old flag.
        if (granted) UiPrefs.setPermissionBlocked(context, permission, false)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            UiPrefs.setPermissionBlocked(context, permission, false)
        } else if (activity != null) {
            val rationaleAfter = ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
            val elapsed = SystemClock.elapsedRealtime() - requestState.startedAt
            val noDialogShown = !rationaleAfter && elapsed < NO_DIALOG_THRESHOLD_MS
            // Dismissing the dialog (Back, tap outside) also reports "denied, no rationale", so that
            // alone does not mean blocked. Blocked means: the system answered without showing a
            // dialog, or the denial just switched the rationale flag from true to false.
            val deniedForGood = requestState.rationaleBefore && !rationaleAfter
            // A dialog that was shown (and dismissed or denied once) clears an old flag, for
            // example after the user reset the permission in system settings.
            UiPrefs.setPermissionBlocked(context, permission, noDialogShown || deniedForGood)
            if (noDialogShown) SystemStatus.openAppDetails(context)
        }
        resultTick++
    }

    return RuntimePermission(
        permission = permission,
        isRuntime = isRuntime,
        isGranted = granted,
        isBlocked = blocked,
        onRequest = {
            if (!granted) {
                // Always try the dialog first: if the system no longer shows it, the result comes
                // back at once and the callback opens the app's settings instead.
                requestState.rationaleBefore = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                requestState.startedAt = SystemClock.elapsedRealtime()
                launcher.launch(permission)
            }
        },
    )
}

private class RequestState {
    var rationaleBefore: Boolean = false
    var startedAt: Long = 0L
}

/** A denial faster than this came without a dialog (nobody can read and dismiss one this fast). */
private const val NO_DIALOG_THRESHOLD_MS = 400L
