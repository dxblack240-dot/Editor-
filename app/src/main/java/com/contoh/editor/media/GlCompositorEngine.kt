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
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.contoh.editor.domain.BlendMode
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EffectConfiguration
import com.contoh.editor.domain.EffectConfigurationResolver
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.AspectFitCalculator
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
 * Merender Video Track 1, Video Track 2, Video Track 3, dan Image Track secara bersamaan
 * ke satu Surface preview dengan dukungan:
 * - Z-order, alpha blending, opacity, posisi, skala, rotasi, crop, PiP, side-by-side
 * - Efek real-time via uniform GLSL (tanpa rebuild player saat slider digeser)
 * - Resolusi adaptif 480p / 720p dan pemakaian ulang decoder hardware
 */
@OptIn(UnstableApi::class)
class GlCompositorEngine(
    private val context: Context,
    private val clock: TimelineClock,
    private val onError: (String) -> Unit = {},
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

    private val renderPending = AtomicBoolean(false)
    private var lastSeekDispatchMs = -1L

    // --- State EGL & GL (hanya diakses di glThread) ---
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var eglConfig: EGLConfig? = null
    private var outputWidth = 720
    private var outputHeight = 1280

    private var oesProgram = 0
    private var tex2dProgram = 0
    private var quadBuffer: FloatBuffer? = null

    // FBO untuk blend mode non-Normal (Multiply, Screen, Overlay, Add)
    private var pingFbo = 0
    private var pingTex = 0

    // Slot decoder video (key = clip.id) & cache tekstur gambar (key = clip.id)
    private val videoSlots = ConcurrentHashMap<String, VideoDecoderSlot>()
    private val imageTextures = ConcurrentHashMap<String, ImageTextureSlot>()

    private class VideoDecoderSlot(
        val clipId: String,
        val signature: String,
        val oesTexId: Int,
        val surfaceTexture: SurfaceTexture,
        val surface: Surface,
        val player: ExoPlayer,
        @Volatile var hasFrame: Boolean = false,
        @Volatile var lastSeekTargetMs: Long = -1L,
        @Volatile var videoWidth: Int = 0,
        @Volatile var videoHeight: Int = 0,
        @Volatile var pixelWidthHeightRatio: Float = 1f,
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
                requestRender()
                val intervalMs = (1000L / renderConfig.fps.coerceIn(15, 60)).coerceAtLeast(16L)
                mainHandler.postDelayed(this, intervalMs)
            }
        }
    }

    fun attachSurface(surface: Surface, width: Int, height: Int) {
        if (released) return
        glHandler.post {
            initEglIfNeeded()
            destroyWindowSurface()
            outputWidth = width.coerceAtLeast(2)
            outputHeight = height.coerceAtLeast(2)
            val cfg = eglConfig ?: return@post
            eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                cfg,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0,
            )
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                initProgramsIfNeeded()
                ensurePingFbo(outputWidth, outputHeight)
                requestRender()
            }
        }
    }

    fun resizeSurface(width: Int, height: Int) {
        if (released) return
        glHandler.post {
            outputWidth = width.coerceAtLeast(2)
            outputHeight = height.coerceAtLeast(2)
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                ensurePingFbo(outputWidth, outputHeight)
            }
            requestRender()
        }
    }

    fun detachSurface() {
        glHandler.post { destroyWindowSurface() }
    }

    /**
     * Memperbarui proyek tanpa membangun ulang decoder bila URI/in/out/speed klip tidak berubah.
     * Perubahan filter, adjust, opacity, posisi, skala, rotasi, dan crop langsung terasa di frame berikutnya.
     */
    fun updateProject(project: Project) {
        if (released) return
        currentProject = project
        renderConfig = RenderConfiguration.forPreview(project)
        clock.totalDurationMs = project.totalDurationMs

        mainHandler.post {
            if (released) return@post
            syncVideoSlotsWithProject(project)
            requestRender()
        }
    }

    fun onPlayStateChanged(playing: Boolean) {
        mainHandler.removeCallbacks(frameLoopRunnable)
        val proj = currentProject ?: return
        val now = clock.currentPositionMs()
        val snap = TimelineEngine.snapshotAt(proj, now)
        snap.videoLayers.forEach { layer ->
            val slot = videoSlots[layer.clip.id] ?: return@forEach
            if (playing) {
                val target = layer.sourceTimeMs(now)
                if (abs(slot.player.currentPosition - target) > 80L) {
                    slot.player.seekTo(target)
                }
                slot.player.setPlaybackSpeed(layer.clip.effectiveSpeed.coerceIn(0.1f, 100f))
                slot.player.play()
            } else {
                slot.player.pause()
            }
        }
        if (playing) {
            mainHandler.post(frameLoopRunnable)
        } else {
            requestRender()
        }
    }

    fun onSeek(timelineMs: Long) {
        if (released) return
        val proj = currentProject ?: return
        val snap = TimelineEngine.snapshotAt(proj, timelineMs)
        snap.videoLayers.forEach { layer ->
            if (layer.clip.isImage) return@forEach
            val slot = videoSlots[layer.clip.id] ?: return@forEach
            val target = layer.sourceTimeMs(timelineMs)
            if (abs(slot.lastSeekTargetMs - target) >= 15L) {
                slot.lastSeekTargetMs = target
                slot.player.seekTo(target)
            }
        }
        lastSeekDispatchMs = timelineMs
        requestRender()
    }

    fun requestRender() {
        if (released) return
        // Frame dropping: jika render sebelumnya belum selesai di GPU, lewati antrean ganda
        if (!renderPending.compareAndSet(false, true)) return
        glHandler.post {
            try {
                renderFrameOnGlThread()
            } finally {
                renderPending.set(false)
            }
        }
    }

    private fun syncVideoSlotsWithProject(project: Project) {
        val activeIds = project.clips.map { it.id }.toSet()

        // Lepas slot yang tidak lagi ada di proyek
        val toRemove = videoSlots.keys.filter { it !in activeIds }
        toRemove.forEach { id ->
            videoSlots.remove(id)?.let { slot ->
                slot.player.release()
                glHandler.post {
                    slot.surface.release()
                    slot.surfaceTexture.release()
                    GLES20.glDeleteTextures(1, intArrayOf(slot.oesTexId), 0)
                }
            }
        }
        val imgRemove = imageTextures.keys.filter { it !in activeIds }
        imgRemove.forEach { id ->
            imageTextures.remove(id)?.let { img ->
                glHandler.post { GLES20.glDeleteTextures(1, intArrayOf(img.texId), 0) }
            }
        }

        // Buat atau pertahankan slot untuk setiap klip video/gambar
        project.clips.forEach { clip ->
            if (clip.isImage) {
                val existingImg = imageTextures[clip.id]
                if (existingImg == null || existingImg.uri != clip.uri) {
                    if (existingImg != null) {
                        glHandler.post { GLES20.glDeleteTextures(1, intArrayOf(existingImg.texId), 0) }
                    }
                    loadImageTextureAsync(clip)
                }
            } else {
                val sig = "${clip.uri}|${clip.sourceInMs}|${clip.sourceOutMs}"
                val existing = videoSlots[clip.id]
                if (existing == null || existing.signature != sig) {
                    if (existing != null) {
                        existing.player.release()
                        glHandler.post {
                            existing.surface.release()
                            existing.surfaceTexture.release()
                            GLES20.glDeleteTextures(1, intArrayOf(existing.oesTexId), 0)
                        }
                    }
                    createVideoSlot(clip, sig)
                }
            }
        }
    }

    private fun createVideoSlot(clip: Clip, signature: String) {
        val player = ExoPlayer.Builder(context)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .apply {
                volume = 0f // Audio dikelola terpusat oleh MultiAudioSyncMixer
                val cfg = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.sourceInMs)
                    .setEndPositionMs(clip.sourceOutMs)
                    .build()
                setMediaItem(MediaItem.Builder().setUri(clip.uri).setClippingConfiguration(cfg).build())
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

                    override fun onPlayerError(error: PlaybackException) {
                        onError("Decoder klip gagal: ${error.errorCodeName}")
                    }
                })
                prepare()
            }

        glHandler.post {
            if (released) {
                mainHandler.post { player.release() }
                return@post
            }
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) initEglIfNeeded()
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT) {
                val targetSurf = if (eglSurface != EGL14.EGL_NO_SURFACE) eglSurface else EGL14.EGL_NO_SURFACE
                if (targetSurf != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglMakeCurrent(eglDisplay, targetSurf, targetSurf, eglContext)
                }
            }
            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val oesTex = texIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(oesTex)
            val surf = Surface(st)
            val slot = VideoDecoderSlot(clip.id, signature, oesTex, st, surf, player)
            st.setOnFrameAvailableListener({
                slot.hasFrame = true
                requestRender()
            }, glHandler)
            videoSlots[clip.id] = slot

            mainHandler.post {
                if (!released) {
                    player.setVideoSurface(surf)
                    val cur = clock.currentPositionMs()
                    val layer = currentProject?.let { TimelineEngine.snapshotAt(it, cur).videoLayers.firstOrNull { l -> l.clip.id == clip.id } }
                    if (layer != null) {
                        player.seekTo(layer.sourceTimeMs(cur))
                        if (clock.isPlaying) player.play()
                    }
                }
            }
        }
    }

    private fun loadImageTextureAsync(clip: Clip) {
        glHandler.post {
            if (released) return@post
            val maxDim = if (renderConfig.lowQualityPreview) 640 else 1080
            val bmp = decodeDownsampledBitmap(clip.uri, maxDim) ?: return@post
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            }
            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val texId = texIds[0]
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
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return
        val project = currentProject ?: return

        val nowMs = clock.currentPositionMs()
        val snapshot = TimelineEngine.snapshotAt(project, nowMs)

        // Sinkronisasi halus decoder aktif selama playback
        if (clock.isPlaying) {
            mainHandler.post {
                if (released) return@post
                syncActiveDecodersDuringPlayback(snapshot.videoLayers, nowMs)
            }
        }

        // Render seluruh layer ke pingFbo jika ada layer non-Normal, atau langsung ke window surface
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

            // Pilih fungsi blend GL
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
                    program = tex2dProgram,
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
                    program = oesProgram,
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
            // Salin hasil FBO ke layar utama (window framebuffer 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, outputWidth, outputHeight)
            GLES20.glDisable(GLES20.GL_BLEND)
            drawLayer(
                program = tex2dProgram,
                isOes = false,
                texId = pingTex,
                texMatrix = IDENTITY_MATRIX,
                cfg = EffectConfiguration(),
                canvasAspect = aspect,
                sourceAspect = aspect,
            )
        }

        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun syncActiveDecodersDuringPlayback(activeLayers: List<ResolvedVideoLayer>, nowMs: Long) {
        val activeIds = activeLayers.map { it.clip.id }.toSet()
        videoSlots.forEach { (id, slot) ->
            if (id !in activeIds && slot.player.isPlaying) {
                slot.player.pause()
            }
        }
        activeLayers.forEach { layer ->
            if (layer.clip.isImage) return@forEach
            val slot = videoSlots[layer.clip.id] ?: return@forEach
            val targetMs = layer.sourceTimeMs(nowMs)
            if (!slot.player.isPlaying) {
                if (abs(slot.player.currentPosition - targetMs) > 60L) {
                    slot.player.seekTo(targetMs)
                }
                slot.player.setPlaybackSpeed(layer.clip.effectiveSpeed.coerceIn(0.1f, 100f))
                slot.player.play()
            } else if (abs(slot.player.currentPosition - targetMs) > 160L) {
                slot.player.seekTo(targetMs)
            }
        }
    }

    private fun drawLayer(
        program: Int,
        isOes: Boolean,
        texId: Int,
        texMatrix: FloatArray,
        cfg: EffectConfiguration,
        canvasAspect: Float,
        sourceAspect: Float,
    ) {
        if (program == 0 || cfg.opacity <= 0.001f) return
        val buf = quadBuffer ?: return

        GLES20.glUseProgram(program)

        val mvp = FloatArray(16)
        Matrix.setIdentityM(mvp, 0)
        val ndcX = (cfg.posX * 2f - 1f)
        val ndcY = (1f - cfg.posY * 2f)
        Matrix.translateM(mvp, 0, ndcX, ndcY, 0f)
        Matrix.scaleM(mvp, 0, 1f / canvasAspect, 1f, 1f)
        Matrix.rotateM(mvp, 0, -cfg.rotationDeg, 0f, 0f, 1f)
        Matrix.scaleM(mvp, 0, canvasAspect, 1f, 1f)
        val fit = AspectFitCalculator.compute(sourceAspect, canvasAspect, cfg.aspectMode)
        val sx = (if (cfg.mirrorH) -cfg.scale else cfg.scale) * fit.scaleX
        val sy = cfg.scale * fit.scaleY
        Matrix.scaleM(mvp, 0, sx, sy, 1f)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMvpMatrix"), 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(
            if (isOes) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES20.GL_TEXTURE_2D,
            texId,
        )
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)

        GLES20.glUniform4f(
            GLES20.glGetUniformLocation(program, "uCrop"),
            cfg.cropLeft, cfg.cropTop, cfg.cropRight, cfg.cropBottom,
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBrightness"), cfg.brightness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), cfg.contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), cfg.saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uExposure"), cfg.exposure)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTemperature"), cfg.temperature)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTint"), cfg.tint)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "uRgbScale"), cfg.redScale, cfg.greenScale, cfg.blueScale)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBlur"), cfg.blur)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSharpen"), cfg.sharpen)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), cfg.vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uPixelate"), cfg.pixelate)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uRgbShift"), cfg.rgbShift)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFlash"), cfg.flashAmount)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uOpacity"), cfg.opacity)
        GLES20.glUniform2f(
            GLES20.glGetUniformLocation(program, "uTexelSize"),
            1f / outputWidth.coerceAtLeast(1),
            1f / outputHeight.coerceAtLeast(1),
        )

        val kr = ((cfg.chromaColorArgb shr 16) and 0xFF) / 255f
        val kg = ((cfg.chromaColorArgb shr 8) and 0xFF) / 255f
        val kb = (cfg.chromaColorArgb and 0xFF) / 255f
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uChromaEnabled"), if (cfg.chromaEnabled) 1 else 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "uChromaColor"), kr, kg, kb)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uChromaTolerance"), cfg.chromaTolerance)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uChromaSoftness"), cfg.chromaSoftness)

        val aPos = GLES20.glGetAttribLocation(program, "aPosition")
        val aTex = GLES20.glGetAttribLocation(program, "aTexCoord")
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, buf)
        buf.position(2)
        GLES20.glEnableVertexAttribArray(aTex)
        GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 16, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aTex)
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
        if (oesProgram == 0) {
            oesProgram = compileProgram(VERTEX_SHADER, buildFragmentShader(isOes = true))
        }
        if (tex2dProgram == 0) {
            tex2dProgram = compileProgram(VERTEX_SHADER, buildFragmentShader(isOes = false))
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
        videoSlots.values.forEach { it.player.release() }
        glHandler.post {
            videoSlots.values.forEach { slot ->
                slot.surface.release()
                slot.surfaceTexture.release()
                GLES20.glDeleteTextures(1, intArrayOf(slot.oesTexId), 0)
            }
            videoSlots.clear()
            imageTextures.values.forEach { img ->
                GLES20.glDeleteTextures(1, intArrayOf(img.texId), 0)
            }
            imageTextures.clear()
            if (pingFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(pingFbo), 0)
            if (pingTex != 0) GLES20.glDeleteTextures(1, intArrayOf(pingTex), 0)
            if (oesProgram != 0) GLES20.glDeleteProgram(oesProgram)
            if (tex2dProgram != 0) GLES20.glDeleteProgram(tex2dProgram)
            destroyWindowSurface()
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
        private val IDENTITY_MATRIX = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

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
