package com.androidremote.app.live

import java.nio.ByteBuffer

/** scrcpy's codec id for H.264: the ASCII bytes "h264", big-endian. */
const val SCRCPY_CODEC_H264 = 0x68323634

/** Size of a session or packet header in scrcpy's video stream. */
const val SCRCPY_HEADER_SIZE = 12

private const val FLAG_CONFIG = 1L shl 62
private const val FLAG_KEY_FRAME = 1L shl 61
private const val PTS_MASK = FLAG_KEY_FRAME - 1

/**
 * A 12-byte header of scrcpy's video stream (protocol of scrcpy 5.1, app/src/demuxer.c).
 * If the top bit of the first byte is set it starts a new session (the picture size);
 * otherwise it announces a packet of [Packet.size] bytes.
 */
sealed interface ScrcpyHeader {
    data class Session(val width: Int, val height: Int) : ScrcpyHeader
    data class Packet(val size: Int, val config: Boolean, val keyFrame: Boolean, val ptsUs: Long) : ScrcpyHeader
}

fun parseScrcpyHeader(header: ByteArray): ScrcpyHeader {
    require(header.size == SCRCPY_HEADER_SIZE) { "scrcpy headers are 12 bytes" }
    val buffer = ByteBuffer.wrap(header) // big-endian
    if (header[0].toInt() and 0x80 != 0) {
        return ScrcpyHeader.Session(width = buffer.getInt(4), height = buffer.getInt(8))
    }
    val ptsAndFlags = buffer.getLong(0)
    val config = ptsAndFlags and FLAG_CONFIG != 0L
    return ScrcpyHeader.Packet(
        size = buffer.getInt(8),
        config = config,
        keyFrame = ptsAndFlags and FLAG_KEY_FRAME != 0L,
        ptsUs = if (config) 0 else ptsAndFlags and PTS_MASK,
    )
}

/** scrcpy control message type for a touch (ControlMessage.TYPE_INJECT_TOUCH_EVENT). */
private const val CONTROL_INJECT_TOUCH = 2

/** Pointer id scrcpy uses for a finger that is not a mouse (SC_POINTER_ID_GENERIC_FINGER). */
private const val POINTER_GENERIC_FINGER = -2L

/** MotionEvent actions sent in touch messages. */
const val TOUCH_DOWN = 0
const val TOUCH_UP = 1

/**
 * A 32-byte scrcpy touch message (big-endian, scrcpy 5.1 control_msg.c): type, action,
 * pointer id, x, y, the video width and height the position refers to (the server ignores a
 * touch whose size is not the current video size), pressure (u16 fixed point), action button
 * and buttons (both 0 for a finger).
 */
fun scrcpyTouchMessage(action: Int, x: Int, y: Int, videoWidth: Int, videoHeight: Int): ByteArray =
    ByteBuffer.allocate(32).apply {
        put(CONTROL_INJECT_TOUCH.toByte())
        put(action.toByte())
        putLong(POINTER_GENERIC_FINGER)
        putInt(x)
        putInt(y)
        putShort(videoWidth.toShort())
        putShort(videoHeight.toShort())
        putShort(if (action == TOUCH_UP) 0.toShort() else 0xFFFF.toShort())
        putInt(0)
        putInt(0)
    }.array()

/** The video pixel for a touch at ([xFraction], [yFraction]) of the picture (0–1), kept inside it. */
fun touchPoint(xFraction: Float, yFraction: Float, videoWidth: Int, videoHeight: Int): Pair<Int, Int> =
    (xFraction.coerceIn(0f, 1f) * (videoWidth - 1)).toInt() to (yFraction.coerceIn(0f, 1f) * (videoHeight - 1)).toInt()
