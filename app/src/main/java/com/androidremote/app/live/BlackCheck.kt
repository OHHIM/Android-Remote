package com.androidremote.app.live

/** A pixel counts as dark when none of its colour channels reaches this (0–255). */
const val DARK_PIXEL_MAX = 24

/** A frame counts as black when at least this share of its pixels is dark. */
const val BLACK_FRAME_SHARE = 0.92f

/**
 * Whether a small sample of the picture (ARGB pixels) is black: video on the TV's hardware
 * layer, standby or no signal. Player controls drawn over black video still leave it black.
 */
fun isBlackFrame(pixels: IntArray, darkMax: Int = DARK_PIXEL_MAX, share: Float = BLACK_FRAME_SHARE): Boolean {
    if (pixels.isEmpty()) return true
    val dark = pixels.count { pixel ->
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        maxOf(r, maxOf(g, b)) < darkMax
    }
    return dark >= share * pixels.size
}

/**
 * Decides between the picture and the D-pad with some patience, so a dark scene or a quick
 * fade does not flip the screen back and forth: the D-pad comes back after the picture has
 * been black for [toDpadMs], and the picture returns after it has shown something for [toPictureMs].
 */
class BlackSwitch(private val toDpadMs: Long = 1500, private val toPictureMs: Long = 1000) {

    /** True while the picture is shown. Starts with the D-pad until there is something to see. */
    var showPicture = false
        private set

    private var changeSince: Long? = null

    /** Feeds one check; returns whether the picture should show. */
    fun update(black: Boolean, nowMs: Long): Boolean {
        val wantsPicture = !black
        if (wantsPicture == showPicture) {
            changeSince = null
            return showPicture
        }
        val since = changeSince ?: nowMs.also { changeSince = it }
        if (nowMs - since >= if (wantsPicture) toPictureMs else toDpadMs) {
            showPicture = wantsPicture
            changeSince = null
        }
        return showPicture
    }

    /** Back to the D-pad, e.g. when the stream stops. */
    fun reset() {
        showPicture = false
        changeSince = null
    }
}
