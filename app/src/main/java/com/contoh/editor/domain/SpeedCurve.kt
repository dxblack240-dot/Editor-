package com.contoh.editor.domain

import kotlin.math.abs
import kotlin.math.ln

/**
 * Kurva kecepatan: titik (fraksi sumber 0..1, kecepatan). Kecepatan di antara titik
 * diinterpolasi linear, di luar titik pertama/terakhir datar.
 */
object SpeedCurve {
    private const val MIN_SPEED = 0.1f
    private const val MAX_SPEED = 100f

    private fun sorted(points: List<SpeedPoint>): List<SpeedPoint> = points.sortedBy { it.fraction }

    /** Kecepatan pada fraksi sumber [fraction] (0..1). */
    fun speedAt(points: List<SpeedPoint>, fraction: Float): Float {
        if (points.isEmpty()) return 1f
        val pts = sorted(points)
        val f = fraction.coerceIn(0f, 1f)
        if (f <= pts.first().fraction) return pts.first().speed.coerceIn(MIN_SPEED, MAX_SPEED)
        if (f >= pts.last().fraction) return pts.last().speed.coerceIn(MIN_SPEED, MAX_SPEED)
        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            if (f in a.fraction..b.fraction) {
                val span = b.fraction - a.fraction
                if (span <= 0f) return b.speed.coerceIn(MIN_SPEED, MAX_SPEED)
                val t = (f - a.fraction) / span
                return (a.speed + (b.speed - a.speed) * t).coerceIn(MIN_SPEED, MAX_SPEED)
            }
        }
        return 1f
    }

    /**
     * Kecepatan efektif = durasi sumber / durasi timeline.
     * Durasi timeline sebanding dengan integral 1/kecepatan; bukan rata-rata kecepatan.
     * Contoh: setengah klip di 4x dan setengah di 0,25x -> rata-rata aritmetika 2,125x (salah),
     * yang benar 1 / (0,5/4 + 0,5/0,25) = 0,47x.
     */
    fun effectiveSpeed(points: List<SpeedPoint>): Float {
        if (points.size < 2) return points.firstOrNull()?.speed?.coerceIn(MIN_SPEED, MAX_SPEED) ?: 1f
        val pts = sorted(points)
        var ratio = 0.0 // timeline / sumber
        // bagian datar sebelum titik pertama dan sesudah titik terakhir
        ratio += pts.first().fraction.toDouble().coerceIn(0.0, 1.0) / pts.first().speed.coerceIn(MIN_SPEED, MAX_SPEED)
        ratio += (1.0 - pts.last().fraction.toDouble().coerceIn(0.0, 1.0)) / pts.last().speed.coerceIn(MIN_SPEED, MAX_SPEED)
        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            val df = (b.fraction - a.fraction).toDouble()
            if (df <= 0.0) continue
            val sa = a.speed.coerceIn(MIN_SPEED, MAX_SPEED).toDouble()
            val sb = b.speed.coerceIn(MIN_SPEED, MAX_SPEED).toDouble()
            ratio += if (abs(sb - sa) < 1e-4) df / sa else df * ln(sb / sa) / (sb - sa)
        }
        if (ratio <= 0.0) return 1f
        return (1.0 / ratio).toFloat().coerceIn(MIN_SPEED, MAX_SPEED)
    }

    /** Fraksi sumber (0..1) pada waktu timeline lokal [timelineMs] dari klip berdurasi sumber [sourceMs]. */
    fun sourceFractionAt(points: List<SpeedPoint>, sourceMs: Long, timelineMs: Long): Float {
        if (sourceMs <= 0L) return 0f
        if (points.size < 2) return 0f
        // Integrasi numerik halus: 200 langkah di sumber cukup untuk preview.
        val steps = 200
        var t = 0.0
        var f = 0.0
        val df = 1.0 / steps
        while (f < 1.0) {
            val mid = (f + df / 2).toFloat()
            val dt = df * sourceMs / speedAt(points, mid)
            if (t + dt >= timelineMs) {
                return (f + df * ((timelineMs - t) / dt)).toFloat().coerceIn(0f, 1f)
            }
            t += dt
            f += df
        }
        return 1f
    }

    /** Kebalikan [sourceFractionAt]: waktu timeline lokal (ms) saat sumber mencapai [sourceOffsetMs]. */
    fun timelineMsAtSource(points: List<SpeedPoint>, sourceMs: Long, sourceOffsetMs: Long): Long {
        if (sourceMs <= 0L) return 0L
        if (points.size < 2) return sourceOffsetMs
        val target = (sourceOffsetMs.toDouble() / sourceMs).coerceIn(0.0, 1.0)
        val steps = 200
        val df = 1.0 / steps
        var t = 0.0
        var f = 0.0
        while (f + df <= target + 1e-9) {
            t += df * sourceMs / speedAt(points, (f + df / 2).toFloat())
            f += df
        }
        if (f < target) t += (target - f) * sourceMs / speedAt(points, ((f + target) / 2).toFloat())
        return t.toLong()
    }
}
