package com.androidremote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    @Test
    fun `timer ends the chosen minutes after it starts`() {
        assertEquals(1_000L + 90 * 60_000L, sleepTimerEnd(1_000L, 90))
    }

    @Test
    fun `wheels offer up to 12 h 55 min in 5 minute steps, with 30 min available`() {
        assertEquals(0, SLEEP_HOUR_STEPS.first())
        assertEquals(12, SLEEP_HOUR_STEPS.last())
        assertEquals((0..55 step 5).toList(), SLEEP_MINUTE_STEPS)
        assertTrue(30 in SLEEP_MINUTE_STEPS)
    }
}
