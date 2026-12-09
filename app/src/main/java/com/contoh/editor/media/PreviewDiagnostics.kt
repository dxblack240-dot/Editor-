package com.contoh.editor.media

import android.util.Log
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Sistem diagnostik terstruktur untuk Preview Engine:
 * mencatat lifecycle EGL/Surface, decoder aktif, frame drop, waktu render GPU,
 * penerapan template, dan pemulihan error Media3.
 */
object PreviewDiagnostics {
    const val TAG_INIT = "PREVIEW_INIT"
    const val TAG_PLAYBACK = "PREVIEW_PLAYBACK"
    const val TAG_DECODER = "PREVIEW_DECODER"
    const val TAG_RENDER = "PREVIEW_RENDER"
    const val TAG_SURFACE = "PREVIEW_SURFACE"
    const val TAG_TEMPLATE = "PREVIEW_TEMPLATE"
    const val TAG_RECOVERY = "PREVIEW_RECOVERY"

    private val activeVideoDecoders = AtomicInteger(0)
    private val activeAudioDecoders = AtomicInteger(0)
    private val droppedFrames = AtomicLong(0L)
    private val renderedFrames = AtomicLong(0L)
    private val lastRenderCostMs = AtomicLong(0L)

    @Volatile
    var lastErrorSummary: String? = null
        private set

    fun logInit(msg: String) {
        Log.i(TAG_INIT, msg)
    }

    fun logPlayback(msg: String) {
        Log.d(TAG_PLAYBACK, msg)
    }

    fun logDecoder(msg: String) {
        Log.i(TAG_DECODER, "$msg | videoDecoders=${activeVideoDecoders.get()} audioDecoders=${activeAudioDecoders.get()}")
    }

    fun logSurface(msg: String) {
        Log.i(TAG_SURFACE, msg)
    }

    fun logTemplate(msg: String) {
        Log.i(TAG_TEMPLATE, msg)
    }

    fun logRecovery(msg: String, error: Throwable? = null) {
        if (error != null) {
            Log.w(TAG_RECOVERY, msg, error)
        } else {
            Log.w(TAG_RECOVERY, msg)
        }
    }

    fun onVideoDecoderCreated(clipId: String, uri: String) {
        val count = activeVideoDecoders.incrementAndGet()
        Log.i(TAG_DECODER, "Created video decoder clip=$clipId active=$count uri=$uri")
    }

    fun onVideoDecoderReleased(clipId: String) {
        val count = activeVideoDecoders.decrementAndGet().coerceAtLeast(0)
        activeVideoDecoders.set(count)
        Log.i(TAG_DECODER, "Released video decoder clip=$clipId active=$count")
    }

    fun onAudioDecoderCreated(id: String) {
        val count = activeAudioDecoders.incrementAndGet()
        Log.d(TAG_DECODER, "Created audio decoder id=$id active=$count")
    }

    fun onAudioDecoderReleased(id: String) {
        val count = activeAudioDecoders.decrementAndGet().coerceAtLeast(0)
        activeAudioDecoders.set(count)
        Log.d(TAG_DECODER, "Released audio decoder id=$id active=$count")
    }

    fun recordFrameRendered(costMs: Long) {
        renderedFrames.incrementAndGet()
        lastRenderCostMs.set(costMs)
        if (costMs > 34L) {
            Log.w(TAG_RENDER, "Slow frame render: ${costMs}ms (rendered=${renderedFrames.get()}, dropped=${droppedFrames.get()})")
        }
    }

    fun recordFrameDropped() {
        val d = droppedFrames.incrementAndGet()
        if (d % 30L == 1L) {
            Log.w(TAG_RENDER, "Frame dropped count=$d lastRenderMs=${lastRenderCostMs.get()}")
        }
    }

    fun recordError(tag: String, message: String, error: Throwable? = null) {
        lastErrorSummary = message
        Log.e(tag, message, error)
    }

    fun clearError() {
        lastErrorSummary = null
    }

    fun snapshotSummary(): String =
        "vDec=${activeVideoDecoders.get()} aDec=${activeAudioDecoders.get()} " +
            "rendered=${renderedFrames.get()} dropped=${droppedFrames.get()} " +
            "lastRenderMs=${lastRenderCostMs.get()}"
}
