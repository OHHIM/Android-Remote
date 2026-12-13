package com.androidremote.app.live

import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Build
import android.view.Surface
import java.io.Closeable

/** Decodes scrcpy's H.264 packets straight onto [surface], dropping nothing it can avoid. */
class LiveDecoder(private val surface: Surface) : Closeable {

    private var codec: MediaCodec? = null
    private val info = MediaCodec.BufferInfo()

    /** A new session (first picture or a size change): starts a fresh decoder for [width] x [height]. */
    fun onSession(width: Int, height: Int) {
        close()
        val format = MediaFormat.createVideoFormat(MIME, width, height).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
        }
        codec = MediaCodec.createDecoderByType(MIME).apply {
            configure(format, surface, null, 0)
            start()
        }
    }

    /** Queues one packet (a config packet carries SPS/PPS) and shows every decoded frame at once. */
    fun onPacket(data: ByteArray, config: Boolean, ptsUs: Long) {
        val decoder = codec ?: return
        repeat(INPUT_ATTEMPTS) {
            drain(decoder)
            val index = decoder.dequeueInputBuffer(INPUT_TIMEOUT_US)
            if (index >= 0) {
                val buffer = decoder.getInputBuffer(index) ?: return
                buffer.clear()
                buffer.put(data)
                decoder.queueInputBuffer(index, 0, data.size, ptsUs, if (config) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0)
                drain(decoder)
                return
            }
        }
    }

    private fun drain(decoder: MediaCodec) {
        while (true) {
            val index = decoder.dequeueOutputBuffer(info, 0)
            when {
                index >= 0 -> decoder.releaseOutputBuffer(index, true)
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                else -> Unit // format or buffers changed: keep draining
            }
        }
    }

    override fun close() {
        codec?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        codec = null
    }

    private companion object {
        const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        const val INPUT_TIMEOUT_US = 10_000L
        const val INPUT_ATTEMPTS = 20
    }
}
