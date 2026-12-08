package com.contoh.editor.domain

import kotlin.math.roundToLong

/**
 * Resolusi satu segmen video/gambar di timeline master.
 * Dipakai bersama oleh Preview (GlCompositorEngine / CompositionPlayer) dan Export (ExportManager).
 */
data class ResolvedVideoLayer(
    val clip: Clip,
    val trackIndex: Int,
    val zOrder: Int,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val transitionOutDurationMs: Long = 0L,
    val transitionOutPreset: String? = null,
) {
    val timelineDurationMs: Long get() = (timelineEndMs - timelineStartMs).coerceAtLeast(1L)

    fun isActiveAt(globalMs: Long): Boolean = globalMs >= timelineStartMs && globalMs < timelineEndMs

    /** Konversi waktu timeline global -> waktu lokal klip (0..timelineDurationMs). */
    fun localTimelineMs(globalMs: Long): Long = (globalMs - timelineStartMs).coerceIn(0L, timelineDurationMs)

    /**
     * Konversi waktu timeline global -> posisi sumber (ms) di dalam media asli
     * [clip.sourceInMs .. clip.sourceOutMs], memperhitungkan speed, speedCurve, dan isReversed.
     */
    fun sourceTimeMs(globalMs: Long): Long {
        if (clip.isImage) return 0L
        val localMs = localTimelineMs(globalMs)
        val rawOffset = if (clip.speedCurve.size >= 2) {
            val frac = SpeedCurve.sourceFractionAt(clip.speedCurve, clip.durationMs, localMs)
            (frac * clip.durationMs).roundToLong()
        } else {
            (localMs * clip.effectiveSpeed).roundToLong()
        }.coerceIn(0L, clip.durationMs)
        return if (clip.isReversed) {
            (clip.sourceOutMs - rawOffset).coerceIn(clip.sourceInMs, clip.sourceOutMs)
        } else {
            (clip.sourceInMs + rawOffset).coerceIn(clip.sourceInMs, clip.sourceOutMs)
        }
    }

    /** Progres transisi keluar 0..1 (0 = belum masuk transisi, >0..1 = sedang transisi keluar). */
    fun transitionOutProgress(globalMs: Long): Float {
        if (transitionOutPreset == null || transitionOutPreset == "none" || transitionOutDurationMs <= 0L) return 0f
        val d = transitionOutDurationMs.coerceIn(50L, timelineDurationMs)
        val start = timelineEndMs - d
        if (globalMs <= start) return 0f
        return ((globalMs - start).toFloat() / d).coerceIn(0f, 1f)
    }
}

/**
 * Resolusi satu segmen audio di timeline master (baik dari klip video yang tidak di-mute maupun AudioItem).
 */
data class ResolvedAudioLayer(
    val id: String,
    val uri: String,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val baseVolume: Float,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val speed: Float = 1.0f,
    val isFromVideoClip: Boolean = false,
) {
    val timelineDurationMs: Long get() = (timelineEndMs - timelineStartMs).coerceAtLeast(1L)

    fun isActiveAt(globalMs: Long): Boolean = globalMs >= timelineStartMs && globalMs < timelineEndMs

    fun sourceTimeMs(globalMs: Long): Long {
        val localMs = (globalMs - timelineStartMs).coerceIn(0L, timelineDurationMs)
        return (sourceInMs + (localMs * speed).roundToLong()).coerceIn(sourceInMs, sourceOutMs)
    }

    fun effectiveVolumeAt(globalMs: Long): Float {
        if (!isActiveAt(globalMs)) return 0f
        val localMs = globalMs - timelineStartMs
        var fade = 1f
        if (fadeInMs > 0L && localMs < fadeInMs) {
            fade *= (localMs.toFloat() / fadeInMs).coerceIn(0f, 1f)
        }
        if (fadeOutMs > 0L && localMs > timelineDurationMs - fadeOutMs) {
            val rem = (timelineDurationMs - localMs).coerceAtLeast(0L)
            fade *= (rem.toFloat() / fadeOutMs).coerceIn(0f, 1f)
        }
        return (baseVolume * fade).coerceIn(0f, 2.0f)
    }
}

/**
 * Snapshot seluruh elemen yang aktif pada satu timestamp timeline tertentu.
 * Layer video/gambar sudah terurut naik menurut zOrder (bawah ke atas).
 */
data class ActiveTimelineSnapshot(
    val timelineMs: Long,
    val videoLayers: List<ResolvedVideoLayer>,
    val audioLayers: List<ResolvedAudioLayer>,
    val activeTexts: List<TextItem>,
    val activeStickers: List<StickerItem>,
)

/**
 * Mesin timeline terpadu untuk Preview & Export.
 * Memetakan Project menjadi segmen berurutan (main) + segmen tumpang-tindih (overlay/video track 2/3/image) + audio.
 */
object TimelineEngine {
    fun resolveVideoLayers(project: Project): List<ResolvedVideoLayer> {
        val out = mutableListOf<ResolvedVideoLayer>()
        var mainCursor = 0L
        project.mainClips.forEachIndexed { idx, clip ->
            val start = mainCursor
            val dur = clip.timelineDurationMs
            val transFx = project.effects.firstOrNull {
                it.clipId == clip.id && it.kind == EffectKind.TRANSITION_OUT && it.presetKey != "none"
            }
            out.add(
                ResolvedVideoLayer(
                    clip = clip,
                    trackIndex = 0,
                    zOrder = clip.zOrder.coerceAtLeast(0),
                    timelineStartMs = start,
                    timelineEndMs = start + dur,
                    transitionOutDurationMs = transFx?.durationMs ?: ClipMotion.DEFAULT_ANIM_MS,
                    transitionOutPreset = transFx?.presetKey,
                ),
            )
            mainCursor += dur
        }

        // Overlay & multi-video track (trackIndex >= 1), diurutkan naik berdasarkan trackIndex lalu zOrder.
        project.overlayClips.forEachIndexed { idx, clip ->
            val start = (clip.timelineStartMs ?: 0L).coerceAtLeast(0L)
            val dur = clip.timelineDurationMs
            val transFx = project.effects.firstOrNull {
                it.clipId == clip.id && it.kind == EffectKind.TRANSITION_OUT && it.presetKey != "none"
            }
            val effectiveTrack = if (clip.trackIndex <= 0) 1 else clip.trackIndex
            val effectiveZ = if (clip.zOrder <= 0) effectiveTrack * 100 + idx else clip.zOrder
            out.add(
                ResolvedVideoLayer(
                    clip = clip,
                    trackIndex = effectiveTrack,
                    zOrder = effectiveZ,
                    timelineStartMs = start,
                    timelineEndMs = start + dur,
                    transitionOutDurationMs = transFx?.durationMs ?: ClipMotion.DEFAULT_ANIM_MS,
                    transitionOutPreset = transFx?.presetKey,
                ),
            )
        }
        return out.sortedWith(compareBy<ResolvedVideoLayer> { it.zOrder }.thenBy { it.trackIndex }.thenBy { it.timelineStartMs })
    }

    fun resolveAudioLayers(project: Project): List<ResolvedAudioLayer> {
        val out = mutableListOf<ResolvedAudioLayer>()
        // Audio dari klip video utama & overlay (jika bukan gambar dan volume > 0)
        resolveVideoLayers(project).forEach { vl ->
            val c = vl.clip
            if (!c.isImage && c.volume > 0.001f) {
                out.add(
                    ResolvedAudioLayer(
                        id = "clip-audio-${c.id}",
                        uri = c.uri,
                        timelineStartMs = vl.timelineStartMs,
                        timelineEndMs = vl.timelineEndMs,
                        sourceInMs = c.sourceInMs,
                        sourceOutMs = c.sourceOutMs,
                        baseVolume = c.volume,
                        speed = c.effectiveSpeed,
                        isFromVideoClip = true,
                    ),
                )
            }
        }
        // Track audio tambahan (Musik, Voiceover, TTS, Ekstrak)
        project.audioItems.forEach { a ->
            val start = a.startMs.coerceAtLeast(0L)
            val dur = a.durationMs.coerceAtLeast(100L)
            out.add(
                ResolvedAudioLayer(
                    id = a.id,
                    uri = a.uri,
                    timelineStartMs = start,
                    timelineEndMs = start + dur,
                    sourceInMs = a.sourceInMs,
                    sourceOutMs = a.sourceOutMs,
                    baseVolume = a.volume,
                    fadeInMs = a.fadeInMs,
                    fadeOutMs = a.fadeOutMs,
                    speed = 1.0f,
                    isFromVideoClip = false,
                ),
            )
        }
        return out
    }

    fun snapshotAt(project: Project, timelineMs: Long): ActiveTimelineSnapshot {
        val t = timelineMs.coerceAtLeast(0L)
        val videos = resolveVideoLayers(project).filter { it.isActiveAt(t) }
        val audios = resolveAudioLayers(project).filter { it.isActiveAt(t) }
        val texts = project.textItems.filter { t >= it.startMs && t < it.startMs + it.durationMs }
        val stickers = project.stickers.filter { t >= it.startMs && t < it.startMs + it.durationMs }
        return ActiveTimelineSnapshot(t, videos, audios, texts, stickers)
    }

    fun totalDurationMs(project: Project): Long = project.totalDurationMs
}

/**
 * Jam timeline terpadu (thread-safe via volatile/synchronized) untuk menyinkronkan
 * seluruh decoder video, kompositor OpenGL, mixer audio, dan playhead UI.
 */
class TimelineClock(initialPositionMs: Long = 0L) {
    @Volatile
    var positionMs: Long = initialPositionMs.coerceAtLeast(0L)
        private set

    @Volatile
    var isPlaying: Boolean = false
        private set

    @Volatile
    var totalDurationMs: Long = 0L

    private var anchorSystemNs: Long = 0L
    private var anchorTimelineMs: Long = initialPositionMs

    @Synchronized
    fun play() {
        if (isPlaying) return
        anchorTimelineMs = positionMs
        anchorSystemNs = System.nanoTime()
        isPlaying = true
    }

    @Synchronized
    fun pause() {
        if (!isPlaying) return
        positionMs = currentPositionMs()
        isPlaying = false
    }

    @Synchronized
    fun seekTo(ms: Long) {
        val clamped = ms.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
        positionMs = clamped
        anchorTimelineMs = clamped
        anchorSystemNs = System.nanoTime()
    }

    @Synchronized
    fun currentPositionMs(): Long {
        if (!isPlaying) return positionMs
        val elapsedMs = (System.nanoTime() - anchorSystemNs) / 1_000_000L
        val next = anchorTimelineMs + elapsedMs
        if (totalDurationMs > 0L && next >= totalDurationMs) {
            positionMs = totalDurationMs
            isPlaying = false
            return totalDurationMs
        }
        positionMs = next
        return next
    }
}
