package com.androidremote.app.tv.adb

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Command words of the ADB transport (AOSP packages/modules/adb, adb.h). */
object AdbCommand {
    const val CNXN = 0x4e584e43
    const val AUTH = 0x48545541
    const val OPEN = 0x4e45504f
    const val OKAY = 0x59414b4f
    const val CLSE = 0x45534c43
    const val WRTE = 0x45545257
}

/** Protocol version sent in CNXN (A_VERSION_SKIP_CHECKSUM: the receiver may skip checksums). */
const val ADB_VERSION = 0x01000001

/** Largest payload this client accepts, announced in CNXN. */
const val ADB_MAX_PAYLOAD = 256 * 1024

/** AUTH packet types. */
object AdbAuth {
    const val TOKEN = 1
    const val SIGNATURE = 2
    const val RSA_PUBLIC_KEY = 3
}

/**
 * One ADB transport message: a 24-byte header of six little-endian 32-bit words
 * (command, arg0, arg1, payload length, payload checksum, command xor 0xFFFFFFFF), then the payload.
 */
class AdbMessage(val command: Int, val arg0: Int, val arg1: Int, val payload: ByteArray = EMPTY) {

    fun encode(): ByteArray = ByteBuffer.allocate(HEADER_SIZE + payload.size).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(command)
        putInt(arg0)
        putInt(arg1)
        putInt(payload.size)
        // Devices before protocol 0x01000001 check the byte sum; newer ones ignore it.
        putInt(checksum(payload))
        putInt(command.inv())
        put(payload)
    }.array()

    override fun toString(): String = "${commandName(command)}($arg0, $arg1, ${payload.size} bytes)"

    companion object {
        const val HEADER_SIZE = 24
        private val EMPTY = ByteArray(0)

        /** Hard limit on a received payload, so a corrupt length cannot exhaust memory. */
        private const val MAX_RECEIVED_PAYLOAD = 1024 * 1024

        fun checksum(payload: ByteArray): Int = payload.sumOf { it.toInt() and 0xFF }

        /** Reads one message. @throws IOException on a closed stream or a corrupt header. */
        fun readFrom(input: InputStream): AdbMessage {
            val data = DataInputStream(input)
            val header = ByteArray(HEADER_SIZE)
            data.readFully(header)
            val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val command = buffer.int
            val arg0 = buffer.int
            val arg1 = buffer.int
            val length = buffer.int
            buffer.int // checksum: not verified, TCP already does
            val magic = buffer.int
            if (magic != command.inv()) throw IOException("Corrupt ADB header (magic)")
            if (length < 0 || length > MAX_RECEIVED_PAYLOAD) throw IOException("Corrupt ADB header (length $length)")
            val payload = if (length == 0) EMPTY else ByteArray(length).also { data.readFully(it) }
            return AdbMessage(command, arg0, arg1, payload)
        }

        fun commandName(command: Int): String = when (command) {
            AdbCommand.CNXN -> "CNXN"
            AdbCommand.AUTH -> "AUTH"
            AdbCommand.OPEN -> "OPEN"
            AdbCommand.OKAY -> "OKAY"
            AdbCommand.CLSE -> "CLSE"
            AdbCommand.WRTE -> "WRTE"
            else -> "0x" + Integer.toHexString(command)
        }
    }
}
