package com.androidremote.app.update

/**
 * Where updates come from: the newest GitHub Release of this repository. CI publishes one for
 * every push to main, with the build number in `version.txt` and both APKs attached. The
 * `releases/latest/download/` links need no sign-in and no API calls.
 */
object UpdateSource {
    const val LATEST = "https://github.com/OHHIM/Android-Remote/releases/latest/download/"
    const val VERSION_FILE = "version.txt"

    /** The APK of the same kind as the installed one: debug builds update to debug builds. */
    fun apkName(debug: Boolean): String = if (debug) "android-remote-debug.apk" else "android-remote-release.apk"

    fun versionUrl(): String = LATEST + VERSION_FILE

    fun apkUrl(debug: Boolean): String = LATEST + apkName(debug)

    /** The build number in `version.txt` (its first line), or null if the file is not a number. */
    fun parseBuildNumber(text: String): Int? = text.lineSequence().firstOrNull()?.trim()?.toIntOrNull()?.takeIf { it > 0 }

    /** Whether [available] should replace the installed build [installed]. */
    fun isNewer(available: Int, installed: Int): Boolean = available > installed
}
