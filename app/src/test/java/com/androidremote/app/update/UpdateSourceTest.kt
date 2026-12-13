package com.androidremote.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSourceTest {

    @Test
    fun `reads the build number from version txt`() {
        assertEquals(42, UpdateSource.parseBuildNumber("42\n"))
        assertEquals(7, UpdateSource.parseBuildNumber("  7  \nignored"))
    }

    @Test
    fun `rejects a version file that is not a build number`() {
        assertNull(UpdateSource.parseBuildNumber(""))
        assertNull(UpdateSource.parseBuildNumber("<!DOCTYPE html>"))
        assertNull(UpdateSource.parseBuildNumber("0"))
        assertNull(UpdateSource.parseBuildNumber("-3"))
    }

    @Test
    fun `only a higher build number is an update`() {
        assertTrue(UpdateSource.isNewer(available = 12, installed = 11))
        assertFalse(UpdateSource.isNewer(available = 11, installed = 11))
        assertFalse(UpdateSource.isNewer(available = 10, installed = 11))
    }

    @Test
    fun `debug and release builds each update to their own kind`() {
        assertEquals("https://github.com/OHHIM/Android-Remote/releases/latest/download/android-remote-debug.apk", UpdateSource.apkUrl(debug = true))
        assertEquals("https://github.com/OHHIM/Android-Remote/releases/latest/download/android-remote-release.apk", UpdateSource.apkUrl(debug = false))
        assertEquals("https://github.com/OHHIM/Android-Remote/releases/latest/download/version.txt", UpdateSource.versionUrl())
    }
}
