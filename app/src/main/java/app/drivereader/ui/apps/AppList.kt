package app.drivereader.ui.apps

import app.drivereader.core.ReadMode
import java.text.Collator
import java.util.Locale

/** One launchable app as shown in the Apps list. */
data class LaunchableApp(val packageName: String, val label: String)

/** Pure list logic for the Apps screen (kept free of Android types so it can be unit tested). */
object AppList {

    /**
     * Turns raw (packageName, label) launcher entries into one entry per package, without
     * [ownPackage]. Apps with several launcher activities keep their first non-blank label;
     * a blank label falls back to the package name.
     */
    fun fromLauncherEntries(entries: List<Pair<String, String?>>, ownPackage: String): List<LaunchableApp> {
        val byPackage = LinkedHashMap<String, String>()
        for ((pkg, rawLabel) in entries) {
            if (pkg == ownPackage || pkg.isBlank()) continue
            val label = rawLabel?.trim().orEmpty()
            val existing = byPackage[pkg]
            if (existing == null || (existing == pkg && label.isNotEmpty())) {
                byPackage[pkg] = label.ifEmpty { pkg }
            }
        }
        return byPackage.map { (pkg, label) -> LaunchableApp(pkg, label) }
    }

    /** Apps set to [ReadMode.FULL] first, then everything else, each group by label. */
    fun sort(
        apps: List<LaunchableApp>,
        locale: Locale = Locale.getDefault(),
        modeOf: (String) -> ReadMode,
    ): List<LaunchableApp> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        return apps.sortedWith(
            compareBy<LaunchableApp> { if (modeOf(it.packageName) == ReadMode.FULL) 0 else 1 }
                .thenComparator { a, b -> collator.compare(a.label, b.label) }
                .thenBy { it.packageName },
        )
    }

    /** Keeps apps whose label or package name contains [query] (case insensitive). Keeps order. */
    fun filter(apps: List<LaunchableApp>, query: String): List<LaunchableApp> {
        val q = query.trim()
        if (q.isEmpty()) return apps
        return apps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }
}
