package com.contoh.editor.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.domain.ClipMotion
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
        Item("cinema_teal", "Sinema"),
        Item("golden_hour", "Emas"),
        Item("noir_high", "Kontras"),
        Item("faded_film", "Film"),
        Item("emerald", "Zamrud"),
    )

    // Minimal 8 efek visual orisinal
    val effects = listOf(
        Item("none", "Tanpa efek"),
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


    // 3 template contoh buatan sendiri untuk mesin template berslot
    val videoTemplates = listOf(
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

    // Stiker vektor/emoji orisinal
    val stickers = listOf(
        Item("⭐", "Bintang"),
        Item("❤️", "Hati"),
        Item("🔥", "Api"),
        Item("✨", "Kilau"),
        Item("🎉", "Pesta"),
        Item("👍", "Jempol"),
        Item("💬", "Pesan"),
        Item("🎵", "Nada"),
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

        // 1. Adjust warna (kecerahan, kontras, saturasi, eksposur, suhu, ketajaman)
        val adjust = clipEffects.firstOrNull { it.kind == EffectKind.ADJUST }
        if (adjust != null) {
            val brightness = adjust.params["brightness"] ?: 0f // -1..1
            val contrast = adjust.params["contrast"] ?: 0f     // -1..1
            val saturation = adjust.params["saturation"] ?: 0f // -1..1
            val exposure = adjust.params["exposure"] ?: 0f     // -1..1
            val temp = adjust.params["temperature"] ?: 0f      // -1..1

            val totalBright = (brightness + exposure * 0.5f).coerceIn(-1f, 1f)
            if (totalBright != 0f) out.add(Brightness(totalBright))
            if (contrast != 0f) out.add(Contrast(contrast.coerceIn(-1f, 1f)))
            if (saturation != 0f) {
                out.add(HslAdjustment.Builder().adjustSaturation(saturation * 100f).build())
            }
            if (temp != 0f) {
                val r = (1f + temp * 0.2f).coerceIn(0.6f, 1.4f)
                val b = (1f - temp * 0.2f).coerceIn(0.6f, 1.4f)
                out.add(RgbAdjustment.Builder().setRedScale(r).setBlueScale(b).build())
            }
        }

        // 2. Filter warna orisinal
        val filter = clipEffects.firstOrNull { it.kind == EffectKind.FILTER }
        if (filter != null && filter.presetKey != "original" && filter.intensity > 0f) {
            val k = filter.intensity.coerceIn(0f, 1f)
            when (filter.presetKey) {
                "warm_sunset" -> out.add(RgbAdjustment.Builder().setRedScale(1f + 0.25f * k).setBlueScale(1f - 0.15f * k).build())
                "cool_breeze" -> out.add(RgbAdjustment.Builder().setBlueScale(1f + 0.25f * k).setRedScale(1f - 0.15f * k).build())
                "mono_classic" -> out.add(HslAdjustment.Builder().adjustSaturation(-100f * k).build())
                "vivid_pop" -> {
                    out.add(HslAdjustment.Builder().adjustSaturation(45f * k).build())
                    out.add(Contrast(0.18f * k))
                }
                "soft_pastel" -> {
                    out.add(Brightness(0.12f * k))
                    out.add(HslAdjustment.Builder().adjustSaturation(-25f * k).build())
                }
                "cinema_teal" -> {
                    out.add(RgbAdjustment.Builder().setGreenScale(1f + 0.1f * k).setBlueScale(1f + 0.18f * k).build())
                    out.add(Contrast(0.22f * k))
                }
                "golden_hour" -> {
                    out.add(RgbAdjustment.Builder().setRedScale(1f + 0.22f * k).setGreenScale(1f + 0.12f * k).setBlueScale(1f - 0.2f * k).build())
                }
                "noir_high" -> {
                    out.add(HslAdjustment.Builder().adjustSaturation(-100f * k).build())
                    out.add(Contrast(0.45f * k))
                }
                "faded_film" -> {
                    out.add(Brightness(0.08f * k))
                    out.add(Contrast(-0.18f * k))
                }
                "emerald" -> {
                    out.add(RgbAdjustment.Builder().setGreenScale(1f + 0.25f * k).setRedScale(1f - 0.1f * k).build())
                }
            }
        }

        // 3. Efek visual ringan (aman untuk GPU HP menengah)
        val fx = clipEffects.firstOrNull { it.kind == EffectKind.EFFECT }
        if (fx != null && fx.presetKey != "none" && fx.intensity > 0f) {
            val k = fx.intensity.coerceIn(0f, 1f)
            when (fx.presetKey) {
                "mirror_h" -> out.add(ScaleAndRotateTransformation.Builder().setScale(-1f, 1f).build())
                "vignette" -> out.add(Contrast(0.25f * k))
                "glitch" -> out.add(RgbAdjustment.Builder().setRedScale(1f + 0.35f * k).setBlueScale(1f - 0.25f * k).build())
                "flash_pulse" -> out.add(Brightness(0.28f * k))
                "edge_glow" -> out.add(Contrast(0.35f * k))
                "blur", "pixelate", "shake" -> {
                    // Versi ringan di Media3 effect: penyesuaian lembut; shader GLSL penuh opsional untuk fase lanjutan.
                    out.add(Contrast(-0.1f * k))
                }
            }
        }


        // 4. Chroma Key (GLSL shader buatan sendiri)
        val chroma = clipEffects.firstOrNull { it.kind == EffectKind.CHROMA_KEY }
        if (chroma != null) {
            val color = (chroma.params["color"] ?: 0xFF00B140.toFloat()).toInt()
            val tol = chroma.params["tolerance"] ?: 0.25f
            val soft = chroma.params["softness"] ?: 0.08f
            out.add(ChromaKeyGlEffect(color, tol, soft))
        }

        // 5. Gerak per-frame: keyframe, animasi masuk/keluar/kombinasi, transisi keluar.
        //    Hanya klip utama; klip overlay digerakkan lewat gestur preview.
        if (clip.trackKind == TrackKind.MAIN && ClipMotion.hasMotion(clip.id, keyframes, clipEffects)) {
            out.add(MotionTransformation(clip, keyframes, clipEffects, aspect))
            out.add(MotionFade(clip, keyframes, clipEffects))
        }

        return out
    }
}
