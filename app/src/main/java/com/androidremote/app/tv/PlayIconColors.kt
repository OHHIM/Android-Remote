package com.androidremote.app.tv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/**
 * Colours for an app button from the app's icon on its Play Store page. The TV's shell can list
 * apps but not show their icons, so the phone fetches the public store page instead. Apps that are
 * not on the Play Store (sideloaded) have no page and get null.
 */
class PlayIconColors(private val trace: Trace) {

    suspend fun fetch(packageName: String): AppColors? = withContext(Dispatchers.IO) {
        runCatching {
            val page = String(get("https://play.google.com/store/apps/details?id=$packageName&hl=en"))
            val iconUrl = playIconUrl(page) ?: return@runCatching null
            val bytes = get(iconUrl)
            val icon = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            val small = Bitmap.createScaledBitmap(icon, SAMPLE, SAMPLE, true)
            val pixels = IntArray(SAMPLE * SAMPLE).also { small.getPixels(it, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE) }
            iconColors(pixels)
        }.onFailure { trace("App colours for $packageName: ${it.describe()}") }.getOrNull()
    }

    private fun get(url: String): ByteArray {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AndroidRemote")
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode} for $url")
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val SAMPLE = 48
        const val TIMEOUT_MS = 15_000
    }
}
