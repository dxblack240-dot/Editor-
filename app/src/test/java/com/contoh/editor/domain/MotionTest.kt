package com.contoh.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    private val clip = Clip(id = "c1", uri = "content://x", sourceDurationMs = 10_000)

    @Test fun kurvaDatarSamaDenganKecepatanTetap() {
        val pts = listOf(SpeedPoint(0f, 2f), SpeedPoint(1f, 2f))
        assertEquals(2f, SpeedCurve.effectiveSpeed(pts), 0.001f)
    }

    @Test fun kurvaLinearMemakaiIntegralBukanRataRata() {
        // 1x -> 4x linear: durasi timeline sebanding ln(4)/3, jadi kecepatan efektif ~2,164x (bukan 2,5x)
        val pts = listOf(SpeedPoint(0f, 1f), SpeedPoint(1f, 4f))
        assertEquals(2.164f, SpeedCurve.effectiveSpeed(pts), 0.01f)
    }

    @Test fun durasiTimelineMengikutiKurva() {
        val c = clip.copy(speedCurve = listOf(SpeedPoint(0f, 2f), SpeedPoint(1f, 2f)))
        assertEquals(5_000L, c.timelineDurationMs)
    }

    @Test fun fraksiSumberPadaWaktuTimeline() {
        val pts = listOf(SpeedPoint(0f, 2f), SpeedPoint(1f, 2f))
        assertEquals(0.5f, SpeedCurve.sourceFractionAt(pts, 10_000, 2_500), 0.01f)
        assertEquals(1f, SpeedCurve.sourceFractionAt(pts, 10_000, 99_000), 0.001f)
    }

    @Test fun tanpaKeyframeDanAnimasiTidakAdaGerak() {
        assertFalse(ClipMotion.hasMotion("c1", emptyList(), emptyList()))
        assertTrue(ClipMotion.evaluate(clip, emptyList(), emptyList(), 1_000, 5_000).isIdentity)
    }

    @Test fun keyframeSkalaDiinterpolasi() {
        val kfs = listOf(
            Keyframe(targetId = "c1", property = KeyframeProperty.SCALE, timeMs = 0, value = 1f),
            Keyframe(targetId = "c1", property = KeyframeProperty.SCALE, timeMs = 2_000, value = 2f),
        )
        assertTrue(ClipMotion.hasMotion("c1", kfs, emptyList()))
        assertEquals(1.5f, ClipMotion.evaluate(clip, kfs, emptyList(), 1_000, 5_000).scale, 0.001f)
    }

    @Test fun keyframeVolumeBukanGerakVisual() {
        val kfs = listOf(Keyframe(targetId = "c1", property = KeyframeProperty.VOLUME, timeMs = 0, value = 0.5f))
        assertFalse(ClipMotion.hasMotion("c1", kfs, emptyList()))
    }

    @Test fun pudarMasukDanKeluar() {
        val fx = listOf(
            ClipEffect(clipId = "c1", kind = EffectKind.ANIMATION_IN, presetKey = "fade_in", durationMs = 1_000),
            ClipEffect(clipId = "c1", kind = EffectKind.ANIMATION_OUT, presetKey = "fade_out", durationMs = 1_000),
        )
        assertEquals(0f, ClipMotion.evaluate(clip, emptyList(), fx, 0, 5_000).opacity, 0.001f)
        assertEquals(1f, ClipMotion.evaluate(clip, emptyList(), fx, 2_500, 5_000).opacity, 0.001f)
        assertEquals(0f, ClipMotion.evaluate(clip, emptyList(), fx, 5_000, 5_000).opacity, 0.001f)
    }

    @Test fun transisiGeserKiriMenggeserKlipKeluar() {
        val fx = listOf(ClipEffect(clipId = "c1", kind = EffectKind.TRANSITION_OUT, presetKey = "slide_left", durationMs = 500))
        val end = ClipMotion.evaluate(clip, emptyList(), fx, 5_000, 5_000)
        assertEquals(-1f, end.dx, 0.001f)
        assertEquals(0f, ClipMotion.evaluate(clip, emptyList(), fx, 4_000, 5_000).dx, 0.001f)
    }

    @Test fun efekKlipLainDiabaikan() {
        val fx = listOf(ClipEffect(clipId = "lain", kind = EffectKind.ANIMATION_IN, presetKey = "fade_in"))
        assertFalse(ClipMotion.hasMotion("c1", emptyList(), fx))
    }

    @Test fun waktuTimelineDanSumberSalingBalik() {
        val pts = listOf(SpeedPoint(0f, 1f), SpeedPoint(1f, 4f))
        val tl = SpeedCurve.timelineMsAtSource(pts, 10_000, 5_000)
        val back = SpeedCurve.sourceFractionAt(pts, 10_000, tl) * 10_000
        assertEquals(5_000f, back, 60f)
    }
}
