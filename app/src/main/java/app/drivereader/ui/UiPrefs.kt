package app.drivereader.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Small UI-only flags, stored in the "ui" SharedPreferences file (separate from user settings). */
object UiPrefs {
    private const val PREFS = "ui"
    private const val KEY_SETUP_DONE = "setup_done"
    private const val KEY_PERMISSION_BLOCKED_PREFIX = "permission_blocked_"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True once the user went through the setup flow at least once. */
    fun setupDone(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SETUP_DONE, false)

    fun setSetupDone(ctx: Context, done: Boolean) =
        prefs(ctx).edit { putBoolean(KEY_SETUP_DONE, done) }

    /**
     * True when a runtime permission was denied and the system will no longer show its dialog
     * ("Don't ask again"). The UI then sends the user to the app's system settings instead.
     */
    fun permissionBlocked(ctx: Context, permission: String): Boolean =
        prefs(ctx).getBoolean(KEY_PERMISSION_BLOCKED_PREFIX + permission, false)

    fun setPermissionBlocked(ctx: Context, permission: String, blocked: Boolean) =
        prefs(ctx).edit {
            if (blocked) putBoolean(KEY_PERMISSION_BLOCKED_PREFIX + permission, true)
            else remove(KEY_PERMISSION_BLOCKED_PREFIX + permission)
        }
}
