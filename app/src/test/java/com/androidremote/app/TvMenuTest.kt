package com.androidremote.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvMenuTest {
    @Test
    fun `a new TCL window means the menu opened`() {
        assertTrue(tvMenuOpened("tcl-windows 1 2\n  mCurrentFocus=Window{1 u0 com.stremio.one/com.stremio.tv.MainActivity}"))
    }

    @Test
    fun `a focused TCL window means the menu opened`() {
        assertTrue(tvMenuOpened("tcl-windows 0 0\n  mCurrentFocus=Window{1 u0 com.tcl.settings/com.tcl.settings.MainActivity}"))
    }

    @Test
    fun `no new window and other focus means it did not`() {
        assertFalse(tvMenuOpened("tcl-windows 1 1\n  mCurrentFocus=Window{1 u0 com.android.tv.settings/com.android.tv.settings.MainSettings}"))
        assertFalse(tvMenuOpened(""))
    }

    @Test
    fun `attempt command wraps the command between two window counts`() {
        val script = tvMenuAttempt("am broadcast -a com.tcl.showsetting -p com.tcl.settings")
        assertTrue(script.contains("am broadcast -a com.tcl.showsetting -p com.tcl.settings >/dev/null 2>&1; sleep 1;"))
        assertTrue(script.contains("echo \"tcl-windows \$b \$a\""))
    }
}
