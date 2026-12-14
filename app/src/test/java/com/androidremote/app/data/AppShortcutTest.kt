package com.androidremote.app.data

import com.androidremote.app.tv.appLinkFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppShortcutTest {

    @Test
    fun `an app button survives storing`() {
        val app = AppShortcut("com.stremio.one", "Stremio")
        assertEquals(app, AppShortcut.decode(app.encode()))
    }

    @Test
    fun `a name cannot break the stored form`() {
        val stored = AppShortcut("com.x.y", "A|B\nC").encode()
        assertEquals(AppShortcut("com.x.y", "A B C"), AppShortcut.decode(stored))
    }

    @Test
    fun `colours survive storing, including white and black`() {
        val app = AppShortcut("com.stremio.one", "Stremio", background = 0xFF7B5BF5.toInt(), text = 0xFFFFFFFF.toInt())
        assertEquals(app, AppShortcut.decode(app.encode()))
        val dark = AppShortcut("a.b", "B", background = 0xFF000000.toInt(), text = null)
        assertEquals(dark, AppShortcut.decode(dark.encode()))
    }

    @Test
    fun `older stored buttons without colours still load`() {
        assertEquals(AppShortcut("com.x.y", "Name"), AppShortcut.decode("com.x.y|Name"))
    }

    @Test
    fun `nothing stored is no app`() {
        assertNull(AppShortcut.decode(null))
        assertNull(AppShortcut.decode(""))
        assertNull(AppShortcut.decode("|Name"))
    }

    @Test
    fun `a package without a name uses the package`() {
        assertEquals(AppShortcut("com.x.y", "com.x.y"), AppShortcut.decode("com.x.y"))
    }

    @Test
    fun `packages become market launch links and links stay as they are`() {
        assertEquals("market://launch?id=com.stremio.one", appLinkFor("com.stremio.one"))
        assertEquals("https://www.netflix.com/title/1", appLinkFor("https://www.netflix.com/title/1"))
    }
}
