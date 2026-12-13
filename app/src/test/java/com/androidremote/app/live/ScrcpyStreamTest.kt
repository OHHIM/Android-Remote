package com.androidremote.app.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class ScrcpyStreamTest {

    private fun header(first: Long, last: Int): ByteArray =
        ByteBuffer.allocate(12).putLong(first).putInt(last).array()

    @Test
    fun `a header with the top bit set is a session with the picture size`() {
        val bytes = ByteBuffer.allocate(12).putInt(0x80000000.toInt()).putInt(1280).putInt(720).array()
        assertEquals(ScrcpyHeader.Session(1280, 720), parseScrcpyHeader(bytes))
    }

    @Test
    fun `a config packet has no timestamp`() {
        val parsed = parseScrcpyHeader(header(1L shl 62, 31)) as ScrcpyHeader.Packet
        assertTrue(parsed.config)
        assertEquals(31, parsed.size)
        assertEquals(0L, parsed.ptsUs)
    }

    @Test
    fun `a key frame keeps its timestamp without the flag`() {
        val parsed = parseScrcpyHeader(header((1L shl 61) or 123_456L, 5000)) as ScrcpyHeader.Packet
        assertTrue(parsed.keyFrame)
        assertEquals(false, parsed.config)
        assertEquals(123_456L, parsed.ptsUs)
        assertEquals(5000, parsed.size)
    }

    @Test
    fun `codec id h264 is the ascii bytes`() {
        assertEquals(SCRCPY_CODEC_H264, ByteBuffer.wrap("h264".toByteArray()).int)
    }

    @Test
    fun `socket name is scrcpy and the scid as eight hex digits`() {
        assertEquals("scrcpy_0000abcd", scrcpySocketName(0xabcd))
    }

    @Test
    fun `server command never wakes the TV and sends no audio`() {
        val command = scrcpyServerCommand(scid = 0x1234, maxSize = 1280, maxFps = 30, bitRate = 2_000_000)
        assertTrue(command.startsWith("CLASSPATH=/data/local/tmp/scrcpy-server.jar app_process / com.genymobile.scrcpy.Server 5.1 "))
        for (option in listOf("scid=00001234", "power_on=false", "audio=false", "tunnel_forward=true",
            "send_device_meta=false", "send_dummy_byte=false", "video_codec=h264", "max_size=1280", "max_fps=30",
            "video_bit_rate=2000000", "stay_awake=false")) {
            assertTrue(option, command.split(' ').contains(option))
        }
    }

    @Test
    fun `touch message matches scrcpy's serialization`() {
        // Layout from scrcpy's app/tests/test_control_msg_serialize.c, with a generic finger
        // (pointer id -2), no buttons and full pressure.
        val bytes = scrcpyTouchMessage(TOUCH_DOWN, 100, 200, 1080, 1920)
        val expected = byteArrayOf(
            2, 0,
            -1, -1, -1, -1, -1, -1, -1, -2,
            0, 0, 0, 0x64, 0, 0, 0, 0xc8.toByte(),
            0x04, 0x38, 0x07, 0x80.toByte(),
            -1, -1,
            0, 0, 0, 0,
            0, 0, 0, 0,
        )
        assertTrue(expected.contentEquals(bytes))
    }

    @Test
    fun `a lifted finger has no pressure`() {
        val bytes = scrcpyTouchMessage(TOUCH_UP, 1, 2, 1280, 720)
        assertEquals(1, bytes[1].toInt())
        assertEquals(0, bytes[22].toInt())
        assertEquals(0, bytes[23].toInt())
    }

    @Test
    fun `touch points scale to the video and stay inside it`() {
        assertEquals(0 to 0, touchPoint(0f, 0f, 1280, 720))
        assertEquals(639 to 359, touchPoint(0.5f, 0.5f, 1280, 720))
        assertEquals(1279 to 719, touchPoint(1.2f, 1f, 1280, 720))
    }

    @Test
    fun `server command turns on control without clipboard sync`() {
        val parts = scrcpyServerCommand(scid = 1, maxSize = 1280, maxFps = 30, bitRate = 2_000_000).split(' ')
        assertTrue(parts.contains("control=true"))
        assertTrue(parts.contains("clipboard_autosync=false"))
    }
}
