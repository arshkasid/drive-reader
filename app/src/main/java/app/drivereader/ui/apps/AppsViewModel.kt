package app.drivereader.ui.apps

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Loads launchable apps and their icons off the main thread. */
class AppsViewModel(application: Application) : AndroidViewModel(application) {

    private val _apps = MutableStateFlow<List<LaunchableApp>?>(null)

    /** Launchable apps, unsorted; null while loading. */
    val apps: StateFlow<List<LaunchableApp>?> = _apps.asStateFlow()

    private val iconCache = LruCache<String, ImageBitmap>(ICON_CACHE_SIZE)

    init {
        viewModelScope.launch {
            _apps.value = withContext(Dispatchers.IO) { loadLaunchableApps() }
        }
    }

    /** Icon of [packageName] rendered at [sizePx], or null if it cannot be loaded. */
    suspend fun loadIcon(packageName: String, sizePx: Int): ImageBitmap? {
        val key = "$packageName@$sizePx"
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = getApplication<Application>().packageManager.getApplicationIcon(packageName)
                drawable.toBitmap(sizePx, sizePx).asImageBitmap().also { iconCache.put(key, it) }
            } catch (e: PackageManager.NameNotFoundException) {
                null
            } catch (e: RuntimeException) {
                Log.w(TAG, "Icon load failed for $packageName", e)
                null
            }
        }
    }

    private fun loadLaunchableApps(): List<LaunchableApp> {
        val app = getApplication<Application>()
        val pm = app.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        } catch (e: RuntimeException) {
            // Binder transaction too large on devices with a huge number of apps.
            Log.w(TAG, "queryIntentActivities failed", e)
            emptyList()
        }
        val entries = resolved.map { info ->
            val pkg = info.activityInfo?.packageName.orEmpty()
            val label = try {
                info.loadLabel(pm)?.toString()
            } catch (e: RuntimeException) {
                null
            }
            pkg to label
        }
        return AppList.fromLauncherEntries(entries, ownPackage = app.packageName)
    }

    private companion object {
        const val TAG = "DriveReaderApps"
        const val ICON_CACHE_SIZE = 200
    }
}
