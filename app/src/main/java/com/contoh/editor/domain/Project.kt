package com.contoh.editor.domain

import java.util.UUID

enum class TrackKind(val key: String) {
    MAIN("main"),
    OVERLAY("overlay");

    companion object {
        fun fromKey(key: String): TrackKind = entries.firstOrNull { it.key == key } ?: MAIN
    }
}

enum class BlendMode(val key: String, val label: String) {
    NORMAL("normal", "Normal"),
    MULTIPLY("multiply", "Multiply"),
    SCREEN("screen", "Screen"),
    OVERLAY("overlay", "Overlay"),
    ADD("add", "Add");

    companion object {
        fun fromKey(key: String): BlendMode = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class ClipAspectMode(val key: String, val label: String) {
    FIT("fit", "Fit"),
    FILL("fill", "Fill"),
    PIP("pip", "Picture-in-Picture"),
    SIDE_BY_SIDE_LEFT("sbs_left", "Side-by-Side Kiri"),
    SIDE_BY_SIDE_RIGHT("sbs_right", "Side-by-Side Kanan");

    companion object {
        fun fromKey(key: String): ClipAspectMode = entries.firstOrNull { it.key == key } ?: FIT
    }
}

data class SpeedPoint(
    val fraction: Float,
    val speed: Float,
)

enum class EffectKind(val key: String) {
    FILTER("filter"),
    EFFECT("effect"),
    ADJUST("adjust"),
    ANIMATION_IN("animation_in"),
    ANIMATION_OUT("animation_out"),
    ANIMATION_COMBO("animation_combo"),
    TRANSITION_OUT("transition_out"),
    CHROMA_KEY("chroma_key"),
    CUTOUT("cutout"),
    STABILIZE("stabilize"),
    FRAME_BLEND("frame_blend");

    companion object {
        fun fromKey(key: String): EffectKind = entries.firstOrNull { it.key == key } ?: FILTER
    }
}

data class ClipEffect(
    val id: String = UUID.randomUUID().toString(),
    val clipId: String,
    val kind: EffectKind,
    val presetKey: String,
    val intensity: Float = 1.0f,
    val durationMs: Long? = null,
    val params: Map<String, Float> = emptyMap(),
)

data class StickerItem(
    val id: String = UUID.randomUUID().toString(),
    val stickerKey: String,
    val startMs: Long = 0L,
    val durationMs: Long = 3_000L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
)

enum class KeyframeProperty(val key: String, val label: String) {
    POS_X("pos_x", "Posisi X"),
    POS_Y("pos_y", "Posisi Y"),
    SCALE("scale", "Skala"),
    ROTATION("rotation_deg", "Rotasi"),
    OPACITY("opacity", "Opasitas"),
    VOLUME("volume", "Volume");

    companion object {
        fun fromKey(key: String): KeyframeProperty = entries.firstOrNull { it.key == key } ?: SCALE
    }
}

enum class KeyframeEasing(val key: String, val label: String) {
    LINEAR("linear", "Linear"),
    EASE_IN("ease_in", "Ease In"),
    EASE_OUT("ease_out", "Ease Out"),
    EASE_IN_OUT("ease_in_out", "Ease In-Out");

    companion object {
        fun fromKey(key: String): KeyframeEasing = entries.firstOrNull { it.key == key } ?: LINEAR
    }
}

data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val targetId: String,
    val property: KeyframeProperty,
    val timeMs: Long,
    val value: Float,
    val easing: KeyframeEasing = KeyframeEasing.LINEAR,
)

data class UserFont(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val filePath: String,
)

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val sourceDurationMs: Long,
    val sourceInMs: Long = 0,
    val sourceOutMs: Long = sourceDurationMs,
    val displayName: String? = null,
    val isImage: Boolean = false,
    val volume: Float = 1.0f,
    val trackKind: TrackKind = TrackKind.MAIN,
    val timelineStartMs: Long? = null,
    val speed: Float = 1.0f,
    val speedCurve: List<SpeedPoint> = emptyList(),
    val isReversed: Boolean = false,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val noiseReductionEnabled: Boolean = false,
    val noiseThreshold: Float = 0.05f,
    val trackIndex: Int = if (trackKind == TrackKind.MAIN) 0 else 1,
    val zOrder: Int = if (trackKind == TrackKind.MAIN) 0 else 1,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val aspectMode: ClipAspectMode = ClipAspectMode.FIT,
) {
    val durationMs: Long get() = sourceOutMs - sourceInMs

    val effectiveSpeed: Float
        get() = if (speedCurve.size >= 2) {
            SpeedCurve.effectiveSpeed(speedCurve) // integral 1/kecepatan, bukan rata-rata
        } else {
            speed.coerceIn(0.1f, 100f)
        }

    val timelineDurationMs: Long
        get() = (durationMs / effectiveSpeed).toLong().coerceAtLeast(100L)
}

enum class TextFontKey(val key: String, val label: String) {
    SANS("builtin:sans", "Sans Bersih"),
    BOLD_DISPLAY("builtin:bold_display", "Tebal Display"),
    SERIF("builtin:serif", "Serif Klasik"),
    EDITORIAL_ITALIC("builtin:editorial_italic", "Editorial Miring"),
    MONO("builtin:mono", "Mono Kode"),
    CURSIVE("builtin:cursive", "Tulisan Tangan"),
    IMPACT("builtin:impact", "Impact Tebal"),
    NEON_THIN("builtin:neon_thin", "Neon Tipis"),
    CONDENSED("builtin:condensed", "Padat Rapat"),
    ROUNDED("builtin:rounded", "Bulat Halus");

    companion object {
        fun fromKey(key: String): TextFontKey = entries.firstOrNull { it.key == key } ?: SANS
    }
}

enum class TextSource(val key: String) {
    MANUAL("manual"),
    CAPTION("caption");

    companion object {
        fun fromKey(key: String): TextSource = entries.firstOrNull { it.key == key } ?: MANUAL
    }
}

data class TextItem(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val startMs: Long = 0L,
    val durationMs: Long = 3_000L,
    val fontKey: String = TextFontKey.SANS.key,
    val sizeSp: Float = 24f,
    val colorArgb: Int = -1,
    val posX: Float = 0.5f,
    val posY: Float = 0.8f,
    val source: TextSource = TextSource.MANUAL,
    val templateKey: String? = null,
)

enum class AudioSource(val key: String) {
    LOCAL("local"),
    EXTRACTED("extracted"),
    VOICEOVER("voiceover"),
    TTS("tts");

    companion object {
        fun fromKey(key: String): AudioSource = entries.firstOrNull { it.key == key } ?: LOCAL
    }
}

data class AudioItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String? = null,
    val source: AudioSource = AudioSource.LOCAL,
    val startMs: Long = 0L,
    val sourceDurationMs: Long,
    val sourceInMs: Long = 0L,
    val sourceOutMs: Long = sourceDurationMs,
    val volume: Float = 1.0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
) {
    val durationMs: Long get() = sourceOutMs - sourceInMs
}

data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val aspectW: Int = 9,
    val aspectH: Int = 16,
    val clips: List<Clip> = emptyList(),
    val textItems: List<TextItem> = emptyList(),
    val audioItems: List<AudioItem> = emptyList(),
    val effects: List<ClipEffect> = emptyList(),
    val stickers: List<StickerItem> = emptyList(),
    val keyframes: List<Keyframe> = emptyList(),
    val userFonts: List<UserFont> = emptyList(),
    val watermarkEnabled: Boolean = false,
    val lowQualityPreview: Boolean = false,
) {
    val mainClips: List<Clip> get() = clips.filter { it.trackKind == TrackKind.MAIN }
    val overlayClips: List<Clip> get() = clips.filter { it.trackKind == TrackKind.OVERLAY }
    val totalDurationMs: Long
        get() {
            // Durasi proyek ditentukan track utama; overlay boleh melewatinya.
            val mainEnd = mainClips.sumOf { it.timelineDurationMs }
            if (mainEnd > 0L) return mainEnd
            // Tanpa klip utama, pakai ujung overlay agar durasi tidak nol.
            return overlayClips.maxOfOrNull { (it.timelineStartMs ?: 0L) + it.timelineDurationMs } ?: 0L
        }
}

data class ProjectSummary(val id: String, val name: String, val durationMs: Long)

data class TemplateSlot(
    val index: Int,
    val label: String,
    val durationMs: Long,
    val allowImage: Boolean = true,
)

enum class TemplateCategory(val label: String) {
    CINEMATIC("Cinematic"),
    JEDAG_JEDUG("Jedag-Jedug & Beat"),
    SOCIAL("Media Sosial"),
    PHOTOGRAPHY("Photography & Slideshow"),
    GAMING("Gaming"),
    AESTHETIC("Modern & Aesthetic"),
    PROMO("Promo & Bisnis"),
    TYPOGRAPHY("Teks & Typography"),
}

data class VideoTemplate(
    val id: String,
    val name: String,
    val description: String,
    val category: TemplateCategory = TemplateCategory.SOCIAL,
    val aspectW: Int = 9,
    val aspectH: Int = 16,
    val slots: List<TemplateSlot>,
    val defaultText: String? = null,
    val effectKey: String? = null,
    val transitionKey: String? = null,
    val filterKey: String? = null,
    val filterIntensity: Float = 0.85f,
    val animInKey: String? = null,
    val animOutKey: String? = null,
    val animComboKey: String? = null,
    val speed: Float = 1.0f,
    val beatSyncBpm: Int? = null,
    val textFontKey: String = "builtin:sans",
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val accentColorHex: Long = 0xFFF472B6L,
    val isPopular: Boolean = false,
    val isNew: Boolean = false,
)
