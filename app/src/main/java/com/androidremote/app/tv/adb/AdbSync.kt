package com.androidremote.app.tv.adb

import java.io.DataInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** File mode sent with SEND: a regular file, rw-r--r-- (what `adb push` sends as st_mode). */
const val SYNC_REGULAR_FILE_0644 = 33188

/** Largest DATA chunk the sync service accepts. */
private const val SYNC_MAX_CHUNK = 64 * 1024

/** An 8-byte sync request: a four-letter id and a little-endian length. */
internal fun syncRequest(id: String, length: Int, data: ByteArray = ByteArray(0)): ByteArray =
    ByteBuffer.allocate(8 + data.size).order(ByteOrder.LITTLE_ENDIAN).apply {
        put(id.toByteArray(Charsets.US_ASCII))
        putInt(length)
        put(data)
    }.array()

/** The SEND request for [path]: "SEND", the length of "path,mode", then "path,mode". */
fun syncSendHeader(path: String, mode: Int): ByteArray {
    val spec = "$path,$mode".toByteArray(Charsets.UTF_8)
    return syncRequest("SEND", spec.size, spec)
}

/** Pushes [data] to [path] on the device with the sync service (AOSP adb docs/dev/sync.md). */
suspend fun AdbConnection.push(data: ByteArray, path: String, mode: Int = SYNC_REGULAR_FILE_0644) {
    val stream = open("sync:")
    try {
        stream.write(syncSendHeader(path, mode))
        var offset = 0
        while (offset < data.size) {
            val size = minOf(SYNC_MAX_CHUNK, data.size - offset)
            stream.write(syncRequest("DATA", size, data.copyOfRange(offset, offset + size)))
            offset += size
        }
        stream.write(syncRequest("DONE", (System.currentTimeMillis() / 1000).toInt()))
        val reply = ByteArray(8)
        DataInputStream(stream.input).readFully(reply)
        val id = String(reply, 0, 4, Charsets.US_ASCII)
        if (id != "OKAY") {
            val length = ByteBuffer.wrap(reply, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val message = ByteArray(length.coerceIn(0, 4096)).also { DataInputStream(stream.input).readFully(it) }
            throw IOException("Push of $path failed: $id ${String(message)}")
        }
        stream.write(syncRequest("QUIT", 0))
    } finally {
        stream.close()
    }
}
