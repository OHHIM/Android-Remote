package com.androidremote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvTyperTest {
    @Test
    fun `spaces become %s and the text is quoted`() {
        assertEquals("input text 'the%sbear'", inputTextCommand("the bear"))
    }

    @Test
    fun `shell characters can't escape the quotes`() {
        assertEquals("input text 'it'\\''s;%s\$(reboot)%s&%s|'", inputTextCommand("it's; \$(reboot) & |"))
    }

    @Test
    fun `only printable ASCII is typed`() {
        assertTrue(canType("Stranger Things 4!"))
        assertFalse(canType("café"))
        assertFalse(canType("hi 👋"))
        assertFalse(canType("line\nbreak"))
        assertFalse(canType(""))
        assertNull(inputTextCommand("café"))
    }
}
