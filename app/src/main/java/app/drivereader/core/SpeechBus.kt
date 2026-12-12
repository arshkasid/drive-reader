package app.drivereader.core

/** Implemented by the notification reader service while it is alive. */
interface SpeechHandler {
    fun stop()
    fun repeatLast()
    fun speakNow(text: String)
}

/** The reader service registers itself in onCreate and clears itself in onDestroy. */
object SpeechBus {
    @Volatile
    var handler: SpeechHandler? = null
}
