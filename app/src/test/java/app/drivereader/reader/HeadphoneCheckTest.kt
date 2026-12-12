package app.drivereader.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadphoneCheckTest {
    // AudioDeviceInfo constant values, hard coded because android.jar stubs are not real here.
    private val builtinSpeaker = 2
    private val wiredHeadset = 3
    private val wiredHeadphones = 4
    private val a2dp = 8
    private val sco = 7
    private val usbHeadset = 22
    private val bleHeadset = 26

    @Test
    fun headphoneTypes() {
        for (t in listOf(wiredHeadset, wiredHeadphones, a2dp, sco, usbHeadset)) {
            assertTrue(HeadphoneCheck.isHeadphoneType(t, sdkInt = 26))
        }
        assertFalse(HeadphoneCheck.isHeadphoneType(builtinSpeaker, sdkInt = 35))
    }

    @Test
    fun hearingAidAndLeAudioOutputs() {
        val hearingAid = 23
        val bleSpeaker = 27
        val bleBroadcast = 30
        assertFalse(HeadphoneCheck.isHeadphoneType(hearingAid, sdkInt = 27))
        assertTrue(HeadphoneCheck.isHeadphoneType(hearingAid, sdkInt = 28))
        assertFalse(HeadphoneCheck.isHeadphoneType(bleSpeaker, sdkInt = 30))
        assertTrue(HeadphoneCheck.isHeadphoneType(bleSpeaker, sdkInt = 31))
        assertFalse(HeadphoneCheck.isHeadphoneType(bleBroadcast, sdkInt = 32))
        assertTrue(HeadphoneCheck.isHeadphoneType(bleBroadcast, sdkInt = 33))
    }

    @Test
    fun bleHeadsetOnlyOnApi31() {
        assertFalse(HeadphoneCheck.isHeadphoneType(bleHeadset, sdkInt = 30))
        assertTrue(HeadphoneCheck.isHeadphoneType(bleHeadset, sdkInt = 31))
    }
}
