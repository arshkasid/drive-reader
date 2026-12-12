package app.drivereader.surfaces

import app.drivereader.core.DrivingSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceStatusTest {
    private val now = 1_700_000_000_000L

    @Test
    fun offWhenDrivingModeIsOff() {
        assertEquals(SurfaceMode.OFF, SurfaceStatus.mode(DrivingSnapshot(false, 0L, null), now))
    }

    @Test
    fun offWinsOverAStalePause() {
        assertEquals(SurfaceMode.OFF, SurfaceStatus.mode(DrivingSnapshot(false, now + 60_000L, null), now))
    }

    @Test
    fun onWhenNotPaused() {
        assertEquals(SurfaceMode.ON, SurfaceStatus.mode(DrivingSnapshot(true, 0L, null), now))
    }

    @Test
    fun pausedWhilePauseRuns() {
        assertEquals(SurfaceMode.PAUSED, SurfaceStatus.mode(DrivingSnapshot(true, now + 1L, null), now))
    }

    @Test
    fun expiredPauseCountsAsOn() {
        assertEquals(SurfaceMode.ON, SurfaceStatus.mode(DrivingSnapshot(true, now, null), now))
        assertEquals(SurfaceMode.ON, SurfaceStatus.mode(DrivingSnapshot(true, now - 1L, null), now))
    }

    @Test
    fun lastMessageNullOrBlankIsNull() {
        assertNull(SurfaceStatus.lastMessage(null))
        assertNull(SurfaceStatus.lastMessage(""))
        assertNull(SurfaceStatus.lastMessage("  \n\t "))
    }

    @Test
    fun lastMessageCollapsesWhitespace() {
        assertEquals("Anna says: hi there", SurfaceStatus.lastMessage("  Anna says:\n hi   there "))
    }

    @Test
    fun lastMessageIsCapped() {
        val long = "word ".repeat(200)
        val result = SurfaceStatus.lastMessage(long)!!
        assertTrue(result.length <= SurfaceStatus.MAX_MESSAGE_CHARS)
        assertTrue(result.endsWith("..."))
    }

    @Test
    fun shortMessageIsUnchanged() {
        val text = "x".repeat(SurfaceStatus.MAX_MESSAGE_CHARS)
        assertEquals(text, SurfaceStatus.lastMessage(text))
    }
}
