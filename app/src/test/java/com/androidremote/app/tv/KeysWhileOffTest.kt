package com.androidremote.app.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeysWhileOffTest {
    @Test
    fun `only power keys reach a TV that is off`() {
        assertTrue(KeyCodes.allowedWhileOff(KeyCodes.POWER))
        assertTrue(KeyCodes.allowedWhileOff(KeyCodes.TV_POWER))
        assertTrue(KeyCodes.allowedWhileOff(KeyCodes.SLEEP))
        // The connection log showed volume keys sent after power-off and the TV back on.
        assertFalse(KeyCodes.allowedWhileOff(KeyCodes.VOLUME_UP))
        assertFalse(KeyCodes.allowedWhileOff(KeyCodes.VOLUME_DOWN))
        assertFalse(KeyCodes.allowedWhileOff(KeyCodes.HOME))
        assertFalse(KeyCodes.allowedWhileOff(KeyCodes.DPAD_CENTER))
    }
}
