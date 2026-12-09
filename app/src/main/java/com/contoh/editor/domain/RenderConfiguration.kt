package com.contoh.editor.domain

/**
 * Konfigurasi efek dan transformasi per-klip pada satu titik waktu tertentu.
 * Dihasilkan oleh [EffectConfigurationResolver] dan dipakai identik oleh Preview (OpenGL ES 3.0)
 * dan Export (Media3 Transformer).
 */
data class EffectConfiguration(
    // Penyesuaian warna dasar (-1..1, kecuali sharpen/blur 0..1)
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val exposure: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val blur: Float = 0f,
    val sharpen: Float = 0f,
    // Skala RGB gabungan (dari filter/grading)
    val redScale: Float = 1f,
    val greenScale: Float = 1f,
    val blueScale: Float = 1f,
    // Efek visual
    val vignette: Float = 0f,
    val pixelate: Float = 0f,
    val rgbShift: Float = 0f,
    val edgeGlow: Float = 0f,
    val mirrorH: Boolean = false,
    val flashAmount: Float = 0f,
    // Chroma key
    val chromaEnabled: Boolean = false,
    val chromaColorArgb: Int = 0xFF00B140.toInt(),
    val chromaTolerance: Float = 0.25f,
    val chromaSoftness: Float = 0.08f,
    // Transformasi & komposisi
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val aspectMode: ClipAspectMode = ClipAspectMode.FIT,
    val zOrder: Int = 0,
    val filterPresetKey: String = "original",
    val filterIntensity: Float = 0f,
)

/**
 * Konfigurasi render keluaran bersama (Preview adaptif 480p/720p vs Export).
 */
data class RenderConfiguration(
    val width: Int,
    val height: Int,
    val fps: Int = 30,
    val isPreview: Boolean = true,
    val lowQualityPreview: Boolean = false,
) {
    val aspectRatio: Float get() = width.toFloat() / height.coerceAtLeast(1).toFloat()

    companion object {
        fun forPreview(project: Project): RenderConfiguration {
            val shortSide = if (project.lowQualityPreview) 480 else 720
            val landscape = project.aspectW >= project.aspectH
            val w = if (landscape) (shortSide * project.aspectW / project.aspectH.coerceAtLeast(1)) / 2 * 2 else shortSide
            val h = if (landscape) shortSide else (shortSide * project.aspectH / project.aspectW.coerceAtLeast(1)) / 2 * 2
            return RenderConfiguration(
                width = w.coerceAtLeast(240),
                height = h.coerceAtLeast(240),
                fps = 30,
                isPreview = true,
                lowQualityPreview = project.lowQualityPreview,
            )
        }

        fun forExport(project: Project, targetShortSide: Int?, fps: Int = 30): RenderConfiguration {
            val shortSide = targetShortSide ?: 1080
            val landscape = project.aspectW >= project.aspectH
            val w = if (landscape) (shortSide * project.aspectW / project.aspectH.coerceAtLeast(1)) / 2 * 2 else shortSide
            val h = if (landscape) shortSide else (shortSide * project.aspectH / project.aspectW.coerceAtLeast(1)) / 2 * 2
            return RenderConfiguration(
                width = w.coerceAtLeast(240),
                height = h.coerceAtLeast(240),
                fps = fps.coerceIn(15, 60),
                isPreview = false,
                lowQualityPreview = false,
            )
        }
    }
}

/**
 * Matriks dukungan fitur Preview vs Export agar fitur yang belum didukung penuh
 * terdokumentasi eksplisit dan tidak dihilangkan secara diam-diam.
 */
object FeatureSupportMatrix {
    enum class SupportStatus { FULL_PARITY, PREVIEW_ENHANCED, PARTIAL_EXPORT }

    data class FeatureEntry(val name: String, val preview: Boolean, val export: Boolean, val status: SupportStatus, val notes: String)

    val entries: List<FeatureEntry> = listOf(
        FeatureEntry("Multi-video track overlap (Track 1/2/3)", true, true, SupportStatus.FULL_PARITY, "Preview via OpenGL ES 3.0; Export via Media3 Composition multi-sequence"),
        FeatureEntry("Image overlay track", true, true, SupportStatus.FULL_PARITY, "Texture 2D di Preview; ImageAssetLoader di Export"),
        FeatureEntry("PiP, Side-by-Side, Z-order, Position, Scale, Rotation, Crop, Opacity", true, true, SupportStatus.FULL_PARITY, "Berbagi EffectConfiguration & Matrix"),
        FeatureEntry("Brightness, Contrast, Saturation, Exposure, Temperature, Tint", true, true, SupportStatus.FULL_PARITY, "GLSL uniform real-time di Preview & Media3 GlEffect di Export"),
        FeatureEntry("20 Filter Preset & Color Grading", true, true, SupportStatus.FULL_PARITY, "Parameter RGB/Contrast/Saturation identik"),
        FeatureEntry("Blur & Sharpen", true, true, SupportStatus.FULL_PARITY, "Kernel konvolusi GLSL di Preview & Export"),
        FeatureEntry("Chroma Key", true, true, SupportStatus.FULL_PARITY, "Shader GLSL ChromaKey identik"),
        FeatureEntry("Keyframe & Animasi & Transisi", true, true, SupportStatus.FULL_PARITY, "Dievaluasi oleh ClipMotion & KeyframeEvaluator"),
        FeatureEntry("Blend Modes (Normal, Multiply, Screen, Overlay, Add)", true, false, SupportStatus.PREVIEW_ENHANCED, "Preview mendukung penuh via GLSL; Export Media3 standar memakai alpha Normal"),
        FeatureEntry("Multiple Audio Tracks + Fade + Gain", true, true, SupportStatus.FULL_PARITY, "MultiAudioSyncMixer di Preview; EditedMediaItemSequence audio di Export"),
    )
}

/**
 * Resolver murni (tanpa Android) yang menghitung [EffectConfiguration] dari [Clip],
 * daftar [ClipEffect], dan [Keyframe] pada waktu lokal klip [localMs].
 */
object EffectConfigurationResolver {
    fun resolve(
        clip: Clip,
        clipEffects: List<ClipEffect>,
        keyframes: List<Keyframe>,
        localMs: Long,
        durationMs: Long,
    ): EffectConfiguration {
        val motion = ClipMotion.evaluate(clip, keyframes, clipEffects, localMs, durationMs)

        // Tata letak khusus berdasarkan aspectMode bila klip masih di posisi default
        var basePosX = (0.5f + motion.dx).coerceIn(0f, 1f)
        var basePosY = (0.5f + motion.dy).coerceIn(0f, 1f)
        var baseScale = motion.scale
        when (clip.aspectMode) {
            ClipAspectMode.PIP -> {
                if (clip.posX == 0.5f && clip.posY == 0.5f && clip.scale == 1.0f) {
                    basePosX = 0.78f
                    basePosY = 0.22f
                    baseScale = 0.34f
                }
            }
            ClipAspectMode.SIDE_BY_SIDE_LEFT -> {
                if (clip.posX == 0.5f && clip.scale == 1.0f) {
                    basePosX = 0.25f
                    baseScale = 0.5f
                }
            }
            ClipAspectMode.SIDE_BY_SIDE_RIGHT -> {
                if (clip.posX == 0.5f && clip.scale == 1.0f) {
                    basePosX = 0.75f
                    baseScale = 0.5f
                }
            }
            ClipAspectMode.FIT, ClipAspectMode.FILL -> Unit
        }

        var brightness = 0f
        var contrast = 0f
        var saturation = 0f
        var exposure = 0f
        var temperature = 0f
        var tint = 0f
        var blur = 0f
        var sharpen = 0f
        var redScale = 1f
        var greenScale = 1f
        var blueScale = 1f

        val adjust = clipEffects.firstOrNull { it.kind == EffectKind.ADJUST }
        if (adjust != null) {
            brightness += adjust.params["brightness"] ?: 0f
            contrast += adjust.params["contrast"] ?: 0f
            saturation += adjust.params["saturation"] ?: 0f
            exposure += adjust.params["exposure"] ?: 0f
            temperature += adjust.params["temperature"] ?: 0f
            tint += adjust.params["tint"] ?: 0f
            blur = (adjust.params["blur"] ?: 0f).coerceIn(0f, 1f)
            sharpen = (adjust.params["sharpen"] ?: 0f).coerceIn(0f, 1f)
        }

        var filterPresetKey = "original"
        var filterIntensity = 0f
        val filter = clipEffects.firstOrNull { it.kind == EffectKind.FILTER }
        if (filter != null && filter.presetKey != "original" && filter.intensity > 0f) {
            val k = filter.intensity.coerceIn(0f, 1f)
            filterPresetKey = filter.presetKey
            filterIntensity = k
            when (filter.presetKey) {
                "warm_sunset" -> { redScale *= 1f + 0.25f * k; blueScale *= 1f - 0.15f * k }
                "cool_breeze" -> { blueScale *= 1f + 0.25f * k; redScale *= 1f - 0.15f * k }
                "mono_classic" -> saturation -= 1f * k
                "vivid_pop" -> { saturation += 0.45f * k; contrast += 0.18f * k }
                "soft_pastel" -> { brightness += 0.12f * k; saturation -= 0.25f * k }
                "cinema_teal" -> { greenScale *= 1f + 0.1f * k; blueScale *= 1f + 0.18f * k; contrast += 0.22f * k }
                "golden_hour" -> { redScale *= 1f + 0.22f * k; greenScale *= 1f + 0.12f * k; blueScale *= 1f - 0.2f * k }
                "noir_high" -> { saturation -= 1f * k; contrast += 0.45f * k }
                "faded_film" -> { brightness += 0.08f * k; contrast -= 0.18f * k }
                "emerald" -> { greenScale *= 1f + 0.25f * k; redScale *= 1f - 0.1f * k }
                "cyberpunk" -> { redScale *= 1f + 0.22f * k; blueScale *= 1f + 0.28f * k; greenScale *= 1f - 0.08f * k; contrast += 0.28f * k }
                "vaporwave" -> { redScale *= 1f + 0.20f * k; blueScale *= 1f + 0.24f * k; saturation += 0.25f * k }
                "retro_90s" -> { redScale *= 1f + 0.14f * k; greenScale *= 1f + 0.08f * k; blueScale *= 1f - 0.16f * k; contrast -= 0.12f * k }
                "sepia_warm" -> { saturation -= 0.55f * k; redScale *= 1f + 0.22f * k; greenScale *= 1f + 0.08f * k; blueScale *= 1f - 0.18f * k }
                "dramatic" -> { contrast += 0.38f * k; saturation -= 0.20f * k }
                "hdr_clear" -> { contrast += 0.26f * k; saturation += 0.32f * k }
                "night_city" -> { brightness -= 0.08f * k; blueScale *= 1f + 0.24f * k; contrast += 0.22f * k }
                "peach_glow" -> { brightness += 0.08f * k; redScale *= 1f + 0.18f * k; greenScale *= 1f + 0.06f * k; blueScale *= 1f - 0.08f * k }
                "ice_crystal" -> { brightness += 0.06f * k; blueScale *= 1f + 0.28f * k; greenScale *= 1f + 0.08f * k; redScale *= 1f - 0.12f * k }
            }
        }

        var vignette = 0f
        var pixelate = 0f
        var rgbShift = 0f
        var edgeGlow = 0f
        var mirrorH = false
        var flashAmount = 0f

        val fx = clipEffects.firstOrNull { it.kind == EffectKind.EFFECT }
        if (fx != null && fx.presetKey != "none" && fx.intensity > 0f) {
            val k = fx.intensity.coerceIn(0f, 1f)
            when (fx.presetKey) {
                "mirror_h" -> mirrorH = true
                "vignette" -> vignette = 0.65f * k
                "blur" -> blur = maxOf(blur, 0.55f * k)
                "pixelate" -> pixelate = 0.6f * k
                "glitch", "jj_rgb_pulse" -> rgbShift = 0.5f * k
                "edge_glow" -> { edgeGlow = 0.5f * k; contrast += 0.2f * k }
                "jj_flash_strobe", "flash_pulse" -> {
                    val phase = (localMs % 468L) / 468f
                    flashAmount = (1f - phase) * (1f - phase) * 0.45f * k
                }
            }
        }

        val chroma = clipEffects.firstOrNull { it.kind == EffectKind.CHROMA_KEY }
        val chromaEnabled = chroma != null
        val chromaColor = (chroma?.params?.get("color") ?: 0xFF00B140.toFloat()).toInt()
        val chromaTolerance = chroma?.params?.get("tolerance") ?: 0.25f
        val chromaSoftness = chroma?.params?.get("softness") ?: 0.08f

        return EffectConfiguration(
            brightness = brightness.coerceIn(-1f, 1f),
            contrast = contrast.coerceIn(-1f, 1f),
            saturation = saturation.coerceIn(-1f, 1f),
            exposure = exposure.coerceIn(-1f, 1f),
            temperature = temperature.coerceIn(-1f, 1f),
            tint = tint.coerceIn(-1f, 1f),
            blur = blur.coerceIn(0f, 1f),
            sharpen = sharpen.coerceIn(0f, 1f),
            redScale = redScale.coerceIn(0.4f, 1.8f),
            greenScale = greenScale.coerceIn(0.4f, 1.8f),
            blueScale = blueScale.coerceIn(0.4f, 1.8f),
            vignette = vignette,
            pixelate = pixelate,
            rgbShift = rgbShift,
            edgeGlow = edgeGlow,
            mirrorH = mirrorH,
            flashAmount = flashAmount,
            chromaEnabled = chromaEnabled,
            chromaColorArgb = chromaColor,
            chromaTolerance = chromaTolerance,
            chromaSoftness = chromaSoftness,
            posX = basePosX,
            posY = basePosY,
            scale = baseScale,
            rotationDeg = motion.rotationDeg,
            opacity = motion.opacity,
            cropLeft = clip.cropLeft.coerceIn(0f, 0.9f),
            cropTop = clip.cropTop.coerceIn(0f, 0.9f),
            cropRight = clip.cropRight.coerceIn(0.1f, 1f),
            cropBottom = clip.cropBottom.coerceIn(0.1f, 1f),
            blendMode = clip.blendMode,
            aspectMode = clip.aspectMode,
            zOrder = clip.zOrder,
            filterPresetKey = filterPresetKey,
            filterIntensity = filterIntensity,
        )
    }
}

/**
 * Menghitung skala (fitScaleX, fitScaleY) dalam ruang NDC [-1..1] agar frame sumber
 * berasio [sourceAspect] tampil utuh (ContentScale.Fit) atau penuh (ContentScale.Crop/FILL)
 * di dalam kanvas berasio [canvasAspect] tanpa distorsi atau terpotong tidak sengaja.
 */
object AspectFitCalculator {
    data class FitScale(val scaleX: Float, val scaleY: Float)

    fun compute(
        sourceAspect: Float,
        canvasAspect: Float,
        aspectMode: ClipAspectMode,
    ): FitScale {
        val src = sourceAspect.coerceIn(0.1f, 10f)
        val dst = canvasAspect.coerceIn(0.1f, 10f)
        val fitX: Float
        val fitY: Float
        if (src > dst) {
            // Sumber lebih lebar daripada kanvas -> letterbox atas/bawah
            fitX = 1f
            fitY = (dst / src).coerceIn(0.05f, 1f)
        } else {
            // Sumber lebih tinggi daripada kanvas -> pillarbox kiri/kanan
            fitX = (src / dst).coerceIn(0.05f, 1f)
            fitY = 1f
        }
        return if (aspectMode == ClipAspectMode.FILL) {
            val boost = maxOf(1f / fitX, 1f / fitY)
            FitScale(fitX * boost, fitY * boost)
        } else {
            FitScale(fitX, fitY)
        }
    }
}
