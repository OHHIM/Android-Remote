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
