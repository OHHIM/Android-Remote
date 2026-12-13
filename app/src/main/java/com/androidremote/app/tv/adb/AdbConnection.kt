package com.androidremote.app.tv.adb

import android.net.Network
import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.bindOrDefaultRoute
import com.androidremote.app.tv.cancellableIo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger

/** The TV did not answer its "Allow USB debugging?" prompt in time, or refused it. */
class AdbNotAllowedException(message: String) : IOException(message)

/**
 * A connection to a device's adbd over the classic, unencrypted ADB transport (network
 * debugging, usually port 5555). Streams to device services are opened with [open].
 *
 * One reader thread dispatches incoming messages to streams; every WRTE is acknowledged with
 * OKAY straight away, and each of our WRTEs waits for the device's OKAY before the next.
 */
class AdbConnection private constructor(
    private val socket: Socket,
    private val input: InputStream,
    private val output: OutputStream,
    /** Largest payload the device accepts, from its CNXN. */
    private val maxPayload: Int,
) : Closeable {

    private val streams = ConcurrentHashMap<Int, AdbStream>()
    private val nextId = AtomicInteger(1)
    @Volatile private var closed = false

    private val reader = Thread({ readLoop() }, "adb-reader").apply { isDaemon = true; start() }

    /** Opens a stream to [service], e.g. "exec:ls" or "localabstract:name". @throws IOException if refused. */
    suspend fun open(service: String, timeoutMs: Long = OPEN_TIMEOUT_MS): AdbStream {
        if (closed) throw IOException("ADB connection closed")
        val stream = AdbStream(nextId.getAndIncrement())
        streams[stream.localId] = stream
        sendInBackground(AdbMessage(AdbCommand.OPEN, stream.localId, 0, (service + "\u0000").toByteArray()))
        val opened = try {
            withTimeout(timeoutMs) { stream.opened.await() }
        } catch (e: TimeoutCancellationException) {
            streams.remove(stream.localId)
            throw IOException("No answer opening $service", e)
        }
        if (!opened) {
            streams.remove(stream.localId)
            throw IOException("Device refused $service")
        }
        return stream
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { socket.close() }
        streams.values.forEach { it.onClosed() }
        streams.clear()
    }

    /**
     * Sends from the IO dispatcher whatever thread the caller is on: Android forbids socket work
     * on the main thread (NetworkOnMainThreadException).
     */
    private suspend fun sendInBackground(message: AdbMessage) = withContext(Dispatchers.IO) { send(message) }

    /** Sends on the current thread: only for the reader thread and other background threads. */
    private fun send(message: AdbMessage) {
        val bytes = message.encode()
        synchronized(output) {
            output.write(bytes)
            output.flush()
        }
    }

    private fun readLoop() {
        try {
            while (!closed) {
                val message = AdbMessage.readFrom(input)
                val stream = streams[message.arg1]
                when (message.command) {
                    AdbCommand.OKAY -> stream?.onOkay(remoteId = message.arg0)
                    AdbCommand.WRTE -> {
                        if (stream != null) {
                            stream.onData(message.payload)
                            send(AdbMessage(AdbCommand.OKAY, stream.localId, message.arg0))
                        }
                    }
                    AdbCommand.CLSE -> {
                        stream?.onClosed()
                        streams.remove(message.arg1)
                    }
                    else -> Unit
                }
            }
        } catch (_: IOException) {
            // Socket closed or broken: every stream ends.
        } finally {
            close()
        }
    }

    /** One stream to a device service. Read with [input]; write with [write]; end with [close]. */
    inner class AdbStream internal constructor(val localId: Int) : Closeable {
        @Volatile private var remoteId = 0
        internal val opened = CompletableDeferred<Boolean>()
        private val acks = Channel<Unit>(Channel.UNLIMITED)
        private val queue = LinkedBlockingQueue<ByteArray>()
        @Volatile private var ended = false

        /** Bytes the service sends. Ends (-1) when the service or the connection closes. */
        val input: InputStream = object : InputStream() {
            private var current: ByteArray? = null
            private var position = 0

            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one, 0, 1) == -1) -1 else one[0].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                var chunk = current
                if (chunk == null || position >= chunk.size) {
                    chunk = queue.take()
                    if (chunk === END) {
                        queue.put(END) // stay at end for later reads
                        return -1
                    }
                    current = chunk
                    position = 0
                }
                val count = minOf(len, chunk.size - position)
                System.arraycopy(chunk, position, b, off, count)
                position += count
                return count
            }
        }

        /** Sends [data], split to the device's payload size; each piece waits for the device's OKAY. */
        suspend fun write(data: ByteArray) {
            var offset = 0
            while (offset < data.size) {
                if (ended || closed) throw IOException("Stream closed")
                val size = minOf(maxPayload, data.size - offset)
                sendInBackground(AdbMessage(AdbCommand.WRTE, localId, remoteId, data.copyOfRange(offset, offset + size)))
                acks.receive()
                offset += size
            }
        }

        /** Everything the service sends until it closes (for short commands). */
        fun readAll(): ByteArray = input.readBytes()

        override fun close() {
            if (ended) return
            if (!closed && remoteId != 0) {
                // Close may be called from any thread; the CLSE goes out on a background thread.
                val message = AdbMessage(AdbCommand.CLSE, localId, remoteId)
                Thread({ runCatching { send(message) } }, "adb-close").start()
            }
            streams.remove(localId)
            onClosed()
        }

        internal fun onOkay(remoteId: Int) {
            if (!opened.isCompleted) {
                this.remoteId = remoteId
                opened.complete(true)
            } else {
                acks.trySend(Unit)
            }
        }

        internal fun onData(data: ByteArray) {
            if (data.isNotEmpty()) queue.put(data)
        }

        internal fun onClosed() {
            if (ended) return
            ended = true
            opened.complete(false)
            acks.close(IOException("Stream closed"))
            queue.put(END)
        }
    }

    companion object {
        private val END = ByteArray(0)
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val HANDSHAKE_TIMEOUT_MS = 10_000
        private const val OPEN_TIMEOUT_MS = 10_000L
        private const val SYSTEM_IDENTITY = "host::android-remote\u0000"

        /**
         * Connects and authenticates. If the device does not know our key yet, it shows
         * "Allow USB debugging?"; [onApprovalNeeded] is called and we wait up to [approvalTimeoutMs].
         *
         * @throws java.net.ConnectException if nothing listens on [port] (network debugging off).
         * @throws AdbNotAllowedException if the prompt is not accepted in time.
         */
        suspend fun connect(
            host: String,
            port: Int,
            network: Network?,
            key: AdbKey,
            approvalTimeoutMs: Int,
            onApprovalNeeded: () -> Unit,
            trace: Trace = {},
        ): AdbConnection {
            val socket = Socket()
            return socket.cancellableIo {
                try {
                    val route = bindOrDefaultRoute(network, bind = { it.bindSocket(socket) }, trace = trace)
                    trace("ADB: connecting to $host:$port ($route)")
                    socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                    socket.tcpNoDelay = true
                    socket.soTimeout = HANDSHAKE_TIMEOUT_MS
                    val input = BufferedInputStream(socket.getInputStream())
                    val output = socket.getOutputStream()
                    output.write(AdbMessage(AdbCommand.CNXN, ADB_VERSION, ADB_MAX_PAYLOAD, SYSTEM_IDENTITY.toByteArray()).encode())
                    output.flush()

                    var signed = false
                    var sentKey = false
                    while (true) {
                        val message = try {
                            AdbMessage.readFrom(input)
                        } catch (e: SocketTimeoutException) {
                            if (sentKey) throw AdbNotAllowedException("The TV did not allow debugging in time")
                            throw e
                        }
                        when (message.command) {
                            AdbCommand.AUTH -> if (message.arg0 == AdbAuth.TOKEN) {
                                if (!signed) {
                                    signed = true
                                    output.write(AdbMessage(AdbCommand.AUTH, AdbAuth.SIGNATURE, 0, key.sign(message.payload)).encode())
                                } else if (!sentKey) {
                                    sentKey = true
                                    trace("ADB: key not known yet, waiting for the TV's approval")
                                    socket.soTimeout = approvalTimeoutMs
                                    output.write(AdbMessage(AdbCommand.AUTH, AdbAuth.RSA_PUBLIC_KEY, 0, key.publicKeyPayload()).encode())
                                    onApprovalNeeded()
                                } else {
                                    throw AdbNotAllowedException("The TV refused debugging")
                                }
                                output.flush()
                            }
                            AdbCommand.CNXN -> {
                                trace("ADB: connected (${String(message.payload).trimEnd('\u0000').take(80)})")
                                socket.soTimeout = 0
                                val maxPayload = message.arg1.coerceIn(4096, ADB_MAX_PAYLOAD)
                                return@cancellableIo AdbConnection(socket, input, output, maxPayload)
                            }
                            else -> Unit // anything before CNXN is ignored
                        }
                    }
                    @Suppress("UNREACHABLE_CODE", "KotlinUnreachableCode")
                    throw IOException("ADB handshake ended")
                } catch (e: Throwable) {
                    runCatching { socket.close() }
                    throw e
                }
            }
        }
    }
}

/** An open ADB stream. */
typealias AdbStream = AdbConnection.AdbStream
