package com.contoh.editor.domain

import kotlin.math.PI
import kotlin.math.sin

/** Hasil evaluasi gerak satu klip pada satu waktu. dx/dy = geser dalam fraksi lebar/tinggi bingkai. */
data class MotionState(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
) {
    val isIdentity: Boolean
        get() = dx == 0f && dy == 0f && scale == 1f && rotationDeg == 0f && opacity == 1f
}

/**
 * Menggabungkan keyframe + animasi (masuk/keluar/kombinasi) + transisi keluar menjadi satu
 * [MotionState]. Murni Kotlin supaya bisa diuji tanpa perangkat dan dipakai sama persis
 * oleh preview dan ekspor.
 */
object ClipMotion {
    const val DEFAULT_ANIM_MS = 500L
    private const val SLIDE = 0.3f
    private const val ZOOM = 0.6f

    /** Apakah klip ini punya sesuatu yang bergerak (supaya efek GPU tidak dipasang sia-sia). */
    fun hasMotion(clipId: String, keyframes: List<Keyframe>, effects: List<ClipEffect>): Boolean =
        keyframes.any { it.targetId == clipId && it.property != KeyframeProperty.VOLUME } ||
            effects.any { it.clipId == clipId && it.isMotionKind() && it.presetKey != "none" }

    private fun ClipEffect.isMotionKind(): Boolean =
        kind == EffectKind.ANIMATION_IN || kind == EffectKind.ANIMATION_OUT ||
            kind == EffectKind.ANIMATION_COMBO || kind == EffectKind.TRANSITION_OUT

    /**
     * @param localMs waktu pada timeline klip (0..[durationMs]), sudah memperhitungkan kecepatan
     * @param durationMs durasi klip di timeline
     */
    fun evaluate(
        clip: Clip,
        keyframes: List<Keyframe>,
        effects: List<ClipEffect>,
        localMs: Long,
        durationMs: Long,
    ): MotionState {
        val t = localMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        fun kf(p: KeyframeProperty, default: Float) =
            KeyframeEvaluator.evaluate(keyframes, clip.id, p, t, default)

        // Keyframe menimpa nilai dasar klip.
        var dx = kf(KeyframeProperty.POS_X, clip.posX) - 0.5f
        var dy = kf(KeyframeProperty.POS_Y, clip.posY) - 0.5f
        var scale = kf(KeyframeProperty.SCALE, clip.scale)
        var rot = kf(KeyframeProperty.ROTATION, clip.rotationDeg)
        var opacity = kf(KeyframeProperty.OPACITY, clip.opacity)

        for (e in effects) {
            if (e.clipId != clip.id || e.presetKey == "none") continue
            val d = (e.durationMs ?: DEFAULT_ANIM_MS).coerceIn(50L, durationMs.coerceAtLeast(50L))
            when (e.kind) {
                EffectKind.ANIMATION_IN -> {
                    if (t < d) {
                        val k = ease(t.toFloat() / d) // 0 -> 1
                        when (e.presetKey) {
                            "fade_in" -> opacity *= k
                            "slide_up_in" -> { dy += SLIDE * (1f - k); opacity *= k }
                            "zoom_in_entry" -> { scale *= ZOOM + (1f - ZOOM) * k; opacity *= k }
                        }
                    }
                }
                EffectKind.ANIMATION_OUT, EffectKind.TRANSITION_OUT -> {
                    val start = durationMs - d
                    if (t > start) {
                        val k = ease((t - start).toFloat() / d) // 0 -> 1 menuju akhir
                        applyExit(e.presetKey, k)?.let { x ->
                            dx += x.dx; dy += x.dy; scale *= x.scale; opacity *= x.opacity
                        }
                    }
                }
                EffectKind.ANIMATION_COMBO -> {
                    val sec = t / 1000f
                    when (e.presetKey) {
                        "pulse_combo" -> scale *= 1f + 0.06f * sin(2f * PI.toFloat() * sec)
                        "sway_combo" -> rot += 3f * sin(2f * PI.toFloat() * sec / 1.5f)
                        "spin_combo" -> rot += 360f * (t % 3000L) / 3000f
                    }
                }
                else -> Unit
            }
        }
        return MotionState(dx, dy, scale.coerceAtLeast(0.01f), rot, opacity.coerceIn(0f, 1f))
    }

    private fun applyExit(key: String, k: Float): MotionState? = when (key) {
        "fade_out", "fade", "flash" -> MotionState(opacity = 1f - k)
        "slide_down_out" -> MotionState(dy = SLIDE * k, opacity = 1f - k)
        "slide_left" -> MotionState(dx = -k, opacity = 1f - k * 0.5f)
        "slide_right" -> MotionState(dx = k, opacity = 1f - k * 0.5f)
        "wipe_left" -> MotionState(dx = -k)
        "wipe_up" -> MotionState(dy = -k)
        "zoom_out_exit", "zoom_out" -> MotionState(scale = 1f - (1f - ZOOM) * k, opacity = 1f - k)
        "zoom_in" -> MotionState(scale = 1f + 0.5f * k, opacity = 1f - k)
        else -> null
    }

    private fun ease(x: Float): Float = KeyframeEvaluator.applyEasing(x, KeyframeEasing.EASE_IN_OUT)
}
