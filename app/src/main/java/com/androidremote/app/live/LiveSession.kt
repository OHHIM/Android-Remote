package com.androidremote.app.live

import android.content.Context
import android.net.Network
import android.view.Surface
import androidx.annotation.StringRes
import com.androidremote.app.R
import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.adb.AdbConnection
import com.androidremote.app.tv.adb.AdbKey
import com.androidremote.app.tv.adb.AdbNotAllowedException
import com.androidremote.app.tv.cancellableIo
import com.androidremote.app.tv.describe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import kotlin.coroutines.coroutineContext

/** Where live view is. The D-pad shows in every state except [Streaming] with a non-black picture. */
sealed interface LiveState {
    data object Off : LiveState
    data object Connecting : LiveState
    data object WaitingForApproval : LiveState
    data object Starting : LiveState
    data object Streaming : LiveState
    /** [detail] is the technical cause, shown in Settings so a failure can be reported. */
    data class Failed(@StringRes val reason: Int, val detail: String) : LiveState
}

/**
 * Live view: the TV's screen streamed by scrcpy over ADB and decoded onto the picture's surface.
 *
 * It runs while it is [setActive] (the app is on screen), has a [setTarget] (live view on and a TV
 * selected) and a [setSurface] (the picture is on screen); a change to any of them restarts it.
 * Failures before the first picture stop it with a message until one of them changes; a stream
 * that ends later (the TV went to standby) is retried quietly.
 */
class LiveSession(
    context: Context,
    scope: CoroutineScope,
    private val trace: Trace,
    private val onMessage: (Int) -> Unit,
) {
    data class Target(val host: String, val network: Network?)

    private val _state = MutableStateFlow<LiveState>(LiveState.Off)
    val state: StateFlow<LiveState> = _state.asStateFlow()

    private val key = AdbKey()
    /** Touches waiting to go to the TV, in order. Dropped when no picture is streaming. */
    private val touches = Channel<ByteArray>(capacity = 64)
    /** Size of the streamed picture, which touch positions refer to; null before the first picture. */
    @Volatile private var videoSize: Pair<Int, Int>? = null
    private val server = ScrcpyServer { context.assets.open(SCRCPY_ASSET).use { it.readBytes() } }
    private val target = MutableStateFlow<Target?>(null)
    private val surface = MutableStateFlow<Surface?>(null)
    private val active = MutableStateFlow(false)

    init {
        // All of it on the IO dispatcher: it reads and writes sockets and blocks on the stream.
        scope.launch(Dispatchers.IO) {
            combine(target, surface, active) { target, surface, active ->
                if (active && target != null && surface != null) target to surface else null
            }.distinctUntilChanged().collectLatest { inputs ->
                if (inputs == null) {
                    _state.value = LiveState.Off
                } else {
                    runWithRetries(inputs.first, inputs.second)
                }
            }
        }
    }

    fun setTarget(target: Target?) { this.target.value = target }

    fun setSurface(surface: Surface?) { this.surface.value = surface }

    fun setActive(active: Boolean) { this.active.value = active }

    /**
     * Touches the TV's screen at ([xFraction], [yFraction]) of the picture (0–1): [down] puts the
     * finger down, otherwise lifts it. Ignored while no picture is streaming.
     */
    fun touch(xFraction: Float, yFraction: Float, down: Boolean) {
        val (width, height) = videoSize ?: return
        if (_state.value != LiveState.Streaming) return
        val (x, y) = touchPoint(xFraction, yFraction, width, height)
        touches.trySend(scrcpyTouchMessage(if (down) TOUCH_DOWN else TOUCH_UP, x, y, width, height))
    }

    private suspend fun runWithRetries(target: Target, surface: Surface) {
        var streamed = false
        while (coroutineContext.isActive) {
            try {
                streamed = run(target, surface) || streamed
                throw IOException("The TV stopped sending its screen")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                trace("Live view stopped: ${e.javaClass.simpleName}: ${e.message}")
                if (!streamed) {
                    val reason = when (e) {
                        is ConnectException -> R.string.live_turn_on_debugging
                        is AdbNotAllowedException -> R.string.live_not_allowed
                        else -> R.string.live_failed
                    }
                    _state.value = LiveState.Failed(reason, e.describe())
                    onMessage(reason)
                    return
                }
                // It worked before: the TV probably went to standby. Try again quietly.
                _state.value = LiveState.Connecting
                delay(RETRY_MS)
            }
        }
    }

    /** One connection; returns when the stream ends, true if any picture arrived. */
    private suspend fun run(target: Target, surface: Surface): Boolean {
        var adb: AdbConnection? = null
        var streams: ScrcpyStreams? = null
        try {
            _state.value = LiveState.Connecting
            val connection = AdbConnection.connect(
                host = target.host,
                port = ADB_PORT,
                network = target.network,
                key = key,
                approvalTimeoutMs = APPROVAL_TIMEOUT_MS,
                onApprovalNeeded = {
                    _state.value = LiveState.WaitingForApproval
                    onMessage(R.string.live_allow_debugging)
                },
                trace = trace,
            )
            adb = connection
            _state.value = LiveState.Starting
            val started = server.start(connection, MAX_SIZE, MAX_FPS, BIT_RATE, trace)
            streams = started
            while (touches.tryReceive().isSuccess) Unit // old touches from an earlier stream
            return coroutineScope {
                val sender = launch {
                    for (message in touches) runCatching { started.control.write(message) }
                }
                try {
                    connection.cancellableIo { stream(started.video.input, surface) }
                } finally {
                    sender.cancel()
                }
            }
        } finally {
            videoSize = null
            streams?.close()
            adb?.close()
        }
    }

    /** Reads and decodes the video stream until it ends. Blocking. */
    private fun stream(input: InputStream, surface: Surface): Boolean {
        var streamed = false
        val data = DataInputStream(BufferedInputStream(input, READ_BUFFER))
        try {
            val codec = data.readInt()
            if (codec != SCRCPY_CODEC_H264) throw IOException("scrcpy could not capture the screen (code $codec)")
            LiveDecoder(surface).use { decoder ->
                val header = ByteArray(SCRCPY_HEADER_SIZE)
                while (true) {
                    data.readFully(header)
                    when (val parsed = parseScrcpyHeader(header)) {
                        is ScrcpyHeader.Session -> {
                            trace("Live view: picture ${parsed.width}x${parsed.height}")
                            decoder.onSession(parsed.width, parsed.height)
                            videoSize = parsed.width to parsed.height
                            _state.value = LiveState.Streaming
                            streamed = true
                        }
                        is ScrcpyHeader.Packet -> {
                            if (parsed.size < 0 || parsed.size > MAX_PACKET) throw IOException("Bad packet size ${parsed.size}")
                            val packet = ByteArray(parsed.size).also { data.readFully(it) }
                            decoder.onPacket(packet, parsed.config, parsed.ptsUs)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Once a picture has arrived, any end of the stream (socket closed, decoder gone with
            // the surface) is a normal stop that the caller may retry.
            if (!streamed) throw e
        }
        return streamed
    }

    private companion object {
        const val ADB_PORT = 5555
        const val APPROVAL_TIMEOUT_MS = 60_000
        const val RETRY_MS = 5_000L
        /** About 720p: enough to read menus, light on the TV's encoder. */
        const val MAX_SIZE = 1280
        const val MAX_FPS = 30
        const val BIT_RATE = 2_000_000
        const val READ_BUFFER = 64 * 1024
        const val MAX_PACKET = 8 * 1024 * 1024
    }
}
