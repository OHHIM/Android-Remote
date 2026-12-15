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
    fun `command starts the app's TV launcher entry, falling back to monkey`() {
        val command = launchCommand("com.stremio.one", "android.intent.category.LEANBACK_LAUNCHER")
        assertTrue(command.contains("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER com.stremio.one"))
        assertTrue(command.contains("am start -n \"\$c\""))
        assertTrue(command.contains("monkey -p com.stremio.one -c android.intent.category.LEANBACK_LAUNCHER 1"))
    }

    @Test
    fun `am start output counts as launched`() {
        assertTrue(launched("Starting: Intent { cmp=com.stremio.one/.MainActivity }"))
        assertTrue(launched("Starting: Intent { cmp=com.x/.A }\nWarning: Activity not started, its current task has been brought to the front"))
        assertFalse(launched("Starting: Intent { cmp=com.x/.A }\nError type 3\nError: Activity class {com.x/com.x.A} does not exist."))
        assertTrue(launched("Events injected: 1"))
    }
}
