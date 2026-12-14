package com.androidremote.app.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorsTest {

    private val purple = 0xFF7B5BF5.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()

    private fun near(expected: Int, actual: Int) {
        for (shift in listOf(16, 8, 0)) {
            assertTrue(kotlin.math.abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) <= 16)
        }
    }

    @Test
    fun `a white logo on purple gives a purple button with white text`() {
        val pixels = IntArray(100) { if (it < 70) purple else white }
        val colors = iconColors(pixels)!!
        near(purple, colors.background)
        near(white, colors.text)
    }

    @Test
    fun `a red logo on white gives a white button with red text`() {
        val pixels = IntArray(100) { if (it < 80) white else red }
        val colors = iconColors(pixels)!!
        near(white, colors.background)
        near(red, colors.text)
    }

    @Test
    fun `an accent too close to the background is replaced by black or white`() {
        val pixels = IntArray(100) { if (it < 80) 0xFF202020.toInt() else 0xFF3A3A3A.toInt() }
        assertEquals(white, iconColors(pixels)!!.text)
    }

    @Test
    fun `transparent pixels are ignored and an empty icon gives nothing`() {
        val pixels = IntArray(100) { if (it < 90) 0 else red }
        near(red, iconColors(pixels)!!.background)
        assertNull(iconColors(IntArray(10)))
    }

    @Test
    fun `readable text and contrast`() {
        assertEquals(black, readableTextColor(white))
        assertEquals(white, readableTextColor(black))
        assertEquals(21.0, contrastRatio(white, black), 0.01)
    }

    @Test
    fun `the icon url comes from the og image tag`() {
        val html = """<head><meta property="og:image" content="https://play-lh.googleusercontent.com/abc=w526-h296&amp;x=1"></head>"""
        assertEquals("https://play-lh.googleusercontent.com/abc=w526-h296&x=1", playIconUrl(html))
        assertNull(playIconUrl("<html></html>"))
    }
}
