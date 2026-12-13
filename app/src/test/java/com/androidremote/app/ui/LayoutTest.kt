package com.androidremote.app.ui

import com.androidremote.app.ui.theme.Tokens
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutTest {

    private val row1 = listOf(Tokens.BackButton, Tokens.HomeButton, Tokens.PlayPauseButton)
    private val row2 = listOf(Tokens.MuteButton, Tokens.VolDownButton, Tokens.VolUpButton)

    @Test
    fun `bottom buttons all have the same width`() {
        (row1 + row2).forEach { assertEquals(Tokens.BottomColumnWidth, it.width, 0.001f) }
    }

    @Test
    fun `both bottom rows use the same columns`() {
        row1.zip(row2).forEach { (top, bottom) -> assertEquals(top.left, bottom.left, 0.001f) }
    }

    @Test
    fun `bottom rows keep the side margins and an even gap`() {
        for (row in listOf(row1, row2)) {
            assertEquals(Tokens.SideMargin, row.first().left, 0.001f)
            assertEquals(Tokens.RefWidthPx - Tokens.SideMargin, row.last().right, 0.001f)
            row.zipWithNext().forEach { (a, b) -> assertEquals(Tokens.BottomGap, b.left - a.right, 0.001f) }
        }
    }

    @Test
    fun `top row buttons share one height`() {
        val top = listOf(Tokens.SettingsButton, Tokens.DevicePill, Tokens.DropdownButton, Tokens.PowerButton)
        top.forEach { assertEquals(Tokens.TopRowHeight, it.height, 0.001f) }
    }
}
