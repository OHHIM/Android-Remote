package com.androidremote.app.live

import com.androidremote.app.tv.KeyCodes
import org.junit.Assert.assertEquals
import org.junit.Test

class GesturesTest {

    @Test
    fun `small movements add up to one press`() {
        val stepper = DragStepper(stepPx = 100f)
        assertEquals(emptyList<Int>(), stepper.drag(40f, 0f))
        assertEquals(emptyList<Int>(), stepper.drag(40f, 5f))
        assertEquals(listOf(KeyCodes.DPAD_RIGHT), stepper.drag(30f, 0f))
    }

    @Test
    fun `a long drag sends one press per step`() {
        val stepper = DragStepper(stepPx = 100f)
        assertEquals(List(3) { KeyCodes.DPAD_UP }, stepper.drag(0f, -350f))
        assertEquals(listOf(KeyCodes.DPAD_UP), stepper.drag(0f, -50f))
    }

    @Test
    fun `the dominant axis decides the direction`() {
        val stepper = DragStepper(stepPx = 100f)
        assertEquals(listOf(KeyCodes.DPAD_DOWN), stepper.drag(60f, 120f))
        assertEquals(listOf(KeyCodes.DPAD_LEFT), DragStepper(100f).drag(-150f, 90f))
    }

    @Test
    fun `slow releases are not flicks and fast ones are capped`() {
        assertEquals(0, flickPresses(500f))
        assertEquals(0, flickPresses(1000f))
        assertEquals(1, flickPresses(1200f))
        assertEquals(3, flickPresses(2500f))
        assertEquals(8, flickPresses(50_000f))
    }

    @Test
    fun `a flick goes along its fastest axis`() {
        assertEquals(KeyCodes.DPAD_RIGHT, flickKey(2000f, 300f))
        assertEquals(KeyCodes.DPAD_UP, flickKey(100f, -1500f))
    }

    @Test
    fun `flick presses slow down`() {
        assertEquals(70L, flickDelayMs(0))
        assertEquals(91L, flickDelayMs(1))
        assertEquals(118L, flickDelayMs(2))
    }
}
