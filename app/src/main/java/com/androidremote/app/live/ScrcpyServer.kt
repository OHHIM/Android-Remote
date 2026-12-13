package com.androidremote.app.live

import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.adb.AdbConnection
import com.androidremote.app.tv.adb.AdbStream
import com.androidremote.app.tv.adb.push
import kotlinx.coroutines.delay
import java.io.IOException
import java.security.MessageDigest
import kotlin.random.Random

/** Version of the bundled server; the server refuses to start for any other client version. */
const val SCRCPY_VERSION = "5.1"

/** Asset name of the bundled server (scrcpy-server-v5.1 from Genymobile/scrcpy's release). */
const val SCRCPY_ASSET = "scrcpy-server-v$SCRCPY_VERSION"

/** Where the server is pushed on the TV, as scrcpy itself does. */
const val SCRCPY_DEVICE_PATH = "/data/local/tmp/scrcpy-server.jar"

/** The abstract socket the server listens on for [scid]. */
fun scrcpySocketName(scid: Int): String = "scrcpy_%08x".format(scid)

/**
 * The shell command that starts the server: video and touch control, no audio, no clipboard
 * sync, and never turning the screen on or keeping it awake.
 */
fun scrcpyServerCommand(scid: Int, maxSize: Int, maxFps: Int, bitRate: Int): String = listOf(
    "CLASSPATH=$SCRCPY_DEVICE_PATH",
    "app_process",
    "/",
    "com.genymobile.scrcpy.Server",
    SCRCPY_VERSION,
    "scid=%08x".format(scid),
    "log_level=warn",
    "video=true",
    "audio=false",
    "control=true",
    "clipboard_autosync=false",
    "tunnel_forward=true",
    "send_device_meta=false",
    "send_dummy_byte=false",
    "video_codec=h264",
    "max_size=$maxSize",
    "max_fps=$maxFps",
    "video_bit_rate=$bitRate",
    // Its default is true, which would switch the TV's screen on.
    "power_on=false",
    "stay_awake=false",
    "cleanup=true",
).joinToString(" ")

/** A running server: [video] carries the stream, [control] takes touches; closing them and [process] stops it. */
class ScrcpyStreams(val process: AdbStream, val video: AdbStream, val control: AdbStream) {
    fun close() {
        runCatching { control.close() }
        runCatching { video.close() }
        runCatching { process.close() }
    }
}

/**
 * Puts the bundled scrcpy server on the TV (only when the copy there differs) and starts it.
 *
 * @param serverBytes the bundled server file.
 */
class ScrcpyServer(private val serverBytes: () -> ByteArray) {

    suspend fun start(adb: AdbConnection, maxSize: Int, maxFps: Int, bitRate: Int, trace: Trace): ScrcpyStreams {
        val bytes = serverBytes()
        val localMd5 = md5Hex(bytes)
        val remoteMd5 = runCatching {
            adb.open("exec:md5sum $SCRCPY_DEVICE_PATH").use { String(it.readAll()).trim().substringBefore(' ') }
        }.getOrDefault("")
        if (remoteMd5 != localMd5) {
            trace("Live view: pushing the scrcpy server (${bytes.size / 1024} KB)")
            adb.push(bytes, SCRCPY_DEVICE_PATH)
        }

        val scid = Random.nextInt(0, Int.MAX_VALUE)
        val process = adb.open("exec:" + scrcpyServerCommand(scid, maxSize, maxFps, bitRate))
        val socket = "localabstract:" + scrcpySocketName(scid)
        repeat(CONNECT_ATTEMPTS) {
            val video = try {
                adb.open(socket)
            } catch (_: IOException) {
                delay(CONNECT_RETRY_MS)
                return@repeat
            }
            // The server accepts the video socket first, then the control socket on the same name.
            val control = try {
                adb.open(socket)
            } catch (e: IOException) {
                video.close()
                process.close()
                throw IOException("The scrcpy server did not accept its control socket", e)
            }
            return ScrcpyStreams(process, video, control)
        }
        process.close()
        throw IOException("The scrcpy server did not start")
    }

    private companion object {
        const val CONNECT_ATTEMPTS = 50
        const val CONNECT_RETRY_MS = 100L

        fun md5Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
