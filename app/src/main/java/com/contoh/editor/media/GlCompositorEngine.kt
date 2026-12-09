package com.contoh.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.contoh.editor.domain.AspectFitCalculator
import com.contoh.editor.domain.BlendMode
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EffectConfiguration
import com.contoh.editor.domain.EffectConfigurationResolver
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.RenderConfiguration
import com.contoh.editor.domain.ResolvedVideoLayer
import com.contoh.editor.domain.TimelineClock
import com.contoh.editor.domain.TimelineEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Mesin kompositor multi-video real-time berbasis OpenGL ES 3.0 + EGL14 + SurfaceTexture.
 *
 * Perbaikan arsitektur utama:
 * - Windowed Decoder Pool + Reuse by URI (maksimal 2-3 decoder hardware aktif bersamaan)
 *   sehingga template multi-slot tidak melebihi batas MediaCodec perangkat.
 * - Pbuffer EGL fallback sehingga glGenTextures / SurfaceTexture selalu memiliki EGLContext valid.
 * - Cached GLSL uniform/attribute locations & zero-allocation matrix pada hot loop.
 * - Seek cooldown & threshold 350ms agar hardware decoder tidak terus-menerus di-flush (anti-stutter).
 * - Pemulihan aman bertahap (maksimal 2x percobaan) tanpa infinite restart loop.
 */
@OptIn(UnstableApi::class)
class GlCompositorEngine(
    private val context: Context,
    private val clock: TimelineClock,
    private val onError: (String) -> Unit = {},
    private val onRecovered: () -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val glThread = HandlerThread("GlPreviewRenderThread").apply { start() }
    private val glHandler = Handler(glThread.looper)

    @Volatile
    private var currentProject: Project? = null

    @Volatile
    private var renderConfig: RenderConfiguration = RenderConfiguration(720, 1280, 30, isPreview = true)

    @Volatile
    private var released = false

    @Volatile
    private var maxConcurrentDecoders = DEFAULT_MAX_DECODERS

    @Volatile
    private var recoveryAttempts = 0

    @Volatile
    private var scrubbing = false

    @Volatile
    private var adaptiveDownscale = false
    private var slowFrameStreak = 0

    private val renderPending = AtomicBoolean(false)
    private var lastSlotSyncMs = -1L

    // --- State EGL & GL (hanya diakses di glThread) ---
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var eglConfig: EGLConfig? = null
    private var outputWidth = 720
    private var outputHeight = 1280

    private var oesHandles: ProgramHandles? = null
    private var tex2dHandles: ProgramHandles? = null
    private var quadBuffer: FloatBuffer? = null
    private val mvpMatrix = FloatArray(16)

    // FBO untuk blend mode non-Normal
    private var pingFbo = 0
    private var pingTex = 0

    // Slot decoder video (key = clip.id) & cache tekstur gambar (key = clip.id)
    private val videoSlots = ConcurrentHashMap<String, VideoDecoderSlot>()
    private val imageTextures = ConcurrentHashMap<String, ImageTextureSlot>()

    private class ProgramHandles(val program: Int) {
        val aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        val aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        val uMvpMatrix = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        val uTexMatrix = GLES20.glGetUniformLocation(program, "uTexMatrix")
        val uTexture = GLES20.glGetUniformLocation(program, "uTexture")
        val uCrop = GLES20.glGetUniformLocation(program, "uCrop")
        val uBrightness = GLES20.glGetUniformLocation(program, "uBrightness")
        val uContrast = GLES20.glGetUniformLocation(program, "uContrast")
        val uSaturation = GLES20.glGetUniformLocation(program, "uSaturation")
        val uExposure = GLES20.glGetUniformLocation(program, "uExposure")
        val uTemperature = GLES20.glGetUniformLocation(program, "uTemperature")
        val uTint = GLES20.glGetUniformLocation(program, "uTint")
        val uRgbScale = GLES20.glGetUniformLocation(program, "uRgbScale")
        val uBlur = GLES20.glGetUniformLocation(program, "uBlur")
        val uSharpen = GLES20.glGetUniformLocation(program, "uSharpen")
        val uVignette = GLES20.glGetUniformLocation(program, "uVignette")
        val uPixelate = GLES20.glGetUniformLocation(program, "uPixelate")
        val uRgbShift = GLES20.glGetUniformLocation(program, "uRgbShift")
        val uFlash = GLES20.glGetUniformLocation(program, "uFlash")
        val uOpacity = GLES20.glGetUniformLocation(program, "uOpacity")
        val uTexelSize = GLES20.glGetUniformLocation(program, "uTexelSize")
        val uChromaEnabled = GLES20.glGetUniformLocation(program, "uChromaEnabled")
        val uChromaColor = GLES20.glGetUniformLocation(program, "uChromaColor")
        val uChromaTolerance = GLES20.glGetUniformLocation(program, "uChromaTolerance")
        val uChromaSoftness = GLES20.glGetUniformLocation(program, "uChromaSoftness")
    }

    private class VideoDecoderSlot(
        @Volatile var clipId: String,
        val uri: String,
        val oesTexId: Int,
        val surfaceTexture: SurfaceTexture,
        val surface: Surface,
        val player: ExoPlayer,
        @Volatile var hasFrame: Boolean = false,
        @Volatile var lastSeekTargetMs: Long = -1L,
        @Volatile var lastSeekWallMs: Long = 0L,
        @Volatile var lastSpeed: Float = 1.0f,
        @Volatile var lastUsedWallMs: Long = SystemClock.elapsedRealtime(),
        @Volatile var videoWidth: Int = 0,
        @Volatile var videoHeight: Int = 0,
        @Volatile var pixelWidthHeightRatio: Float = 1f,
        @Volatile var surfaceAttached: Boolean = false,
        val texMatrix: FloatArray = FloatArray(16).apply { Matrix.setIdentityM(this, 0) },
    ) {
        val sourceAspect: Float
            get() = if (videoWidth > 0 && videoHeight > 0) {
                (videoWidth.toFloat() * pixelWidthHeightRatio) / videoHeight.toFloat()
            } else {
                0f
            }
    }

    private class ImageTextureSlot(
        val clipId: String,
        val uri: String,
        val texId: Int,
        val width: Int,
        val height: Int,
    )

    private val frameLoopRunnable = object : Runnable {
        override fun run() {
            if (released) return
            if (clock.isPlaying) {
                val now = clock.currentPositionMs()
                val proj = currentProject
                if (proj != null && (lastSlotSyncMs < 0L || abs(now - lastSlotSyncMs) >= 250L)) {
                    lastSlotSyncMs = now
                    syncVideoSlotsWindow(proj, now)
                }
                requestRender()
                val targetFps = if (adaptiveDownscale) 24 else renderConfig.fps.coerceIn(15, 60)
                val intervalMs = (1000L / targetFps).coerceAtLeast(16L)
                mainHandler.postDelayed(this, intervalMs)
            }
        }
    }

    fun attachSurface(surface: Surface, width: Int, height: Int) {
        if (released) return
        PreviewDiagnostics.logSurface("attachSurface ${width}x${height}")
        glHandler.post {
            if (released) return@post
            initEglIfNeeded()
            destroyWindowSurface()
            outputWidth = width.coerceAtLeast(2)
            outputHeight = height.coerceAtLeast(2)
            val cfg = eglConfig ?: return@post
            eglSurface = runCatching {
                EGL14.eglCreateWindowSurface(
                    eglDisplay,
                    cfg,
                    surface,
                    intArrayOf(EGL14.EGL_NONE),
                    0,
                )
            }.getOrDefault(EGL14.EGL_NO_SURFACE)
            if (eglSurface != EGL14.EGL_NO_SURFACE && makeCurrent(eglSurface)) {
                initProgramsIfNeeded()
                ensurePingFbo(outputWidth, outputHeight)
                requestRender()
            } else {
                PreviewDiagnostics.recordError(
                    PreviewDiagnostics.TAG_SURFACE,
                    "eglCreateWindowSurface gagal: err=0x${Integer.toHexString(EGL14.eglGetError())}",
                )
            }
        }
    }

    fun resizeSurface(width: Int, height: Int) {
        if (released) return
        glHandler.post {
            if (released) return@post
            outputWidth = width.coerceAtLeast(2)
            outputHeight = height.coerceAtLeast(2)
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
                if (makeCurrent(eglSurface)) {
                    ensurePingFbo(outputWidth, outputHeight)
                }
            }
            requestRender()
        }
    }

    fun detachSurface() {
        PreviewDiagnostics.logSurface("detachSurface")
        mainHandler.removeCallbacks(frameLoopRunnable)
        glHandler.post {
            destroyWindowSurface()
            if (pbufferSurface != EGL14.EGL_NO_SURFACE && eglContext != EGL14.EGL_NO_CONTEXT) {
                makeCurrent(pbufferSurface)
            }
        }
    }

    fun setScrubbingMode(enabled: Boolean) {
        if (scrubbing == enabled) return
        scrubbing = enabled
        mainHandler.post {
            if (released) return@post
            videoSlots.values.forEach { slot ->
                runCatching { slot.player.setScrubbingModeEnabled(enabled) }
            }
        }
    }

    /**
     * Memperbarui proyek dengan decoder windowing & reuse berdasarkan URI.
     * Menerapkan template 5-9 slot dari 1-2 video hanya memakai 1-2 hardware decoder.
     */
    fun updateProject(project: Project) {
        if (released) return
        currentProject = project
        renderConfig = RenderConfiguration.forPreview(project)
        clock.totalDurationMs = project.totalDurationMs

        mainHandler.post {
            if (released) return@post
            val now = clock.currentPositionMs()
            lastSlotSyncMs = now
            syncVideoSlotsWindow(project, now)
            requestRender()
        }
    }

    fun onPlayStateChanged(playing: Boolean) {
        mainHandler.removeCallbacks(frameLoopRunnable)
        val proj = currentProject ?: return
        val now = clock.currentPositionMs()
        mainHandler.post {
            if (released) return@post
            syncVideoSlotsWindow(proj, now)
            val snap = TimelineEngine.snapshotAt(proj, now)
            snap.videoLayers.forEach { layer ->
                if (layer.clip.isImage) return@forEach
                val slot = videoSlots[layer.clip.id] ?: return@forEach
                if (playing) {
                    val target = layer.sourceTimeMs(now)
                    if (abs(slot.player.currentPosition - target) > 120L) {
                        slot.player.seekTo(target)
                        slot.lastSeekTargetMs = target
                        slot.lastSeekWallMs = SystemClock.elapsedRealtime()
                    }
                    val spd = layer.clip.effectiveSpeed.coerceIn(0.1f, 100f)
                    if (abs(slot.lastSpeed - spd) > 0.01f) {
                        slot.lastSpeed = spd
                        slot.player.setPlaybackSpeed(spd)
                    }
                    if (slot.player.playbackState == Player.STATE_ENDED) {
                        slot.player.seekTo(target)
                    }
                    slot.player.play()
                } else {
                    slot.player.pause()
                }
            }
            if (!playing) {
                videoSlots.values.forEach { if (it.player.isPlaying) it.player.pause() }
                requestRender()
            } else {
                mainHandler.post(frameLoopRunnable)
            }
        }
    }

    fun onSeek(timelineMs: Long) {
        if (released) return
        val proj = currentProject ?: return
        mainHandler.post {
            if (released) return@post
            syncVideoSlotsWindow(proj, timelineMs)
            val snap = TimelineEngine.snapshotAt(proj, timelineMs)
            val nowWall = SystemClock.elapsedRealtime()
            snap.videoLayers.forEach { layer ->
                if (layer.clip.isImage) return@forEach
                val slot = videoSlots[layer.clip.id] ?: return@forEach
                val target = layer.sourceTimeMs(timelineMs)
                if (abs(slot.lastSeekTargetMs - target) >= 20L || !slot.hasFrame) {
                    slot.lastSeekTargetMs = target
                    slot.lastSeekWallMs = nowWall
                    slot.player.seekTo(target)
                }
            }
            requestRender()
        }
    }

    /**
     * Pemulihan manual atau otomatis yang aman: melepas seluruh slot bermasalah,
     * menurunkan batas decoder bila perlu, dan menyiapkan ulang layer aktif di posisi clock saat ini.
     */
    fun recover(forceResetLimit: Boolean = true) {
        if (released) return
        if (forceResetLimit) {
            recoveryAttempts = 0
        }
        PreviewDiagnostics.logRecovery("Memulai pemulihan preview (maxDecoders=$maxConcurrentDecoders)")
        mainHandler.post {
            if (released) return@post
            val oldSlots = videoSlots.values.toList()
            videoSlots.clear()
            oldSlots.forEach { releaseVideoSlot(it) }
            PreviewDiagnostics.clearError()
            currentProject?.let { proj ->
                val now = clock.currentPositionMs()
                syncVideoSlotsWindow(proj, now)
                if (clock.isPlaying) {
                    onPlayStateChanged(true)
                } else {
                    onSeek(now)
                }
            }
            onRecovered()
        }
    }

    fun requestRender() {
        if (released) return
        if (!renderPending.compareAndSet(false, true)) {
            PreviewDiagnostics.recordFrameDropped()
            return
        }
        glHandler.post {
            try {
                renderFrameOnGlThread()
            } finally {
                renderPending.set(false)
            }
        }
    }

    private fun selectWindowedVideoClips(project: Project, nowMs: Long): List<Clip> {
        val allLayers = TimelineEngine.resolveVideoLayers(project)
        val activeVideo = allLayers.filter { !it.clip.isImage && it.isActiveAt(nowMs) }
        val upcomingVideo = allLayers
            .filter { !it.clip.isImage && !it.isActiveAt(nowMs) && it.timelineStartMs > nowMs }
            .sortedBy { it.timelineStartMs }
        val combined = (activeVideo + upcomingVideo).map { it.clip }.distinctBy { it.id }
        return combined.take(maxConcurrentDecoders.coerceAtLeast(1))
    }

    private fun syncVideoSlotsWindow(project: Project, nowMs: Long) {
        // 1. Kelola tekstur gambar (tidak memakai hardware video decoder)
        val allImageIds = project.clips.filter { it.isImage }.map { it.id }.toSet()
        imageTextures.keys.filter { it !in allImageIds }.forEach { id ->
            imageTextures.remove(id)?.let { img ->
                glHandler.post {
                    if (ensureGlContextForResource()) {
                        GLES20.glDeleteTextures(1, intArrayOf(img.texId), 0)
                    }
                }
            }
        }
        project.clips.filter { it.isImage }.forEach { clip ->
            val existingImg = imageTextures[clip.id]
            if (existingImg == null || existingImg.uri != clip.uri) {
                if (existingImg != null) {
                    glHandler.post {
                        if (ensureGlContextForResource()) {
                            GLES20.glDeleteTextures(1, intArrayOf(existingImg.texId), 0)
                        }
                    }
                }
                loadImageTextureAsync(clip)
            }
        }

        // 2. Kelola windowed video decoders (aktif sekarang + 1 prewarm berikutnya)
        val neededClips = selectWindowedVideoClips(project, nowMs)
        val neededIds = neededClips.map { it.id }.toSet()
        val nowWall = SystemClock.elapsedRealtime()

        // Pisahkan slot yang tidak lagi di window aktif agar bisa di-reuse oleh URI yang sama!
        val idleSlots = mutableListOf<VideoDecoderSlot>()
        videoSlots.keys.filter { it !in neededIds }.forEach { oldId ->
            videoSlots.remove(oldId)?.let { slot ->
                if (slot.player.isPlaying) slot.player.pause()
                idleSlots.add(slot)
            }
        }

        neededClips.forEach { clip ->
            val existing = videoSlots[clip.id]
            if (existing != null && existing.uri == clip.uri) {
                existing.lastUsedWallMs = nowWall
                return@forEach
            }
            if (existing != null) {
                releaseVideoSlot(existing)
                videoSlots.remove(clip.id)
            }

            // Coba reuse idle slot dengan URI yang sama (0 decoder rebuild saat ganti slot template / Undo / Redo!)
            val reusableIdx = idleSlots.indexOfFirst { it.uri == clip.uri }
            if (reusableIdx >= 0) {
                val reused = idleSlots.removeAt(reusableIdx)
                reused.clipId = clip.id
                reused.lastUsedWallMs = nowWall
                reused.lastSeekTargetMs = -1L
                videoSlots[clip.id] = reused
                PreviewDiagnostics.logDecoder("Reused warm decoder for clip=${clip.id} uri=${clip.uri}")
                val snap = TimelineEngine.snapshotAt(project, nowMs)
                snap.videoLayers.firstOrNull { it.clip.id == clip.id }?.let { layer ->
                    val target = layer.sourceTimeMs(nowMs)
                    reused.player.seekTo(target)
                    reused.lastSeekTargetMs = target
                    if (clock.isPlaying) reused.player.play()
                }
            } else {
                createVideoSlot(clip)
            }
        }

        // Lepas sisa idle slots yang tidak terpakai
        idleSlots.forEach { releaseVideoSlot(it) }
    }

    private fun releaseVideoSlot(slot: VideoDecoderSlot) {
        runCatching {
            slot.player.clearVideoSurface()
            slot.player.release()
        }
        PreviewDiagnostics.onVideoDecoderReleased(slot.clipId)
        glHandler.post {
            if (ensureGlContextForResource()) {
                runCatching { slot.surface.release() }
                runCatching { slot.surfaceTexture.release() }
                GLES20.glDeleteTextures(1, intArrayOf(slot.oesTexId), 0)
            }
        }
    }

    private fun createVideoSlot(clip: Clip) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1_000, 5_000, 200, 400)
            .build()

        val player = ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .apply {
                volume = 0f // Audio dikelola terpusat oleh MultiAudioSyncMixer
                setScrubbingModeEnabled(scrubbing)
                // Tanpa ClippingConfiguration agar satu ExoPlayer dapat dipakai ulang lintas slot template
                setMediaItem(MediaItem.Builder().setUri(clip.uri).build())
                addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            videoSlots[clip.id]?.let { slot ->
                                slot.videoWidth = videoSize.width
                                slot.videoHeight = videoSize.height
                                slot.pixelWidthHeightRatio = videoSize.pixelWidthHeightRatio
                            }
                            requestRender()
                        }
                    }

                    override fun onRenderedFirstFrame() {
                        videoSlots[clip.id]?.hasFrame = true
                        recoveryAttempts = 0
                        PreviewDiagnostics.logInit("First frame rendered clip=${clip.id}")
                        requestRender()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val msg = "Decoder klip gagal (${error.errorCodeName})"
                        PreviewDiagnostics.recordError(PreviewDiagnostics.TAG_DECODER, "$msg clip=${clip.id}", error)
                        handleDecoderFailure(clip.id, error)
                    }
                })
                prepare()
            }

        PreviewDiagnostics.onVideoDecoderCreated(clip.id, clip.uri)

        glHandler.post {
            if (released) {
                mainHandler.post {
                    runCatching { player.release() }
                    PreviewDiagnostics.onVideoDecoderReleased(clip.id)
                }
                return@post
            }
            if (!ensureGlContextForResource()) {
                PreviewDiagnostics.recordError(PreviewDiagnostics.TAG_SURFACE, "Gagal menyiapkan EGLContext untuk SurfaceTexture")
                mainHandler.post {
                    runCatching { player.release() }
                    PreviewDiagnostics.onVideoDecoderReleased(clip.id)
                }
                return@post
            }

            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val oesTex = texIds[0]
            if (oesTex == 0) {
                PreviewDiagnostics.recordError(PreviewDiagnostics.TAG_SURFACE, "glGenTextures mengembalikan 0 untuk OES texture")
                mainHandler.post {
                    runCatching { player.release() }
                    PreviewDiagnostics.onVideoDecoderReleased(clip.id)
                }
                return@post
            }
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(oesTex)
            val surf = Surface(st)
            val slot = VideoDecoderSlot(clip.id, clip.uri, oesTex, st, surf, player)
            st.setOnFrameAvailableListener({
                slot.hasFrame = true
                requestRender()
            }, glHandler)
            videoSlots[clip.id] = slot

            mainHandler.post {
                if (released || videoSlots[clip.id] !== slot) {
                    releaseVideoSlot(slot)
                    return@post
                }
                player.setVideoSurface(surf)
                slot.surfaceAttached = true
                val cur = clock.currentPositionMs()
                val layer = currentProject?.let {
                    TimelineEngine.snapshotAt(it, cur).videoLayers.firstOrNull { l -> l.clip.id == slot.clipId }
                }
                if (layer != null) {
                    val target = layer.sourceTimeMs(cur)
                    player.seekTo(target)
                    slot.lastSeekTargetMs = target
                    slot.lastSeekWallMs = SystemClock.elapsedRealtime()
                    if (clock.isPlaying) {
                        val spd = layer.clip.effectiveSpeed.coerceIn(0.1f, 100f)
                        slot.lastSpeed = spd
                        player.setPlaybackSpeed(spd)
                        player.play()
                    }
                } else {
                    player.seekTo(clip.sourceInMs)
                    slot.lastSeekTargetMs = clip.sourceInMs
                }
            }
        }
    }

    private fun handleDecoderFailure(clipId: String, error: PlaybackException) {
        if (released) return
        val isDecoderPressure = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES

        if (isDecoderPressure && recoveryAttempts < MAX_AUTO_RECOVERY_ATTEMPTS) {
            recoveryAttempts++
            if (maxConcurrentDecoders > 1) {
                maxConcurrentDecoders = 1
                PreviewDiagnostics.logRecovery("Tekanan decoder terdeteksi (${error.errorCodeName}); menurunkan maxConcurrentDecoders -> 1 (percobaan $recoveryAttempts)")
            } else {
                PreviewDiagnostics.logRecovery("Mencoba pemulihan decoder aman untuk clip=$clipId (percobaan $recoveryAttempts)")
            }
            recover(forceResetLimit = false)
        } else {
            onError("Decoder klip gagal: ${error.errorCodeName} (${PreviewDiagnostics.snapshotSummary()})")
        }
    }

    private fun loadImageTextureAsync(clip: Clip) {
        glHandler.post {
            if (released) return@post
            val maxDim = if (renderConfig.lowQualityPreview || adaptiveDownscale) 640 else 1080
            val bmp = decodeDownsampledBitmap(clip.uri, maxDim) ?: return@post
            if (!ensureGlContextForResource()) {
                bmp.recycle()
                return@post
            }
            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val texId = texIds[0]
            if (texId == 0) {
                bmp.recycle()
                return@post
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            val w = bmp.width
            val h = bmp.height
            bmp.recycle()
            imageTextures[clip.id] = ImageTextureSlot(clip.id, clip.uri, texId, w, h)
            requestRender()
        }
    }

    private fun decodeDownsampledBitmap(uriStr: String, maxSize: Int): Bitmap? = runCatching {
        val uri = Uri.parse(uriStr)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()

    private fun renderFrameOnGlThread() {
        if (released || eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return
        if (!makeCurrent(eglSurface)) return
        val project = currentProject ?: return

        val startNs = SystemClock.elapsedRealtimeNanos()
        val nowMs = clock.currentPositionMs()
        val snapshot = TimelineEngine.snapshotAt(project, nowMs)

        // Sinkronisasi decoder hanya dengan threshold lebar + cooldown agar tidak memicu seek-flush loop
        if (clock.isPlaying) {
            mainHandler.post {
                if (!released) {
                    syncActiveDecodersDuringPlayback(snapshot.videoLayers, nowMs)
                }
            }
        }

        val hasCustomBlend = snapshot.videoLayers.any { it.clip.blendMode != BlendMode.NORMAL }
        if (hasCustomBlend && pingFbo != 0) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, pingFbo)
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        }

        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_BLEND)

        val aspect = outputWidth.toFloat() / outputHeight.coerceAtLeast(1).toFloat()

        for (layer in snapshot.videoLayers) {
            val clip = layer.clip
            val localMs = layer.localTimelineMs(nowMs)
            val clipEffects = project.effects.filter { it.clipId == clip.id }
            val cfg = EffectConfigurationResolver.resolve(
                clip = clip,
                clipEffects = clipEffects,
                keyframes = project.keyframes,
                localMs = localMs,
                durationMs = layer.timelineDurationMs,
            )

            when (cfg.blendMode) {
                BlendMode.NORMAL -> GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                BlendMode.ADD -> GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                BlendMode.MULTIPLY -> GLES20.glBlendFunc(GLES20.GL_DST_COLOR, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                BlendMode.SCREEN -> GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_COLOR)
                BlendMode.OVERLAY -> GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            }

            if (clip.isImage) {
                val imgSlot = imageTextures[clip.id] ?: continue
                val imgAspect = imgSlot.width.toFloat() / imgSlot.height.coerceAtLeast(1).toFloat()
                drawLayer(
                    handles = tex2dHandles,
                    isOes = false,
                    texId = imgSlot.texId,
                    texMatrix = IDENTITY_MATRIX,
                    cfg = cfg,
                    canvasAspect = aspect,
                    sourceAspect = imgAspect,
                )
            } else {
                val vidSlot = videoSlots[clip.id] ?: continue
                runCatching { vidSlot.surfaceTexture.updateTexImage() }
                vidSlot.surfaceTexture.getTransformMatrix(vidSlot.texMatrix)
                if (!vidSlot.hasFrame) continue
                val srcAspect = vidSlot.sourceAspect.takeIf { it > 0f } ?: aspect
                drawLayer(
                    handles = oesHandles,
                    isOes = true,
                    texId = vidSlot.oesTexId,
                    texMatrix = vidSlot.texMatrix,
                    cfg = cfg,
                    canvasAspect = aspect,
                    sourceAspect = srcAspect,
                )
            }
        }

        if (hasCustomBlend && pingFbo != 0) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, outputWidth, outputHeight)
            GLES20.glDisable(GLES20.GL_BLEND)
            drawLayer(
                handles = tex2dHandles,
                isOes = false,
                texId = pingTex,
                texMatrix = IDENTITY_MATRIX,
                cfg = DEFAULT_PASSTHROUGH_CFG,
                canvasAspect = aspect,
                sourceAspect = aspect,
            )
        }

        EGL14.eglSwapBuffers(eglDisplay, eglSurface)

        val costMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L
        PreviewDiagnostics.recordFrameRendered(costMs)
        if (costMs > 45L) {
            slowFrameStreak++
            if (slowFrameStreak >= 10 && !adaptiveDownscale) {
                adaptiveDownscale = true
                PreviewDiagnostics.logPlayback("Mengaktifkan adaptiveDownscale preview karena GPU render lambat (${costMs}ms)")
            }
        } else {
            slowFrameStreak = 0
        }
    }

    private fun syncActiveDecodersDuringPlayback(activeLayers: List<ResolvedVideoLayer>, nowMs: Long) {
        val activeIds = activeLayers.map { it.clip.id }.toSet()
        videoSlots.forEach { (id, slot) ->
            if (id !in activeIds && slot.player.isPlaying) {
                slot.player.pause()
            }
        }
        val nowWall = SystemClock.elapsedRealtime()
        activeLayers.forEach { layer ->
            if (layer.clip.isImage) return@forEach
            val slot = videoSlots[layer.clip.id] ?: return@forEach
            val targetMs = layer.sourceTimeMs(nowMs)
            val spd = layer.clip.effectiveSpeed.coerceIn(0.1f, 100f)
            if (abs(slot.lastSpeed - spd) > 0.01f) {
                slot.lastSpeed = spd
                slot.player.setPlaybackSpeed(spd)
            }
            val drift = abs(slot.player.currentPosition - targetMs)
            val cooldownElapsed = (nowWall - slot.lastSeekWallMs) >= PLAYBACK_SEEK_COOLDOWN_MS
            if (!slot.player.isPlaying) {
                if (drift > 120L && cooldownElapsed) {
                    slot.lastSeekWallMs = nowWall
                    slot.lastSeekTargetMs = targetMs
                    slot.player.seekTo(targetMs)
                }
                if (slot.player.playbackState != Player.STATE_ENDED) {
                    slot.player.play()
                }
            } else if (drift > PLAYBACK_DRIFT_THRESHOLD_MS && cooldownElapsed) {
                slot.lastSeekWallMs = nowWall
                slot.lastSeekTargetMs = targetMs
                slot.player.seekTo(targetMs)
            }
        }
    }

    private fun drawLayer(
        handles: ProgramHandles?,
        isOes: Boolean,
        texId: Int,
        texMatrix: FloatArray,
        cfg: EffectConfiguration,
        canvasAspect: Float,
        sourceAspect: Float,
    ) {
        if (handles == null || handles.program == 0 || cfg.opacity <= 0.001f) return
        val buf = quadBuffer ?: return

        GLES20.glUseProgram(handles.program)

        Matrix.setIdentityM(mvpMatrix, 0)
        val ndcX = (cfg.posX * 2f - 1f)
        val ndcY = (1f - cfg.posY * 2f)
        Matrix.translateM(mvpMatrix, 0, ndcX, ndcY, 0f)
        Matrix.scaleM(mvpMatrix, 0, 1f / canvasAspect, 1f, 1f)
        Matrix.rotateM(mvpMatrix, 0, -cfg.rotationDeg, 0f, 0f, 1f)
        Matrix.scaleM(mvpMatrix, 0, canvasAspect, 1f, 1f)
        val fit = AspectFitCalculator.compute(sourceAspect, canvasAspect, cfg.aspectMode)
        val sx = (if (cfg.mirrorH) -cfg.scale else cfg.scale) * fit.scaleX
        val sy = cfg.scale * fit.scaleY
        Matrix.scaleM(mvpMatrix, 0, sx, sy, 1f)

        GLES20.glUniformMatrix4fv(handles.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(handles.uTexMatrix, 1, false, texMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(
            if (isOes) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES20.GL_TEXTURE_2D,
            texId,
        )
        GLES20.glUniform1i(handles.uTexture, 0)

        GLES20.glUniform4f(handles.uCrop, cfg.cropLeft, cfg.cropTop, cfg.cropRight, cfg.cropBottom)
        GLES20.glUniform1f(handles.uBrightness, cfg.brightness)
        GLES20.glUniform1f(handles.uContrast, cfg.contrast)
        GLES20.glUniform1f(handles.uSaturation, cfg.saturation)
        GLES20.glUniform1f(handles.uExposure, cfg.exposure)
        GLES20.glUniform1f(handles.uTemperature, cfg.temperature)
        GLES20.glUniform1f(handles.uTint, cfg.tint)
        GLES20.glUniform3f(handles.uRgbScale, cfg.redScale, cfg.greenScale, cfg.blueScale)
        GLES20.glUniform1f(handles.uBlur, cfg.blur)
        GLES20.glUniform1f(handles.uSharpen, cfg.sharpen)
        GLES20.glUniform1f(handles.uVignette, cfg.vignette)
        GLES20.glUniform1f(handles.uPixelate, cfg.pixelate)
        GLES20.glUniform1f(handles.uRgbShift, cfg.rgbShift)
        GLES20.glUniform1f(handles.uFlash, cfg.flashAmount)
        GLES20.glUniform1f(handles.uOpacity, cfg.opacity)
        GLES20.glUniform2f(
            handles.uTexelSize,
            1f / outputWidth.coerceAtLeast(1),
            1f / outputHeight.coerceAtLeast(1),
        )

        val kr = ((cfg.chromaColorArgb shr 16) and 0xFF) / 255f
        val kg = ((cfg.chromaColorArgb shr 8) and 0xFF) / 255f
        val kb = (cfg.chromaColorArgb and 0xFF) / 255f
        GLES20.glUniform1i(handles.uChromaEnabled, if (cfg.chromaEnabled) 1 else 0)
        GLES20.glUniform3f(handles.uChromaColor, kr, kg, kb)
        GLES20.glUniform1f(handles.uChromaTolerance, cfg.chromaTolerance)
        GLES20.glUniform1f(handles.uChromaSoftness, cfg.chromaSoftness)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(handles.aPosition)
        GLES20.glVertexAttribPointer(handles.aPosition, 2, GLES20.GL_FLOAT, false, 16, buf)
        buf.position(2)
        GLES20.glEnableVertexAttribArray(handles.aTexCoord)
        GLES20.glVertexAttribPointer(handles.aTexCoord, 2, GLES20.GL_FLOAT, false, 16, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(handles.aPosition)
        GLES20.glDisableVertexAttribArray(handles.aTexCoord)
    }

    private fun initEglIfNeeded() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) return
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val configAttrs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, configAttrs, 0, configs, 0, 1, numConfigs, 0)
        eglConfig = configs[0]

        val ctxAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            val fallbackAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, fallbackAttrs, 0)
        }
        val cfg = eglConfig
        if (cfg != null && pbufferSurface == EGL14.EGL_NO_SURFACE) {
            pbufferSurface = EGL14.eglCreatePbufferSurface(
                eglDisplay,
                cfg,
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
                0,
            )
        }
    }

    private fun ensureGlContextForResource(): Boolean {
        initEglIfNeeded()
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT) return false
        val target = if (eglSurface != EGL14.EGL_NO_SURFACE) eglSurface else pbufferSurface
        if (target == EGL14.EGL_NO_SURFACE) return false
        return makeCurrent(target)
    }

    private fun makeCurrent(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE) {
            return false
        }
        if (EGL14.eglGetCurrentContext() == eglContext && EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW) == surface) {
            return true
        }
        return EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
    }

    private fun destroyWindowSurface() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
            eglSurface = EGL14.EGL_NO_SURFACE
        }
    }

    private fun initProgramsIfNeeded() {
        if (quadBuffer == null) {
            val vertices = floatArrayOf(
                -1f, -1f, 0f, 0f,
                1f, -1f, 1f, 0f,
                -1f, 1f, 0f, 1f,
                1f, 1f, 1f, 1f,
            )
            quadBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply { put(vertices); position(0) }
        }
        if (oesHandles == null) {
            oesHandles = ProgramHandles(compileProgram(VERTEX_SHADER, buildFragmentShader(isOes = true)))
        }
        if (tex2dHandles == null) {
            tex2dHandles = ProgramHandles(compileProgram(VERTEX_SHADER, buildFragmentShader(isOes = false)))
        }
    }

    private fun ensurePingFbo(w: Int, h: Int) {
        if (pingFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(pingFbo), 0)
            pingFbo = 0
        }
        if (pingTex != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(pingTex), 0)
            pingTex = 0
        }
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glGenTextures(1, texs, 0)
        pingFbo = fbos[0]
        pingTex = texs[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pingTex)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, pingFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, pingTex, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also {
            GLES30.glShaderSource(it, vsSrc)
            GLES30.glCompileShader(it)
        }
        val fs = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also {
            GLES30.glShaderSource(it, fsSrc)
            GLES30.glCompileShader(it)
        }
        return GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, vs)
            GLES30.glAttachShader(prog, fs)
            GLES30.glLinkProgram(prog)
            GLES30.glDeleteShader(vs)
            GLES30.glDeleteShader(fs)
        }
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        val slotsToRelease = videoSlots.values.toList()
        videoSlots.clear()
        mainHandler.post {
            slotsToRelease.forEach { slot ->
                runCatching {
                    slot.player.clearVideoSurface()
                    slot.player.release()
                }
                PreviewDiagnostics.onVideoDecoderReleased(slot.clipId)
            }
        }
        glHandler.post {
            ensureGlContextForResource()
            slotsToRelease.forEach { slot ->
                runCatching { slot.surface.release() }
                runCatching { slot.surfaceTexture.release() }
                GLES20.glDeleteTextures(1, intArrayOf(slot.oesTexId), 0)
            }
            imageTextures.values.forEach { img ->
                GLES20.glDeleteTextures(1, intArrayOf(img.texId), 0)
            }
            imageTextures.clear()
            if (pingFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(pingFbo), 0)
            if (pingTex != 0) GLES20.glDeleteTextures(1, intArrayOf(pingTex), 0)
            oesHandles?.let { if (it.program != 0) GLES20.glDeleteProgram(it.program) }
            tex2dHandles?.let { if (it.program != 0) GLES20.glDeleteProgram(it.program) }
            destroyWindowSurface()
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && pbufferSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                pbufferSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            glThread.quitSafely()
        }
    }

    companion object {
        private const val DEFAULT_MAX_DECODERS = 3
        private const val MAX_AUTO_RECOVERY_ATTEMPTS = 2
        private const val PLAYBACK_DRIFT_THRESHOLD_MS = 350L
        private const val PLAYBACK_SEEK_COOLDOWN_MS = 600L

        private val IDENTITY_MATRIX = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        private val DEFAULT_PASSTHROUGH_CFG = EffectConfiguration()

        private const val VERTEX_SHADER = """#version 300 es
            in vec4 aPosition;
            in vec2 aTexCoord;
            uniform mat4 uMvpMatrix;
            uniform mat4 uTexMatrix;
            out vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vec4 tc = uTexMatrix * vec4(aTexCoord, 0.0, 1.0);
                vTexCoord = tc.xy;
            }
        """

        private fun buildFragmentShader(isOes: Boolean): String {
            val ext = if (isOes) "#extension GL_OES_EGL_image_external_essl3 : require\n" else ""
            val sampler = if (isOes) "uniform samplerExternalOES uTexture;" else "uniform sampler2D uTexture;"
            return """#version 300 es
                $ext
                precision mediump float;
                $sampler
                in vec2 vTexCoord;
                uniform vec4 uCrop;
                uniform float uBrightness;
                uniform float uContrast;
                uniform float uSaturation;
                uniform float uExposure;
                uniform float uTemperature;
                uniform float uTint;
                uniform vec3 uRgbScale;
                uniform float uBlur;
                uniform float uSharpen;
                uniform float uVignette;
                uniform float uPixelate;
                uniform float uRgbShift;
                uniform float uFlash;
                uniform float uOpacity;
                uniform vec2 uTexelSize;
                uniform int uChromaEnabled;
                uniform vec3 uChromaColor;
                uniform float uChromaTolerance;
                uniform float uChromaSoftness;
                out vec4 fragColor;

                vec4 sampleTex(vec2 uv) {
                    return texture(uTexture, clamp(uv, 0.0, 1.0));
                }

                void main() {
                    if (vTexCoord.x < uCrop.x || vTexCoord.x > uCrop.z || vTexCoord.y < uCrop.y || vTexCoord.y > uCrop.w) {
                        discard;
                    }
                    vec2 uv = vTexCoord;
                    if (uPixelate > 0.01) {
                        float cells = mix(240.0, 28.0, uPixelate);
                        uv = floor(uv * cells) / cells;
                    }

                    vec4 color = sampleTex(uv);
                    if (uRgbShift > 0.01) {
                        float shift = uRgbShift * 0.012;
                        float r = sampleTex(uv + vec2(shift, 0.0)).r;
                        float b = sampleTex(uv - vec2(shift, 0.0)).b;
                        color.rgb = vec3(r, color.g, b);
                    }

                    if (uBlur > 0.01) {
                        vec2 off = uTexelSize * (1.0 + uBlur * 5.0);
                        vec4 sum = color;
                        sum += sampleTex(uv + vec2(off.x, 0.0));
                        sum += sampleTex(uv - vec2(off.x, 0.0));
                        sum += sampleTex(uv + vec2(0.0, off.y));
                        sum += sampleTex(uv - vec2(0.0, off.y));
                        color = sum / 5.0;
                    } else if (uSharpen > 0.01) {
                        vec2 off = uTexelSize;
                        vec3 n = sampleTex(uv + vec2(0.0, off.y)).rgb;
                        vec3 s = sampleTex(uv - vec2(0.0, off.y)).rgb;
                        vec3 e = sampleTex(uv + vec2(off.x, 0.0)).rgb;
                        vec3 w = sampleTex(uv - vec2(off.x, 0.0)).rgb;
                        vec3 sharp = color.rgb * (1.0 + 4.0 * uSharpen) - (n + s + e + w) * uSharpen;
                        color.rgb = clamp(sharp, 0.0, 1.0);
                    }

                    // Exposure & Brightness
                    color.rgb *= pow(2.0, uExposure);
                    color.rgb += vec3(uBrightness);

                    // Contrast
                    float cFactor = 1.0 + uContrast;
                    color.rgb = (color.rgb - 0.5) * cFactor + 0.5;

                    // Temperature & Tint
                    color.r += uTemperature * 0.12;
                    color.b -= uTemperature * 0.12;
                    color.g += uTint * 0.10;

                    // Filter RGB Scale
                    color.rgb *= uRgbScale;

                    // Saturation
                    float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));
                    color.rgb = mix(vec3(luma), color.rgb, 1.0 + uSaturation);

                    // Vignette
                    if (uVignette > 0.01) {
                        float d = distance(uv, vec2(0.5, 0.5));
                        float vig = smoothstep(0.85, 0.25, d * (1.0 + uVignette * 0.5));
                        color.rgb *= mix(1.0, vig, uVignette);
                    }

                    // Flash
                    color.rgb = mix(color.rgb, vec3(1.0), clamp(uFlash, 0.0, 0.85));

                    // Chroma Key
                    float alpha = color.a * uOpacity;
                    if (uChromaEnabled == 1) {
                        float dist = distance(clamp(color.rgb, 0.0, 1.0), uChromaColor);
                        float mask = smoothstep(uChromaTolerance, uChromaTolerance + max(uChromaSoftness, 0.01), dist);
                        alpha *= mask;
                    }

                    fragColor = vec4(clamp(color.rgb, 0.0, 1.0), clamp(alpha, 0.0, 1.0));
                }
            """.trimIndent()
        }
    }
}
