package com.contoh.editor.media

import android.content.Context
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MultipleInputVideoGraph
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.contoh.editor.domain.BlendMode
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.RenderConfiguration

/**
 * Phase 2: Wrapper dan evaluator untuk Media3 [CompositionPlayer] (1.11.1) dengan
 * [MultipleInputVideoGraph.Factory].
 *
 * Catatan arsitektur (sesuai dokumentasi resmi Android Developers):
 * - CompositionPlayer + MultipleInputVideoGraph.Factory mendukung komposisi sekuensial + multi-audio
 *   serta beberapa urutan input dasar.
 * - Untuk tata letak multi-track tumpang-tindih penuh (Video Track 1/2/3 + Image Track, Z-order dinamis,
 *   PiP/Side-by-Side, blend mode, serta pembaruan slider efek real-time tanpa rebuild),
 *   [supportsFullMultiTrackPreview] mengembalikan false sehingga [PreviewController] memakai
 *   mesin kompositor OpenGL ES 3.0 kustom ([GlCompositorEngine]).
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
class CompositionPreviewController(
    private val context: Context,
    private val onIsPlayingChanged: (Boolean) -> Unit = {},
    private val onError: (PlaybackException) -> Unit = {},
) {
    private var player: CompositionPlayer? = null
    private var currentUseMultiInput: Boolean = false
    private var outputSurface: Surface? = null

    fun setOutputSurface(surface: Surface?) {
        outputSurface = surface
        player?.setVideoSurface(surface)
    }

    fun buildOrUpdate(project: Project, resumePositionMs: Long) {
        val hasMultiVideoSequences = project.overlayClips.isNotEmpty()
        val p = ensurePlayer(hasMultiVideoSequences)

        val renderCfg = RenderConfiguration.forPreview(project)
        val mainEdited = project.mainClips.map { c -> toEditedMediaItem(c, project, renderCfg) }
        if (mainEdited.isEmpty()) {
            p.stop()
            return
        }

        val sequences = mutableListOf(EditedMediaItemSequence.withAudioAndVideoFrom(mainEdited))
        // Sequence overlay video/image tambahan bila ada
        if (project.overlayClips.isNotEmpty()) {
            val overlayEdited = project.overlayClips.map { c -> toEditedMediaItem(c, project, renderCfg) }
            sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(overlayEdited))
        }
        // Sequence audio tambahan
        project.audioItems.forEach { a ->
            val clipCfg = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(a.sourceInMs)
                .setEndPositionMs(a.sourceOutMs)
                .build()
            val mi = MediaItem.Builder().setUri(a.uri).setClippingConfiguration(clipCfg).build()
            val editedAudio = EditedMediaItem.Builder(mi)
                .setDurationUs(a.durationMs * 1000L)
                .setRemoveVideo(true)
                .build()
            sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(editedAudio)))
        }

        val composition = Composition.Builder(sequences).build()
        val wasPlaying = p.isPlaying
        p.setComposition(composition)
        p.prepare()
        if (resumePositionMs > 0L) {
            p.seekTo(resumePositionMs)
        }
        if (wasPlaying) p.play()
    }

    private fun ensurePlayer(useMultiInput: Boolean): CompositionPlayer {
        val existing = player
        if (existing != null && currentUseMultiInput == useMultiInput) return existing

        existing?.release()
        currentUseMultiInput = useMultiInput
        val builder = CompositionPlayer.Builder(context)
        if (useMultiInput) {
            builder.setVideoGraphFactory(MultipleInputVideoGraph.Factory())
        }
        return builder.build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    onIsPlayingChanged(isPlaying)
                }

                override fun onPlayerError(error: PlaybackException) {
                    onError(error)
                }
            })
            outputSurface?.let { setVideoSurface(it) }
            player = this
        }
    }

    private fun toEditedMediaItem(clip: Clip, project: Project, renderCfg: RenderConfiguration): EditedMediaItem {
        val miBuilder = MediaItem.Builder().setUri(clip.uri)
        if (clip.isImage) {
            miBuilder.setImageDurationMs(clip.timelineDurationMs)
        } else {
            val clipCfg = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.sourceInMs)
                .setEndPositionMs(clip.sourceOutMs)
                .build()
            miBuilder.setClippingConfiguration(clipCfg)
        }
        val clipEffects = project.effects.filter { it.clipId == clip.id }
        val mapped = EffectSpecMapper.buildVideoEffects(
            clip, clipEffects, project.keyframes, renderCfg.aspectRatio,
        )
        val videoEffects = buildList {
            add(Presentation.createForWidthAndHeight(renderCfg.width, renderCfg.height, Presentation.LAYOUT_SCALE_TO_FIT))
            addAll(mapped)
            if (!clip.isImage && clip.speedCurve.size < 2 && clip.effectiveSpeed != 1.0f) {
                @Suppress("DEPRECATION")
                add(SpeedChangeEffect(clip.effectiveSpeed))
            }
        }
        val builder = EditedMediaItem.Builder(miBuilder.build())
            .setDurationUs(clip.sourceDurationMs.coerceAtLeast(100L) * 1000L)
            .setEffects(Effects(emptyList(), videoEffects))
            .setFrameRate(renderCfg.fps)
        if (!clip.isImage && clip.speedCurve.size >= 2) {
            builder.setSpeed(CurveSpeedProvider(clip))
        }
        return builder.build()
    }

    fun play() { player?.play() }
    fun pause() { player?.pause() }
    fun seekTo(ms: Long) { player?.seekTo(ms.coerceAtLeast(0L)) }
    fun currentPositionMs(): Long = player?.currentPosition ?: 0L
    fun isPlaying(): Boolean = player?.isPlaying == true

    fun release() {
        player?.release()
        player = null
    }

    companion object {
        /**
         * Menentukan apakah proyek bisa dipratinjau penuh hanya dengan CompositionPlayer
         * atau membutuhkan kompositor OpenGL ES 3.0 kustom (untuk overlay tumpang-tindih,
         * PiP, side-by-side, blend mode, dan live slider).
         */
        fun supportsFullMultiTrackPreview(project: Project): Boolean {
            if (project.overlayClips.isNotEmpty()) return false
            if (project.clips.any { it.blendMode != BlendMode.NORMAL }) return false
            return false // Selalu gunakan GlCompositorEngine untuk respons slider real-time tanpa rebuild
        }
    }
}
