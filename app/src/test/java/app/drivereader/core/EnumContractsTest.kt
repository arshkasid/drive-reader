package app.drivereader.core

import org.junit.Assert.assertEquals
import org.junit.Test

class EnumContractsTest {
    @Test
    fun maxLengthChars() {
        assertEquals(120, MaxLength.SHORT.chars)
        assertEquals(250, MaxLength.MEDIUM.chars)
        assertEquals(500, MaxLength.LONG.chars)
    }

    @Test
    fun actionsArePrefixed() {
        listOf(
            Actions.STOP_SPEAKING, Actions.REPEAT_LAST, Actions.PAUSE, Actions.RESUME,
            Actions.TOGGLE, Actions.TURN_ON, Actions.TURN_OFF,
        ).forEach { assert(it.startsWith(Actions.PREFIX)) }
    }

    @Test
    fun defaults() {
        assertEquals(ReadMode.ANNOUNCE, Settings.DEFAULT_MODE)
        assertEquals(MaxLength.MEDIUM, Settings.DEFAULT_MAX_LENGTH)
        assertEquals(CodeHandling.SAY_SNIPPET, Settings.DEFAULT_CODE_HANDLING)
    }
}
