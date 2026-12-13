package com.androidremote.app.tv.adb

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread

/**
 * Runs the client against a fake adbd on localhost that skips authentication (like a device
 * with ro.adb.secure=0), so the transport, streams and sync push are checked end to end.
 */
class AdbConnectionTest {

    private val server = ServerSocket(0)
    private var connection: AdbConnection? = null

    @After
    fun tearDown() {
        connection?.close()
        server.close()
    }

    /** A fake device: answers CNXN, then lets [handle] serve the OPENed streams. */
    private fun fakeDevice(handle: (open: AdbMessage, input: InputStream, output: OutputStream) -> Unit) = thread(isDaemon = true) {
        server.accept().use { socket ->
            val input = socket.getInputStream()
            val output = socket.getOutputStream()
            val hello = AdbMessage.readFrom(input)
            check(hello.command == AdbCommand.CNXN)
            output.write(AdbMessage(AdbCommand.CNXN, ADB_VERSION, 256 * 1024, "device::fake\u0000".toByteArray()).encode())
            while (true) {
                val message = runCatching { AdbMessage.readFrom(input) }.getOrNull() ?: return@use
                if (message.command == AdbCommand.OPEN) handle(message, input, output)
            }
        }
    }

    /** Fails the test instead of hanging CI if the fake device and the client disagree. */
    private fun <T> run(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    private fun connect(): AdbConnection = run {
        AdbConnection.connect("127.0.0.1", server.localPort, network = null, key = AdbKey(), approvalTimeoutMs = 1000, onApprovalNeeded = {})
    }.also { connection = it }

    private fun OutputStream.send(message: AdbMessage) = write(message.encode())

    @Test
    fun `a command's output is read until the device closes the stream`() {
        fakeDevice { open, input, output ->
            assertEquals("exec:echo hi\u0000", String(open.payload))
            val local = open.arg0
            output.send(AdbMessage(AdbCommand.OKAY, 100, local))
            output.send(AdbMessage(AdbCommand.WRTE, 100, local, "hi\n".toByteArray()))
            val ack = AdbMessage.readFrom(input)
            assertEquals(AdbCommand.OKAY, ack.command)
            assertEquals(local, ack.arg0)
            assertEquals(100, ack.arg1)
            output.send(AdbMessage(AdbCommand.CLSE, 100, local))
        }
        val adb = connect()
        val text = run { adb.open("exec:echo hi").use { String(it.readAll()) } }
        assertEquals("hi\n", text)
    }

    @Test(expected = java.io.IOException::class)
    fun `a refused service is an IOException`() {
        fakeDevice { open, _, output -> output.send(AdbMessage(AdbCommand.CLSE, 0, open.arg0)) }
        val adb = connect()
        run { adb.open("localabstract:nothing", timeoutMs = 2000) }
    }

    @Test
    fun `push sends SEND, DATA chunks, DONE and QUIT and waits for OKAY`() {
        val file = ByteArray(150_000) { (it * 7).toByte() }
        val received = ByteArrayOutputStream()
        val requests = mutableListOf<String>()
        fakeDevice { open, input, output ->
            assertEquals("sync:\u0000", String(open.payload))
            val local = open.arg0
            output.send(AdbMessage(AdbCommand.OKAY, 200, local))
            val stream = ByteArrayOutputStream()
            fun pending() = ByteBuffer.wrap(stream.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
            var done = false
            while (!done) {
                val write = AdbMessage.readFrom(input)
                if (write.command != AdbCommand.WRTE) continue
                stream.write(write.payload)
                output.send(AdbMessage(AdbCommand.OKAY, 200, local))
                // Parse whole sync requests out of what has arrived so far.
                while (true) {
                    val buffer = pending()
                    if (buffer.remaining() < 8) break
                    val id = String(stream.toByteArray(), 0, 4, Charsets.US_ASCII)
                    buffer.position(4)
                    val length = buffer.int
                    val bodySize = if (id == "DONE" || id == "QUIT") 0 else length
                    if (buffer.remaining() < bodySize) break
                    val body = ByteArray(bodySize).also { buffer.get(it) }
                    requests += id
                    when (id) {
                        "SEND" -> assertEquals("/data/local/tmp/x.jar,33188", String(body))
                        "DATA" -> received.write(body)
                        "DONE" -> output.send(AdbMessage(AdbCommand.WRTE, 200, local, syncRequest("OKAY", 0)))
                        "QUIT" -> done = true
                    }
                    val rest = ByteArray(buffer.remaining()).also { buffer.get(it) }
                    stream.reset()
                    stream.write(rest)
                }
            }
            output.send(AdbMessage(AdbCommand.CLSE, 200, local))
        }
        val adb = connect()
        run { adb.push(file, "/data/local/tmp/x.jar") }
        assertArrayEquals(file, received.toByteArray())
        assertEquals("SEND", requests.first())
        assertEquals(listOf("DONE", "QUIT"), requests.takeLast(2))
        assertEquals(3, requests.count { it == "DATA" }) // 150 000 bytes in 64 KiB chunks
    }
}
