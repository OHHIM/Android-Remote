package com.androidremote.app.tv.adb

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AdbMessageTest {

    @Test
    fun `header is six little-endian words followed by the payload`() {
        val payload = "host::\u0000".toByteArray()
        val bytes = AdbMessage(AdbCommand.CNXN, ADB_VERSION, ADB_MAX_PAYLOAD, payload).encode()
        assertEquals(24 + payload.size, bytes.size)
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x4e584e43, header.int)
        assertEquals(0x01000001, header.int)
        assertEquals(256 * 1024, header.int)
        assertEquals(payload.size, header.int)
        assertEquals(payload.sumOf { it.toInt() and 0xFF }, header.int)
        assertEquals(0x4e584e43.inv(), header.int)
        assertArrayEquals(payload, bytes.copyOfRange(24, bytes.size))
    }

    @Test
    fun `the command bytes spell the command name on the wire`() {
        val bytes = AdbMessage(AdbCommand.OPEN, 1, 0).encode()
        assertEquals("OPEN", String(bytes, 0, 4, Charsets.US_ASCII))
    }

    @Test
    fun `checksum is the unsigned byte sum`() {
        assertEquals(0, AdbMessage.checksum(ByteArray(0)))
        assertEquals(255 + 1 + 128, AdbMessage.checksum(byteArrayOf(-1, 1, -128)))
    }

    @Test
    fun `a message reads back as written`() {
        val written = AdbMessage(AdbCommand.WRTE, 7, 42, byteArrayOf(1, 2, 3))
        val read = AdbMessage.readFrom(ByteArrayInputStream(written.encode()))
        assertEquals(AdbCommand.WRTE, read.command)
        assertEquals(7, read.arg0)
        assertEquals(42, read.arg1)
        assertArrayEquals(byteArrayOf(1, 2, 3), read.payload)
    }

    @Test(expected = IOException::class)
    fun `a header with a wrong magic is rejected`() {
        val bytes = AdbMessage(AdbCommand.OKAY, 1, 2).encode()
        bytes[20] = 0
        AdbMessage.readFrom(ByteArrayInputStream(bytes))
    }

    @Test(expected = IOException::class)
    fun `a truncated message is rejected`() {
        val bytes = AdbMessage(AdbCommand.WRTE, 1, 2, ByteArray(10)).encode()
        AdbMessage.readFrom(ByteArrayInputStream(bytes.copyOf(30)))
    }
}
