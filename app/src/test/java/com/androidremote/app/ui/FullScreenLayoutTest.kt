package com.androidremote.app.ui

import androidx.compose.ui.unit.dp
import com.androidremote.app.ui.remote.fullScreenLayout
import com.androidremote.app.ui.theme.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FullScreenLayoutTest {

    @Test
    fun `on a wide phone the picture fills the height and the buttons take the rest`() {
        val layout = fullScreenLayout(915.dp, 412.dp, withButtons = true)
        assertEquals(412f, layout.pictureSize.height.value, 0.01f)
        assertEquals(412f * 16 / 9, layout.pictureSize.width.value, 0.01f)
        assertEquals(0f, layout.picture.x.value, 0.01f)
        val panelWidth = 915f - 412f * 16 / 9
        assertEquals(panelWidth, layout.panelSize!!.width.value, 0.01f)
        assertEquals(915f - panelWidth, layout.panel!!.x.value, 0.01f)
    }

    @Test
    fun `without buttons the picture is centred`() {
        val layout = fullScreenLayout(915.dp, 412.dp, withButtons = false)
        assertEquals((915f - 412f * 16 / 9) / 2, layout.picture.x.value, 0.01f)
        assertNull(layout.panel)
    }

    @Test
    fun `on a 16 by 9 screen the buttons keep their minimum width over the picture`() {
        val layout = fullScreenLayout(640.dp, 360.dp, withButtons = true)
        assertEquals(Tokens.FullScreenPanelMinWidth.value, layout.panelSize!!.width.value, 0.01f)
        assertEquals(640f, layout.pictureSize.width.value, 0.01f)
    }

    @Test
    fun `a screen narrower than 16 by 9 letterboxes the picture vertically`() {
        val layout = fullScreenLayout(400.dp, 300.dp, withButtons = false)
        assertEquals(400f, layout.pictureSize.width.value, 0.01f)
        assertEquals(225f, layout.pictureSize.height.value, 0.01f)
        assertEquals(37.5f, layout.picture.y.value, 0.01f)
    }
}
