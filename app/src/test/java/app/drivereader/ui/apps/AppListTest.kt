package app.drivereader.ui.apps

import app.drivereader.core.ReadMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppListTest {

    private val whatsapp = LaunchableApp("com.whatsapp", "WhatsApp")
    private val maps = LaunchableApp("com.google.android.apps.maps", "Maps")
    private val calendar = LaunchableApp("com.google.android.calendar", "Calendar")
    private val bank = LaunchableApp("com.example.bank", "bank")

    @Test
    fun fromLauncherEntries_dedupesAndSkipsOwnPackage() {
        val result = AppList.fromLauncherEntries(
            listOf(
                "com.whatsapp" to "WhatsApp",
                "app.drivereader" to "Drive Reader",
                "com.whatsapp" to "WhatsApp Business shortcut",
                "com.example.nolabel" to null,
                "com.example.nolabel" to "  Named later ",
                "" to "Broken",
                "com.example.blank" to "   ",
            ),
            ownPackage = "app.drivereader",
        )
        assertEquals(
            listOf(
                LaunchableApp("com.whatsapp", "WhatsApp"),
                LaunchableApp("com.example.nolabel", "Named later"),
                LaunchableApp("com.example.blank", "com.example.blank"),
            ),
            result,
        )
    }

    @Test
    fun sort_putsReadAppsFirstThenAlphabetical() {
        val modes = mapOf(whatsapp.packageName to ReadMode.FULL, maps.packageName to ReadMode.SILENT)
        val sorted = AppList.sort(listOf(maps, calendar, whatsapp, bank), Locale.US) {
            modes[it] ?: ReadMode.ANNOUNCE
        }
        assertEquals(listOf(whatsapp, bank, calendar, maps), sorted)
    }

    @Test
    fun sort_isCaseInsensitive() {
        val sorted = AppList.sort(listOf(calendar, bank), Locale.US) { ReadMode.ANNOUNCE }
        assertEquals(listOf(bank, calendar), sorted)
    }

    @Test
    fun filter_matchesLabelOrPackageIgnoringCase() {
        val apps = listOf(whatsapp, maps, calendar, bank)
        assertEquals(listOf(whatsapp), AppList.filter(apps, "whats"))
        assertEquals(listOf(maps, calendar), AppList.filter(apps, "GOOGLE"))
        assertEquals(apps, AppList.filter(apps, "   "))
        assertEquals(emptyList<LaunchableApp>(), AppList.filter(apps, "zzz"))
    }
}
