package com.androidremote.app.live

import com.androidremote.app.tv.KeyCodes
import kotlin.math.abs
import kotlin.math.pow

/**
 * Turns a drag on the live picture into arrow presses, like a trackpad: every [stepPx] moved
 * along the dominant axis is one press in that direction.
 */
class DragStepper(private val stepPx: Float) {
    private var x = 0f
    private var y = 0f

    /** Adds a movement; returns the arrow key codes it completed, in order. */
    fun drag(dx: Float, dy: Float): List<Int> {
        x += dx
        y += dy
        val keys = mutableListOf<Int>()
        while (true) {
            if (abs(x) >= abs(y) && abs(x) >= stepPx) {
                keys += if (x > 0) KeyCodes.DPAD_RIGHT else KeyCodes.DPAD_LEFT
                x -= if (x > 0) stepPx else -stepPx
                y = 0f
            } else if (abs(y) > abs(x) && abs(y) >= stepPx) {
                keys += if (y > 0) KeyCodes.DPAD_DOWN else KeyCodes.DPAD_UP
                y -= if (y > 0) stepPx else -stepPx
                x = 0f
            } else {
                return keys
            }
        }
    }
}

/** Fastest release speed (dp/s) that is still a plain drag, not a flick. */
const val FLICK_MIN_SPEED = 1000f

/** Each this many dp/s of flick speed adds one press. */
const val FLICK_SPEED_PER_PRESS = 800f

/** Most presses a flick sends. */
const val FLICK_MAX_PRESSES = 8

/** Extra arrow presses for a flick released at [speedDpPerS]. */
fun flickPresses(speedDpPerS: Float): Int =
    if (speedDpPerS <= FLICK_MIN_SPEED) 0 else (speedDpPerS / FLICK_SPEED_PER_PRESS).toInt().coerceIn(1, FLICK_MAX_PRESSES)

/** The arrow key for a flick with velocity ([vx], [vy]): the dominant axis wins. */
fun flickKey(vx: Float, vy: Float): Int = if (abs(vx) >= abs(vy)) {
    if (vx > 0) KeyCodes.DPAD_RIGHT else KeyCodes.DPAD_LEFT
} else {
    if (vy > 0) KeyCodes.DPAD_DOWN else KeyCodes.DPAD_UP
}

/** Wait before flick press [index] (0-based): starts at [firstMs] and slows by [slowdown] each time. */
fun flickDelayMs(index: Int, firstMs: Long = 70, slowdown: Double = 1.3): Long = (firstMs * slowdown.pow(index)).toLong()
