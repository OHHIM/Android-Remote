package com.androidremote.app.tv.adb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvShellTest {

    @Test
    fun `am start output that names the intent is a success`() {
        assertTrue(amStartSucceeded("Starting: Intent { act=android.settings.SETTINGS }"))
    }

    @Test
    fun `an unresolved intent is a failure`() {
        assertFalse(amStartSucceeded(
            "Starting: Intent { act=android.settings.SETTINGS }\n" +
                "Error: Activity not started, unable to resolve Intent { act=android.settings.SETTINGS flg=0x10000000 }",
        ))
    }

    @Test
    fun `a security exception or no output is a failure`() {
        assertFalse(amStartSucceeded("Exception occurred while executing: java.lang.SecurityException"))
        assertFalse(amStartSucceeded(""))
    }
}
