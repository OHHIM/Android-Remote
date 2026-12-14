package com.androidremote.app.tv

import com.androidremote.app.RemoteController
import com.androidremote.app.tv.adb.TvShell

/** An app installed on the TV: its package and a readable name for it. */
data class TvApp(val packageName: String, val name: String)

/**
 * Lists the apps on the TV that have a TV launcher entry, over ADB (network debugging).
 * Android's shell gives package names but not app names, so names are guessed with [guessAppName].
 */
class TvApps(private val controller: RemoteController, private val shell: TvShell) {

    /** @throws Exception when the TV is not selected or ADB is not available. */
    suspend fun list(onApprovalNeeded: () -> Unit): List<TvApp> {
        val host = controller.state.value.selected?.host ?: error("No TV selected")
        val network = controller.wifiNetwork()
        val launchable = parsePackages(shell.run(host, network, QUERY_TV_APPS, onApprovalNeeded))
        // Older shells without query-activities: every app that was installed on top of the system.
        val packages = launchable.ifEmpty { parsePackages(shell.run(host, network, LIST_THIRD_PARTY, onApprovalNeeded)) }
        return packages.map { TvApp(it, guessAppName(it)) }.sortedBy { it.name.lowercase() }
    }

    private companion object {
        const val QUERY_TV_APPS =
            "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER"
        const val LIST_THIRD_PARTY = "pm list packages -3"
    }
}

private val PACKAGE_LINE = Regex("""^\s*(?:package:)?([a-zA-Z][\w]*(?:\.[\w]+)+)(?:/\S*)?\s*$""")
private val PACKAGE_FIELD = Regex("""packageName=([a-zA-Z][\w]*(?:\.[\w]+)+)""")

/**
 * Package names in shell output: `pm list packages` lines ("package:com.x"), brief
 * query-activities lines ("com.x/.Main") or full ones ("packageName=com.x"). Distinct, in order.
 */
fun parsePackages(output: String): List<String> {
    val found = LinkedHashSet<String>()
    for (line in output.lines()) {
        PACKAGE_LINE.find(line)?.let { found += it.groupValues[1] }
        PACKAGE_FIELD.findAll(line).forEach { found += it.groupValues[1] }
    }
    return found.toList()
}

/** Names for apps whose package does not say it plainly. */
private val KNOWN_APPS = mapOf(
    "com.netflix.ninja" to "Netflix",
    "com.google.android.youtube.tv" to "YouTube",
    "com.google.android.youtube.tvkids" to "YouTube Kids",
    "com.google.android.youtube.tvmusic" to "YouTube Music",
    "com.stremio.one" to "Stremio",
    "org.videolan.vlc" to "VLC",
    "com.amazon.amazonvideo.livingroom" to "Prime Video",
    "com.disney.disneyplus" to "Disney+",
    "com.plexapp.android" to "Plex",
    "org.xbmc.kodi" to "Kodi",
    "com.spotify.tv.android" to "Spotify",
    "com.android.vending" to "Play Store",
    "com.google.android.play.games" to "Play Games",
    "com.android.tv.settings" to "Settings",
    "com.google.android.tvlauncher" to "Home",
    "is.xyz.mpv" to "mpv",
    "com.brouken.player" to "Just Player",
    "com.mxtech.videoplayer.ad" to "MX Player",
)

/** Package parts that never name the app. */
private val GENERIC_PARTS = setOf(
    "com", "org", "net", "io", "tv", "app", "apps", "android", "google", "androidtv", "atv", "mobile", "client", "ui",
)

/**
 * A readable name for [packageName]: a known app's name, otherwise its first telling part,
 * capitalised ("com.stremio.one" -> "Stremio", "de.example.mytv.app" -> "Example").
 */
fun guessAppName(packageName: String): String {
    KNOWN_APPS[packageName]?.let { return it }
    val parts = packageName.split('.')
    val telling = parts.drop(1).firstOrNull { it.lowercase() !in GENERIC_PARTS && it.length > 1 } ?: parts.last()
    return telling.replaceFirstChar { it.uppercase() }
}
