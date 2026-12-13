package com.androidremote.app.tv.adb

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AdbSyncTest {

    @Test
    fun `SEND header carries the path and mode with a little-endian length`() {
        val header = syncSendHeader("/data/local/tmp/x.jar", SYNC_REGULAR_FILE_0644)
        assertEquals("SEND", String(header, 0, 4, Charsets.US_ASCII))
        val spec = "/data/local/tmp/x.jar,33188"
        assertEquals(spec.length, ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int)
        assertEquals(spec, String(header, 8, header.size - 8, Charsets.UTF_8))
    }

    @Test
    fun `a request without data is eight bytes`() {
        val done = syncRequest("DONE", 1234)
        assertEquals(8, done.size)
        assertEquals("DONE", String(done, 0, 4, Charsets.US_ASCII))
        assertEquals(1234, ByteBuffer.wrap(done, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int)
    }

    @Test
    fun `mode 33188 is a regular file with rw-r--r--`() {
        assertEquals(0x8000 or 0x1A4, SYNC_REGULAR_FILE_0644)
    }
}
