package app.drivereader.ui

/** Navigation destinations of the app. The values double as MainActivity.EXTRA_OPEN_SCREEN values. */
object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val APPS = "apps"
    const val SETTINGS = "settings"

    val all: Set<String> = setOf(HOME, SETUP, APPS, SETTINGS)
}
