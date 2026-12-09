package com.contoh.editor.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.RenderConfiguration
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.TextFontKey
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

sealed interface ExportState {
    data class Running(val percent: Int) : ExportState
    data class Done(val galleryUri: Uri) : ExportState
    data class Failed(val code: String) : ExportState
}

/** Tinggi keluaran (piksel). null = ikuti sumber. */
enum class ExportResolution(val label: String, val height: Int?) {
    Source("Standar", null),
    P720("720p", 720),
    P1080("1080p", 1080),
    P2160("4K (2160p)", 2160),
}

/** AudioProcessor untuk volume + fade-in/fade-out per item audio/klip. */
@UnstableApi
private class GainAudioProcessor(
    private val gain: Float,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val totalDurationMs: Long = 0L,
) : BaseAudioProcessor() {
    private var processedSamples: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        processedSamples = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        var channelIdx = 0
        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()
            val curMs = processedSamples * 1000L / sampleRate
            var fadeFactor = 1f
            if (fadeInMs > 0L && curMs < fadeInMs) {
                fadeFactor *= (curMs.toFloat() / fadeInMs).coerceIn(0f, 1f)
            }
            if (fadeOutMs > 0L && totalDurationMs > 0L && curMs > totalDurationMs - fadeOutMs) {
                val rem = (totalDurationMs - curMs).coerceAtLeast(0L)
                fadeFactor *= (rem.toFloat() / fadeOutMs).coerceIn(0f, 1f)
            }
            val scaled = (sample * gain * fadeFactor).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out.putShort(scaled.toShort())
            channelIdx++
            if (channelIdx >= channels) {
                channelIdx = 0
                processedSamples++
            }
        }
        out.flip()
    }
}

@UnstableApi
class ExportManager(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var transformer: Transformer? = null

    fun start(
        project: Project,
        resolution: ExportResolution,
        fps: Int = 30,
        bitrateKbps: Int? = null,
        hdrEnabled: Boolean = false,
    ): Flow<ExportState> = callbackFlow {
        if (!EncoderCapabilities.hasEnoughSpaceForExport(context)) {
            trySend(ExportState.Failed("Ruang penyimpanan tidak cukup (minimal 100 MB)."))
            close()
            return@callbackFlow
        }

        val out = File(context.cacheDir, "export-${UUID.randomUUID()}.mp4")
        val renderCfg = RenderConfiguration.forExport(project, resolution.height, fps)
        val w = renderCfg.width
        val h = renderCfg.height

        val textOverlays = project.textItems.map { t ->
            val span = SpannableString(t.content).apply {
                setSpan(ForegroundColorSpan(t.colorArgb), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(AbsoluteSizeSpan(t.sizeSp.toInt(), true), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                val userFont = project.userFonts.firstOrNull { it.id == t.fontKey || it.filePath == t.fontKey }
                if (userFont != null && File(userFont.filePath).exists()) {
                    runCatching { Typeface.createFromFile(userFont.filePath) }.getOrNull()?.let { tf ->
                        setSpan(TypefaceSpan(tf), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                } else {
                    val fontEnum = TextFontKey.fromKey(t.fontKey)
                    // `when` HARUS exhaustive: tambah entri baru di TextFontKey => tambah di sini juga.
                    val family = when (fontEnum) {
                        TextFontKey.SANS -> "sans-serif"
                        TextFontKey.BOLD_DISPLAY -> "sans-serif-medium"
                        TextFontKey.SERIF -> "serif"
                        TextFontKey.EDITORIAL_ITALIC -> "serif"
                        TextFontKey.MONO -> "monospace"
                        TextFontKey.CURSIVE -> "cursive"
                        TextFontKey.IMPACT -> "sans-serif-black"
                        TextFontKey.NEON_THIN -> "sans-serif-light"
                        TextFontKey.CONDENSED -> "sans-serif-condensed"
                        TextFontKey.ROUNDED -> "sans-serif-medium"
                    }
                    setSpan(TypefaceSpan(family), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    when (fontEnum) {
                        TextFontKey.BOLD_DISPLAY ->
                            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        TextFontKey.EDITORIAL_ITALIC ->
                            setSpan(StyleSpan(Typeface.ITALIC), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        else -> Unit
                    }
                }
            }
            val ndcX = (t.posX * 2f - 1f).coerceIn(-0.95f, 0.95f)
            val ndcY = (1f - t.posY * 2f).coerceIn(-0.95f, 0.95f)
            val settings = StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(ndcX, ndcY)
                .build()
            TextOverlay.createStaticTextOverlay(span, settings)
        }

        val stickerOverlays = project.stickers.map { s ->
            val span = SpannableString(s.stickerKey).apply {
                setSpan(AbsoluteSizeSpan((36f * s.scale).toInt(), true), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val ndcX = (s.posX * 2f - 1f).coerceIn(-0.95f, 0.95f)
            val ndcY = (1f - s.posY * 2f).coerceIn(-0.95f, 0.95f)
            val settings = StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(ndcX, ndcY)
                .setRotationDegrees(s.rotationDeg)
                .build()
            TextOverlay.createStaticTextOverlay(span, settings)
        }

        val allOverlays = textOverlays + stickerOverlays

        val items = project.mainClips.map { c ->
            val miBuilder = MediaItem.Builder().setUri(c.uri)
            if (c.isImage) {
                miBuilder.setImageDurationMs(c.timelineDurationMs)
            } else {
                val clip = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(c.sourceInMs)
                    .setEndPositionMs(c.sourceOutMs)
                    .build()
                miBuilder.setClippingConfiguration(clip)
            }
            val clipEffects = project.effects.filter { it.clipId == c.id }
            val mappedEffects = EffectSpecMapper.buildVideoEffects(
                c, clipEffects, project.keyframes, w.toFloat() / h.toFloat(),
            )
            val videoEffects = buildList {
                val layoutMode = if (c.aspectMode == com.contoh.editor.domain.ClipAspectMode.FILL) {
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                } else {
                    Presentation.LAYOUT_SCALE_TO_FIT
                }
                add(Presentation.createForWidthAndHeight(w, h, layoutMode))
                addAll(mappedEffects)
                if (!c.isImage && c.speedCurve.size < 2 && c.effectiveSpeed != 1.0f) {
                    @Suppress("DEPRECATION") // kecepatan tetap; kurva memakai SpeedProvider di bawah
                    add(SpeedChangeEffect(c.effectiveSpeed))
                }
                if (allOverlays.isNotEmpty()) {
                    add(OverlayEffect(allOverlays))
                }
            }
            val audioProcessors = buildList {
                if (!c.isImage && c.noiseReductionEnabled) {
                    add(NoiseReductionAudioProcessor(c.noiseThreshold))
                }
                if (!c.isImage && c.volume != 1.0f) {
                    add(GainAudioProcessor(c.volume))
                }
            }
            val fx = Effects(audioProcessors, videoEffects)
            val builder = EditedMediaItem.Builder(miBuilder.build()).setEffects(fx).setFrameRate(fps)
            if (!c.isImage && c.speedCurve.size >= 2) {
                builder.setSpeed(CurveSpeedProvider(c)) // kurva kecepatan nyata (video + audio)
            }
            builder.build()
        }
        if (items.isEmpty()) { trySend(ExportState.Failed("kosong")); close(); return@callbackFlow }

        // Media3 1.9+: tipe track keluaran harus eksplisit
        val sequences = mutableListOf(EditedMediaItemSequence.withAudioAndVideoFrom(items))
        if (project.overlayClips.isNotEmpty()) {
            val overlayItems = project.overlayClips.map { c ->
                val miBuilder = MediaItem.Builder().setUri(c.uri)
                if (c.isImage) {
                    miBuilder.setImageDurationMs(c.timelineDurationMs)
                } else {
                    val clipCfg = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(c.sourceInMs)
                        .setEndPositionMs(c.sourceOutMs)
                        .build()
                    miBuilder.setClippingConfiguration(clipCfg)
                }
                val clipEffects = project.effects.filter { it.clipId == c.id }
                val mappedEffects = EffectSpecMapper.buildVideoEffects(
                    c, clipEffects, project.keyframes, renderCfg.aspectRatio,
                )
                val videoEffects = buildList {
                    val layoutMode = if (c.aspectMode == com.contoh.editor.domain.ClipAspectMode.FILL) {
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                } else {
                    Presentation.LAYOUT_SCALE_TO_FIT
                }
                add(Presentation.createForWidthAndHeight(w, h, layoutMode))
                    addAll(mappedEffects)
                    if (!c.isImage && c.speedCurve.size < 2 && c.effectiveSpeed != 1.0f) {
                        @Suppress("DEPRECATION")
                        add(SpeedChangeEffect(c.effectiveSpeed))
                    }
                }
                val audioProcessors = buildList {
                    if (!c.isImage && c.noiseReductionEnabled) add(NoiseReductionAudioProcessor(c.noiseThreshold))
                    if (!c.isImage && c.volume != 1.0f) add(GainAudioProcessor(c.volume))
                }
                EditedMediaItem.Builder(miBuilder.build())
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .setFrameRate(fps)
                    .build()
            }
            sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(overlayItems))
        }
        project.audioItems.forEach { a ->
            val clip = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(a.sourceInMs)
                .setEndPositionMs(a.sourceOutMs)
                .build()
            val mi = MediaItem.Builder().setUri(a.uri).setClippingConfiguration(clip).build()
            val audioProcessors = if (a.volume != 1.0f || a.fadeInMs > 0L || a.fadeOutMs > 0L) {
                listOf(GainAudioProcessor(a.volume, a.fadeInMs, a.fadeOutMs, a.durationMs))
            } else {
                emptyList()
            }
            val editedAudio = EditedMediaItem.Builder(mi)
                .setEffects(Effects(audioProcessors, emptyList()))
                .setRemoveVideo(true)
                .build()
            sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(editedAudio)))
        }

        val progress = ProgressHolder()
        val poll = object : Runnable {
            override fun run() {
                val t = transformer ?: return
                if (t.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    trySend(ExportState.Running(progress.progress))
                }
                main.postDelayed(this, 300)
            }
        }
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                main.removeCallbacks(poll)
                transformer = null // lepas referensi agar ekspor berikutnya mulai bersih
                Thread {
                    val uri = runCatching { saveToGallery(out) }.getOrNull()
                    out.delete()
                    trySend(if (uri != null) ExportState.Done(uri) else ExportState.Failed("simpan"))
                    close()
                }.apply { name = "export-save"; isDaemon = true }.start()
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                main.removeCallbacks(poll)
                transformer = null
                out.delete()
                trySend(ExportState.Failed(exportException.errorCodeName))
                close()
            }
        }
        main.post {
            val tBuilder = Transformer.Builder(context).addListener(listener)
            if (bitrateKbps != null && bitrateKbps > 0) {
                val encFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder().setBitrate(bitrateKbps * 1000).build(),
                    )
                    .build()
                tBuilder.setEncoderFactory(encFactory)
            }
            transformer?.cancel() // ekspor sebelumnya yang belum dilepas
            val t = tBuilder.build()
            transformer = t
            val hdrMode = if (hdrEnabled) Composition.HDR_MODE_KEEP_HDR else Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
            t.start(Composition.Builder(sequences).setHdrMode(hdrMode).build(), out.absolutePath)
            main.post(poll)
        }
        awaitClose {
            main.post { main.removeCallbacks(poll); transformer?.cancel(); transformer = null }
            out.delete()
        }
    }

    private fun saveToGallery(file: File): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Editor-${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Editor")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("insert gagal")
        resolver.openOutputStream(uri)!!.use { os -> file.inputStream().use { it.copyTo(os) } }
        values.clear(); values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }
}
