package com.androidremote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvAppLauncherTest {
    @Test
    fun `monkey output tells launched from not launched`() {
        assertTrue(monkeyLaunched("  bash arg: -p\n  bash arg: com.stremio.one\nEvents injected: 1\n## Network stats: elapsed time=24ms"))
        assertFalse(monkeyLaunched("** No activities found to run, monkey aborted."))
        assertFalse(monkeyLaunched(""))
    }

    @Test
    fun `only plain package names reach the shell`() {
        assertTrue(isPackageName("com.stremio.one"))
        assertTrue(isPackageName("com.google.android.youtube.tv"))
        assertFalse(isPackageName("com.x; reboot"))
        assertFalse(isPackageName("com.x y"))
        assertFalse(isPackageName("single"))
        assertFalse(isPackageName("market://launch?id=com.x"))
    }

    @Test
    fun `command starts the app's TV launcher entry`() {
        assertEquals(
            "monkey -p com.stremio.one -c android.intent.category.LEANBACK_LAUNCHER 1",
            launchCommand("com.stremio.one", "android.intent.category.LEANBACK_LAUNCHER"),
        )
    }
}
