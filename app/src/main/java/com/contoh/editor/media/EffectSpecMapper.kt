package com.contoh.editor.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.domain.ClipMotion
import com.contoh.editor.domain.EffectConfigurationResolver
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.TrackKind
import com.contoh.editor.domain.EffectKind
import com.contoh.editor.domain.SpeedPoint
import com.contoh.editor.domain.TemplateSlot
import com.contoh.editor.domain.VideoTemplate

/** Katalog preset orisinal buatan sendiri (clean-room, tanpa aset/nama CapCut). */
object VisualCatalog {
    data class Item(val key: String, val label: String)

    // Minimal 10 filter warna orisinal
    val filters = listOf(
        Item("original", "Asli"),
        Item("warm_sunset", "Senja"),
        Item("cool_breeze", "Sejuk"),
        Item("mono_classic", "Monokrom"),
        Item("vivid_pop", "Cerah"),
        Item("soft_pastel", "Pastel"),
        Item("cinema_teal", "Sinema Teal"),
        Item("golden_hour", "Emas"),
        Item("noir_high", "Noir Kontras"),
        Item("faded_film", "Film Pudar"),
        Item("emerald", "Zamrud"),
        Item("cyberpunk", "Cyberpunk"),
        Item("vaporwave", "Vaporwave"),
        Item("retro_90s", "Retro 90s"),
        Item("sepia_warm", "Sepia Hangat"),
        Item("dramatic", "Dramatis"),
        Item("hdr_clear", "HDR Tajam"),
        Item("night_city", "Malam Kota"),
        Item("peach_glow", "Peach Lembut"),
        Item("ice_crystal", "Es Kristal"),
    )

    // Minimal 8 efek visual orisinal
    val effects = listOf(
        Item("none", "Tanpa efek"),
        Item("jj_bass_zoom", "JJ Zoom Bass"),
        Item("jj_shake_beat", "JJ Guncang Beat"),
        Item("jj_flash_strobe", "JJ Kilat Strobe"),
        Item("jj_rgb_pulse", "JJ Denyut RGB"),
        Item("jj_bounce_3d", "JJ Pantul 3D"),
        Item("blur", "Buram"),
        Item("glitch", "Geser RGB"),
        Item("vignette", "Vinyet"),
        Item("pixelate", "Retro"),
        Item("edge_glow", "Cahaya"),
        Item("mirror_h", "Cermin"),
        Item("shake", "Guncang"),
        Item("flash_pulse", "Denyut"),
    )

    // Minimal 8 transisi antar klip orisinal
    val transitions = listOf(
        Item("none", "Tanpa"),
        Item("fade", "Pudar"),
        Item("slide_left", "Geser kiri"),
        Item("slide_right", "Geser kanan"),
        Item("zoom_in", "Perbesar"),
        Item("zoom_out", "Perkecil"),
        Item("wipe_left", "Usap kiri"),
        Item("wipe_up", "Usap atas"),
        Item("flash", "Kilat"),
    )

    // Animasi klip: masuk, keluar, kombinasi
    val animIn = listOf(
        Item("none", "Tanpa"),
        Item("fade_in", "Pudar masuk"),
        Item("slide_up_in", "Naik masuk"),
        Item("zoom_in_entry", "Zoom masuk"),
    )
    val animOut = listOf(
        Item("none", "Tanpa"),
        Item("fade_out", "Pudar keluar"),
        Item("slide_down_out", "Turun keluar"),
        Item("zoom_out_exit", "Zoom keluar"),
    )
    val animCombo = listOf(
        Item("none", "Tanpa"),
        Item("pulse_combo", "Denyut"),
        Item("sway_combo", "Ayun"),
        Item("spin_combo", "Putar"),
    )

    // Preset kurva kecepatan buatan sendiri
    val speedCurvePresets: Map<String, List<SpeedPoint>> = mapOf(
        "Rata" to listOf(SpeedPoint(0f, 1f), SpeedPoint(0.25f, 1f), SpeedPoint(0.5f, 1f), SpeedPoint(0.75f, 1f), SpeedPoint(1f, 1f)),
        "Lonjak" to listOf(SpeedPoint(0f, 0.8f), SpeedPoint(0.25f, 2.5f), SpeedPoint(0.5f, 0.5f), SpeedPoint(0.75f, 2.5f), SpeedPoint(1f, 1f)),
        "Pelan Tengah" to listOf(SpeedPoint(0f, 2f), SpeedPoint(0.3f, 0.4f), SpeedPoint(0.5f, 0.3f), SpeedPoint(0.7f, 0.4f), SpeedPoint(1f, 2f)),
        "Cepat Masuk" to listOf(SpeedPoint(0f, 4f), SpeedPoint(0.25f, 1.5f), SpeedPoint(0.5f, 1f), SpeedPoint(0.75f, 1f), SpeedPoint(1f, 1f)),
        "Cepat Keluar" to listOf(SpeedPoint(0f, 1f), SpeedPoint(0.25f, 1f), SpeedPoint(0.5f, 1f), SpeedPoint(0.75f, 2f), SpeedPoint(1f, 4f)),
    )

    data class TextTemplate(
        val key: String,
        val label: String,
        val fontKey: String,
        val sizeSp: Float,
        val colorArgb: Int,
    )

    // Minimal 8 template gaya teks buatan sendiri
    val textTemplates = listOf(
        TextTemplate("judul_tegas", "Judul Tegas", "builtin:sans", 34f, 0xFFFFFFFF.toInt()),
        TextTemplate("subtitel_bersih", "Subtitel", "builtin:sans", 22f, 0xFFFDE68A.toInt()),
        TextTemplate("kutipan_klasik", "Klasik", "builtin:serif", 28f, 0xFFF3F4F6.toInt()),
        TextTemplate("kode_ringkas", "Mono", "builtin:mono", 22f, 0xFF5FD38D.toInt()),
        TextTemplate("sorot_kuning", "Sorot", "builtin:sans", 30f, 0xFFFFD166.toInt()),
        TextTemplate("aksen_merah", "Berani", "builtin:sans", 32f, 0xFFFF5A5F.toInt()),
        TextTemplate("sejuk_biru", "Sejuk", "builtin:serif", 26f, 0xFF64B5F6.toInt()),
        TextTemplate("minimal_gelap", "Gelap", "builtin:sans", 24f, 0xFF111318.toInt()),
    )


    // Template video CapCut-style termasuk 3 Template Jedag Jedug beat-sync
    val videoTemplates = listOf(
        VideoTemplate(
            id = "tpl_jj_bass_128",
            name = "Jedag Jedug Bass 128 BPM",
            description = "Hentakan zoom bass per ketukan dengan transisi kilat ala CapCut.",
            aspectW = 9,
            aspectH = 16,
            slots = listOf(
                TemplateSlot(0, "Intro Beat", 1_400L),
                TemplateSlot(1, "Drop 1", 950L),
                TemplateSlot(2, "Drop 2", 950L),
                TemplateSlot(3, "Drop 3", 950L),
                TemplateSlot(4, "Outro", 1_400L),
            ),
            defaultText = "BASS DROP",
            effectKey = "jj_bass_zoom",
            transitionKey = "flash",
        ),
        VideoTemplate(
            id = "tpl_jj_kilat_4",
            name = "Jedag Jedug Kilat Strobe",
            description = "Potongan cepat 4 klip dengan efek guncang beat & kilat strobe.",
            aspectW = 9,
            aspectH = 16,
            slots = listOf(
                TemplateSlot(0, "Beat 1", 900L),
                TemplateSlot(1, "Beat 2", 900L),
                TemplateSlot(2, "Beat 3", 900L),
                TemplateSlot(3, "Beat 4", 1_200L),
            ),
            defaultText = "VIBES",
            effectKey = "jj_shake_beat",
            transitionKey = "flash",
        ),
        VideoTemplate(
            id = "tpl_jj_pantul_6",
            name = "Jedag Jedug Pantul 3D",
            description = "6 klip cepat dengan pantulan 3D dan transisi geser kiri.",
            aspectW = 9,
            aspectH = 16,
            slots = listOf(
                TemplateSlot(0, "Klip 1", 800L),
                TemplateSlot(1, "Klip 2", 800L),
                TemplateSlot(2, "Klip 3", 800L),
                TemplateSlot(3, "Klip 4", 800L),
                TemplateSlot(4, "Klip 5", 800L),
                TemplateSlot(5, "Klip 6", 1_200L),
            ),
            defaultText = "PARTY MODE",
            effectKey = "jj_bounce_3d",
            transitionKey = "slide_left",
        ),
        VideoTemplate(
            id = "tpl_sorotan_3",
            name = "Sorotan 3 Klip",
            description = "Tiga klip cepat vertikal untuk ringkasan singkat.",
            aspectW = 9,
            aspectH = 16,
            slots = listOf(
                TemplateSlot(0, "Pembuka", 2_000L),
                TemplateSlot(1, "Isi utama", 3_000L),
                TemplateSlot(2, "Penutup", 2_000L),
            ),
            defaultText = "Cerita Hari Ini",
        ),
        VideoTemplate(
            id = "tpl_santai_2",
            name = "Vlog Santai",
            description = "Dua klip panjang dengan rasio 16:9.",
            aspectW = 16,
            aspectH = 9,
            slots = listOf(
                TemplateSlot(0, "Bagian 1", 4_000L),
                TemplateSlot(1, "Bagian 2", 4_000L),
            ),
            defaultText = "Judul Vlog",
        ),
        VideoTemplate(
            id = "tpl_persegi_4",
            name = "Kolase 4 Momen",
            description = "Empat klip 1:1 masing-masing 1,5 detik.",
            aspectW = 1,
            aspectH = 1,
            slots = listOf(
                TemplateSlot(0, "Momen 1", 1_500L),
                TemplateSlot(1, "Momen 2", 1_500L),
                TemplateSlot(2, "Momen 3", 1_500L),
                TemplateSlot(3, "Momen 4", 1_500L),
            ),
        ),
    )

    // Stiker kurasi lengkap (36 pilihan lintas kategori)
    val stickers = listOf(
        Item("⭐", "Bintang"),
        Item("❤️", "Hati"),
        Item("🔥", "Api"),
        Item("✨", "Kilau"),
        Item("🎉", "Pesta"),
        Item("👍", "Jempol"),
        Item("💬", "Pesan"),
        Item("🎵", "Nada"),
        Item("⚡", "Petir JJ"),
        Item("💥", "Ledakan"),
        Item("🎧", "Headset"),
        Item("🎶", "Beat"),
        Item("💃", "Dansa"),
        Item("🕺", "Groove"),
        Item("🪩", "Disko"),
        Item("👑", "Mahkota"),
        Item("💎", "Berlian"),
        Item("🚀", "Roket"),
        Item("💯", "100%"),
        Item("😎", "Keren"),
        Item("🤩", "Takjub"),
        Item("🥳", "Rayakan"),
        Item("😂", "Ngakak"),
        Item("🥹", "Terharu"),
        Item("🫶", "Love"),
        Item("🙌", "Hore"),
        Item("👏", "Tepuk"),
        Item("🎬", "Aksi"),
        Item("📸", "Kamera"),
        Item("🌈", "Pelangi"),
        Item("🌸", "Bunga"),
        Item("🦋", "Kupu"),
        Item("☀️", "Cerah"),
        Item("🌙", "Bulan"),
        Item("➡️", "Panah"),
        Item("📍", "Lokasi"),
    )
}

/**
 * Mengubah ClipEffect menjadi daftar Media3 Effect yang IDENTIK untuk preview (ExoPlayer)
 * dan ekspor (Transformer).
 */
@UnstableApi
object EffectSpecMapper {
    /**
     * @param keyframes keyframe proyek (dipakai untuk gerak per-frame klip utama)
     * @param aspect lebar/tinggi keluaran, supaya rotasi tidak miring
     */
    fun buildVideoEffects(
        clip: Clip,
        clipEffects: List<ClipEffect>,
        keyframes: List<Keyframe> = emptyList(),
        aspect: Float = 9f / 16f,
    ): List<Effect> {
        val out = mutableListOf<Effect>()
        val cfg = EffectConfigurationResolver.resolve(
            clip = clip,
            clipEffects = clipEffects,
            keyframes = keyframes,
            localMs = 0L,
            durationMs = clip.timelineDurationMs,
        )

        // 0. Crop bila klip dipotong
        if (cfg.cropLeft > 0f || cfg.cropTop > 0f || cfg.cropRight < 1f || cfg.cropBottom < 1f) {
            val leftNdc = (cfg.cropLeft * 2f - 1f).coerceIn(-1f, 0.9f)
            val rightNdc = (cfg.cropRight * 2f - 1f).coerceIn(leftNdc + 0.05f, 1f)
            val bottomNdc = (1f - cfg.cropBottom * 2f).coerceIn(-1f, 0.9f)
            val topNdc = (1f - cfg.cropTop * 2f).coerceIn(bottomNdc + 0.05f, 1f)
            out.add(Crop(leftNdc, rightNdc, bottomNdc, topNdc))
        }

        // 1. Adjust + Filter + Color Grading (menggunakan parameter bersama dari EffectConfigurationResolver)
        val totalBright = (cfg.brightness + cfg.exposure * 0.5f).coerceIn(-1f, 1f)
        if (totalBright != 0f) out.add(Brightness(totalBright))
        if (cfg.contrast != 0f) out.add(Contrast(cfg.contrast.coerceIn(-1f, 1f)))
        if (cfg.saturation != 0f) {
            out.add(HslAdjustment.Builder().adjustSaturation(cfg.saturation * 100f).build())
        }

        val rScale = (cfg.redScale * (1f + cfg.temperature * 0.2f)).coerceIn(0.4f, 1.8f)
        val gScale = (cfg.greenScale * (1f + cfg.tint * 0.15f)).coerceIn(0.4f, 1.8f)
        val bScale = (cfg.blueScale * (1f - cfg.temperature * 0.2f)).coerceIn(0.4f, 1.8f)
        if (rScale != 1f || gScale != 1f || bScale != 1f) {
            out.add(
                RgbAdjustment.Builder()
                    .setRedScale(rScale)
                    .setGreenScale(gScale)
                    .setBlueScale(bScale)
                    .build(),
            )
        }

        // 2. Blur / Mirror / FX
        if (cfg.blur > 0.01f) {
            out.add(GaussianBlur(cfg.blur * 12f))
        }
        if (cfg.mirrorH) {
            out.add(ScaleAndRotateTransformation.Builder().setScale(-1f, 1f).build())
        }
        if (cfg.rgbShift > 0.01f) {
            out.add(RgbAdjustment.Builder().setRedScale(1f + 0.35f * cfg.rgbShift).setBlueScale(1f - 0.25f * cfg.rgbShift).build())
        }

        // 3. Chroma Key (GLSL shader buatan sendiri)
        if (cfg.chromaEnabled) {
            out.add(ChromaKeyGlEffect(cfg.chromaColorArgb, cfg.chromaTolerance, cfg.chromaSoftness))
        }

        // 4. Gerak per-frame: keyframe, animasi masuk/keluar/kombinasi, transisi keluar, atau transformasi overlay.
        if (ClipMotion.hasMotion(clip.id, keyframes, clipEffects) ||
            clip.trackKind == TrackKind.OVERLAY ||
            cfg.posX != 0.5f || cfg.posY != 0.5f || cfg.scale != 1f || cfg.rotationDeg != 0f || cfg.opacity != 1f
        ) {
            out.add(MotionTransformation(clip, keyframes, clipEffects, aspect))
            out.add(MotionFade(clip, keyframes, clipEffects))
        }

        return out
    }
}
