package com.androidremote.app.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackCheckTest {

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `an all-black frame is black`() {
        assertTrue(isBlackFrame(IntArray(576) { rgb(0, 0, 0) }))
    }

    @Test
    fun `a menu is not black`() {
        assertFalse(isBlackFrame(IntArray(576) { rgb(40, 40, 40) }))
    }

    @Test
    fun `player controls over black video still count as black`() {
        val pixels = IntArray(100) { if (it < 7) rgb(255, 255, 255) else rgb(5, 5, 5) }
        assertTrue(isBlackFrame(pixels))
    }

    @Test
    fun `a dark scene with some light is not black`() {
        val pixels = IntArray(100) { if (it < 10) rgb(200, 180, 90) else rgb(10, 10, 10) }
        assertFalse(isBlackFrame(pixels))
    }

    @Test
    fun `one bright channel is enough to not be dark`() {
        assertFalse(isBlackFrame(IntArray(10) { rgb(0, 0, 30) }))
    }

    @Test
    fun `the D-pad comes back only after 1500 ms of black`() {
        val switch = BlackSwitch()
        switch.update(black = false, nowMs = 0)
        assertTrue(switch.update(black = false, nowMs = 1000))
        assertTrue(switch.update(black = true, nowMs = 1100))
        assertTrue(switch.update(black = true, nowMs = 2500))
        assertFalse(switch.update(black = true, nowMs = 2600))
    }

    @Test
    fun `a short dark moment does not switch`() {
        val switch = BlackSwitch()
        switch.update(false, 0); switch.update(false, 1000)
        switch.update(true, 1100)
        assertTrue(switch.update(false, 1600))
        assertTrue(switch.update(true, 1700))
        assertTrue(switch.update(true, 3100))
    }

    @Test
    fun `the picture returns after 1000 ms of showing something`() {
        val switch = BlackSwitch()
        assertFalse(switch.update(false, 0))
        assertFalse(switch.update(false, 999))
        assertTrue(switch.update(false, 1000))
    }

    @Test
    fun `reset goes back to the D-pad`() {
        val switch = BlackSwitch()
        switch.update(false, 0); switch.update(false, 1000)
        switch.reset()
        assertEquals(false, switch.showPicture)
    }
}
