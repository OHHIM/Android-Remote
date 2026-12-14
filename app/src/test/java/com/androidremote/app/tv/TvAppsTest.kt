package com.androidremote.app.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class TvAppsTest {

    @Test
    fun `brief query-activities output gives the packages`() {
        val output = """
            3 activities found:
              com.stremio.one/com.stremio.tv.MainActivity
              com.google.android.youtube.tv/com.google.android.apps.youtube.tv.activity.ShellActivity
              com.stremio.one/.Other
        """.trimIndent()
        assertEquals(listOf("com.stremio.one", "com.google.android.youtube.tv"), parsePackages(output))
    }

    @Test
    fun `pm list packages output gives the packages`() {
        assertEquals(listOf("org.videolan.vlc", "is.xyz.mpv"), parsePackages("package:org.videolan.vlc\npackage:is.xyz.mpv\n"))
    }

    @Test
    fun `full query output gives the packages from packageName fields`() {
        val output = "  Activity #0:\n    ActivityInfo:\n      name=com.netflix.ninja.MainActivity\n      packageName=com.netflix.ninja\n"
        assertEquals(listOf("com.netflix.ninja"), parsePackages(output))
    }

    @Test
    fun `errors and other text give nothing`() {
        assertEquals(emptyList<String>(), parsePackages("Error: unknown option --brief\nNo activities found"))
    }

    @Test
    fun `names are guessed from the package`() {
        assertEquals("Stremio", guessAppName("com.stremio.one"))
        assertEquals("Netflix", guessAppName("com.netflix.ninja"))
        assertEquals("YouTube", guessAppName("com.google.android.youtube.tv"))
        assertEquals("Example", guessAppName("de.example.mytv.app"))
        assertEquals("Smarttube", guessAppName("com.liskovsoft.smarttube".replace("liskovsoft.", "")))
    }
}
