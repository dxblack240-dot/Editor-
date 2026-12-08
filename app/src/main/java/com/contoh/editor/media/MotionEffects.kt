package com.contoh.editor.media

import android.graphics.Matrix
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.RgbMatrix
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.domain.ClipMotion
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.MotionState
import com.contoh.editor.domain.SpeedCurve

/**
 * Pembaca gerak per-frame bersama untuk preview dan ekspor.
 * Waktu presentasi Media3 adalah waktu SUMBER klip; dibagi kecepatan efektif agar sama
 * dengan waktu timeline yang dipakai keyframe dan animasi.
 */
@UnstableApi
private class MotionClock(
    private val clip: Clip,
    private val keyframes: List<Keyframe>,
    private val effects: List<ClipEffect>,
) {
    private val speed = clip.effectiveSpeed
    private val duration = clip.timelineDurationMs

    fun at(presentationTimeUs: Long): MotionState {
        val localMs = (presentationTimeUs / 1000f / speed).toLong()
        return ClipMotion.evaluate(clip, keyframes, effects, localMs, duration)
    }
}

/** Posisi, skala, rotasi per-frame. [aspect] = lebar/tinggi keluaran agar rotasi tidak miring. */
@UnstableApi
class MotionTransformation(
    clip: Clip,
    keyframes: List<Keyframe>,
    effects: List<ClipEffect>,
    private val aspect: Float,
) : MatrixTransformation {
    private val clock = MotionClock(clip, keyframes, effects)

    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val m = clock.at(presentationTimeUs)
        val a = aspect.coerceIn(0.2f, 5f)
        return Matrix().apply {
            postScale(a, 1f)
            postRotate(-m.rotationDeg) // searah jarum jam positif, seperti UI
            postScale(1f / a, 1f)
            postScale(m.scale, m.scale)
            postTranslate(m.dx * 2f, -m.dy * 2f) // fraksi bingkai -> NDC (y ke atas)
        }
    }
}

/** Pudar ke hitam per-frame (opasitas keyframe/animasi/transisi). */
@UnstableApi
class MotionFade(
    clip: Clip,
    keyframes: List<Keyframe>,
    effects: List<ClipEffect>,
) : RgbMatrix {
    private val clock = MotionClock(clip, keyframes, effects)

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        val o = clock.at(presentationTimeUs).opacity
        return floatArrayOf(
            o, 0f, 0f, 0f,
            0f, o, 0f, 0f,
            0f, 0f, o, 0f,
            0f, 0f, 0f, 1f,
        )
    }
}

/**
 * Kurva kecepatan sungguhan untuk ekspor: dipecah menjadi segmen berkecepatan tetap
 * (di sumber), kecepatan tiap segmen diambil di titik tengahnya.
 */
@UnstableApi
class CurveSpeedProvider(
    private val clip: Clip,
    private val segments: Int = SEGMENTS,
) : SpeedProvider {
    private val totalUs = clip.durationMs * 1000L
    private val segUs = (totalUs / segments).coerceAtLeast(1L)

    override fun getSpeed(timeUs: Long): Float {
        val idx = (timeUs / segUs).coerceIn(0L, segments - 1L)
        val mid = (idx * segUs + segUs / 2).toFloat() / totalUs.coerceAtLeast(1L)
        return SpeedCurve.speedAt(clip.speedCurve, mid)
    }

    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long {
        val next = (timeUs / segUs + 1) * segUs
        return if (next >= totalUs) androidx.media3.common.C.TIME_UNSET else next
    }

    companion object { const val SEGMENTS = 24 }
}
