package app.drivereader.driving

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivingLogicTest {
    private val car = "AA:BB:CC:DD:EE:FF"

    @Test
    fun pauseEndAddsMinutes() {
        assertEquals(1_000L + 15 * 60_000L, DrivingLogic.pauseEnd(1_000L, 15))
    }

    @Test
    fun pauseMinutesAreClamped() {
        assertEquals(1_000L + 60_000L, DrivingLogic.pauseEnd(1_000L, 0))
        assertEquals(1_000L + 60_000L, DrivingLogic.pauseEnd(1_000L, -5))
        assertEquals(DrivingLogic.MAX_PAUSE_MINUTES, DrivingLogic.clampMinutes(100_000))
    }

    @Test
    fun carConnectTurnsOn() {
        assertEquals(true, DrivingLogic.carDecision(true, car, car, autoStartWithCar = true, currentlyOn = false))
    }

    @Test
    fun carDisconnectTurnsOff() {
        assertEquals(false, DrivingLogic.carDecision(false, car, car, autoStartWithCar = true, currentlyOn = true))
    }

    @Test
    fun carAddressMatchIgnoresCase() {
        assertEquals(true, DrivingLogic.carDecision(true, car.lowercase(), car, true, false))
    }

    @Test
    fun carDecisionNoOpCases() {
        // Auto start disabled.
        assertNull(DrivingLogic.carDecision(true, car, car, autoStartWithCar = false, currentlyOn = false))
        // Other device.
        assertNull(DrivingLogic.carDecision(true, "11:22:33:44:55:66", car, true, false))
        // No car chosen.
        assertNull(DrivingLogic.carDecision(true, car, null, true, false))
        // Unknown device address.
        assertNull(DrivingLogic.carDecision(true, null, car, true, false))
        // Already in the requested state.
        assertNull(DrivingLogic.carDecision(true, car, car, true, currentlyOn = true))
        assertNull(DrivingLogic.carDecision(false, car, car, true, currentlyOn = false))
    }

    @Test
    fun staleResume() {
        assertFalse(DrivingLogic.isStaleResume(0L, 5_000L))
        assertFalse(DrivingLogic.isStaleResume(5_000L, 5_000L))
        assertTrue(DrivingLogic.isStaleResume(5_000L, 9_000L))
        assertTrue(DrivingLogic.isStaleResume(5_000L, 0L))
    }

    @Test
    fun restoreDecision() {
        assertEquals(DrivingLogic.Restore.NOTHING, DrivingLogic.restoreDecision(true, 0L, 100L))
        assertEquals(DrivingLogic.Restore.RESCHEDULE_ALARM, DrivingLogic.restoreDecision(true, 200L, 100L))
        assertEquals(DrivingLogic.Restore.CLEAR_PAUSE, DrivingLogic.restoreDecision(true, 50L, 100L))
        assertEquals(DrivingLogic.Restore.CLEAR_PAUSE, DrivingLogic.restoreDecision(false, 200L, 100L))
    }

    @Test
    fun bodyTextPrefersLastMessage() {
        assertEquals("WhatsApp. Ana says: hi", DrivingLogic.bodyText("  WhatsApp. Ana says: hi ", true, "idle", "paused"))
        assertEquals("paused", DrivingLogic.bodyText(null, true, "idle", "paused"))
        assertEquals("idle", DrivingLogic.bodyText("   ", false, "idle", "paused"))
    }
}
