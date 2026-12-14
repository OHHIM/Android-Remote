package com.androidremote.app.tv

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Colours for an app button: [background] and [text], as ARGB ints. */
data class AppColors(val background: Int, val text: Int)

private const val OPAQUE = 0xFF000000.toInt()

/**
 * The colour scheme of an app icon from its pixels (ARGB): the most common colour becomes the
 * button background, and the most common clearly different colour the text, if it is readable on
 * that background; otherwise black or white, whichever reads better. Transparent pixels are
 * ignored. Null if the icon has no visible pixels.
 */
fun iconColors(pixels: IntArray): AppColors? {
    // Count colours in coarse buckets (4 bits per channel), keeping each bucket's average.
    val counts = HashMap<Int, IntArray>() // bucket -> [count, rSum, gSum, bSum]
    for (p in pixels) {
        if ((p ushr 24) < 128) continue
        val r = p shr 16 and 0xFF
        val g = p shr 8 and 0xFF
        val b = p and 0xFF
        val bucket = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
        val entry = counts.getOrPut(bucket) { IntArray(4) }
        entry[0]++; entry[1] += r; entry[2] += g; entry[3] += b
    }
    if (counts.isEmpty()) return null
    val ranked = counts.values.sortedByDescending { it[0] }.map { e ->
        OPAQUE or ((e[1] / e[0]) shl 16) or ((e[2] / e[0]) shl 8) or (e[3] / e[0])
    }
    val background = ranked.first()
    val accent = ranked.drop(1).firstOrNull { colorDistance(it, background) > 120 }
    val text = accent?.takeIf { contrastRatio(it, background) >= 3.0 } ?: readableTextColor(background)
    return AppColors(background, text)
}

/** Black or white, whichever is easier to read on [background]. */
fun readableTextColor(background: Int): Int {
    val white = 0xFFFFFFFF.toInt()
    val black = OPAQUE
    return if (contrastRatio(white, background) >= contrastRatio(black, background)) white else black
}

/** WCAG contrast ratio between two colours (1 to 21). */
fun contrastRatio(a: Int, b: Int): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private fun luminance(color: Int): Double {
    fun channel(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color shr 16 and 0xFF) + 0.7152 * channel(color shr 8 and 0xFF) + 0.0722 * channel(color and 0xFF)
}

private fun colorDistance(a: Int, b: Int): Int {
    val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
    val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
    val db = (a and 0xFF) - (b and 0xFF)
    return kotlin.math.abs(dr) + kotlin.math.abs(dg) + kotlin.math.abs(db)
}

/** The icon URL in a Play Store app page (its og:image), or null. */
fun playIconUrl(html: String): String? =
    Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
        ?.replace("&amp;", "&")
