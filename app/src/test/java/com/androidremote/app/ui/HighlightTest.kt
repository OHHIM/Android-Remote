package com.androidremote.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.androidremote.app.ui.theme.ButtonStyle
import com.androidremote.app.ui.theme.Tokens
import com.androidremote.app.ui.theme.invertedStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightTest {

    private val dark = ButtonStyle(fill = Color(0xFF1B1B1B), stroke = Color(0xFF0E0E0E), icon = Color(0xFFE3E3E3))

    @Test
    fun `a dark button becomes a light one with a dark icon`() {
        val style = invertedStyle(dark, Tokens.HighlightShift)
        assertTrue(style.fill.luminance() > 0.5f)
        assertTrue(style.icon.luminance() < style.fill.luminance())
    }

    @Test
    fun `the highlight is close to a swap but not an exact one`() {
        val style = invertedStyle(dark, Tokens.HighlightShift)
        assertNotEquals(dark.icon, style.fill)
        assertNotEquals(dark.fill, style.icon)
        assertEquals(dark.icon.luminance(), style.fill.luminance(), 0.15f)
    }

    @Test
    fun `no shift is an exact swap`() {
        val style = invertedStyle(dark, 0f)
        assertEquals(dark.icon, style.fill)
        assertEquals(dark.fill, style.icon)
    }

    @Test
    fun `presses darken a light highlight and lighten a dark one`() {
        assertTrue(invertedStyle(dark, Tokens.HighlightShift).pressed.luminance() < 0.1f)
        val light = ButtonStyle(fill = Color(0xFFE3E3E3), stroke = Color.Gray, icon = Color(0xFF1B1B1B))
        assertTrue(invertedStyle(light, Tokens.HighlightShift).pressed.luminance() > 0.9f)
    }

    @Test
    fun `the pressed overlay keeps the base strength`() {
        assertEquals(dark.pressed.alpha, invertedStyle(dark, Tokens.HighlightShift).pressed.alpha, 0.001f)
    }
}
