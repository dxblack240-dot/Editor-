package com.contoh.editor.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Reduksi bising audio ringan (Spectral / Amplitude Noise Gate) tulisan sendiri di Kotlin.
 * Nol dependensi eksternal, aman untuk komersial, dan mendukung tombol bandingkan Sebelum/Sesudah.
 */
@UnstableApi
class NoiseReductionAudioProcessor(
    private val threshold: Float = 0.05f,
    private val attenuation: Float = 0.15f,
) : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val threshSample = (threshold.coerceIn(0.01f, 0.3f) * Short.MAX_VALUE).toInt()
        while (inputBuffer.remaining() >= 2) {
            val s = inputBuffer.short.toInt()
            val processed = if (abs(s) < threshSample) (s * attenuation).toInt() else s
            out.putShort(processed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
        }
        out.flip()
    }
}

/**
 * Algoritma Auto Cut murni (mudah dites unit):
 * (a) deteksi jeda ucapan berdasarkan energi RMS,
 * (b) deteksi ketukan musik (onset beat) berdasarkan lonjakan energi lokal.
 */
object AutoCutAnalyzer {
    fun detectSpeechPauses(
        rmsEnergies: FloatArray,
        windowMs: Long = 100L,
        silenceThreshold: Float = 0.04f,
        minSilenceMs: Long = 500L,
    ): List<Long> {
        if (rmsEnergies.isEmpty() || windowMs <= 0L) return emptyList()
        val cuts = mutableListOf<Long>()
        var silentRunStart = -1
        for (i in rmsEnergies.indices) {
            val isSilent = rmsEnergies[i] < silenceThreshold
            if (isSilent && silentRunStart < 0) {
                silentRunStart = i
            } else if (!isSilent && silentRunStart >= 0) {
                val durMs = (i - silentRunStart) * windowMs
                if (durMs >= minSilenceMs) {
                    cuts.add(silentRunStart * windowMs)
                    cuts.add(i * windowMs)
                }
                silentRunStart = -1
            }
        }
        return cuts.distinct().filter { it > 0L }.sorted()
    }

    fun detectBeatOnsets(
        energies: FloatArray,
        windowMs: Long = 50L,
        sensitivity: Float = 1.6f,
        minBeatGapMs: Long = 350L,
    ): List<Long> {
        if (energies.size < 3 || windowMs <= 0L) return emptyList()
        val beats = mutableListOf<Long>()
        var lastBeatMs = -minBeatGapMs
        for (i in 1 until energies.size) {
            val prevAvg = ((energies[i - 1] + energies[(i - 2).coerceAtLeast(0)]) / 2f).coerceAtLeast(0.01f)
            val tMs = i * windowMs
            if (energies[i] > prevAvg * sensitivity && (tMs - lastBeatMs) >= minBeatGapMs) {
                beats.add(tMs)
                lastBeatMs = tMs
            }
        }
        return beats
    }
}
