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
    fun `server command never wakes the TV and sends video only`() {
        val command = scrcpyServerCommand(scid = 0x1234, maxSize = 1280, maxFps = 30, bitRate = 2_000_000)
        assertTrue(command.startsWith("CLASSPATH=/data/local/tmp/scrcpy-server.jar app_process / com.genymobile.scrcpy.Server 5.1 "))
        for (option in listOf("scid=00001234", "power_on=false", "audio=false", "control=false", "tunnel_forward=true",
            "send_device_meta=false", "send_dummy_byte=false", "video_codec=h264", "max_size=1280", "max_fps=30",
            "video_bit_rate=2000000", "stay_awake=false")) {
            assertTrue(option, command.split(' ').contains(option))
        }
    }
}
