package com.contoh.editor.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.AudioSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class VoiceoverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outFile: File? = null
    private var startTimeMs: Long = 0L

    fun hasEnoughSpace(): Boolean {
        val stat = StatFs(context.filesDir.absolutePath)
        return stat.availableBytes >= 20L * 1024L * 1024L
    }

    fun start(): Result<Unit> = runCatching {
        if (!hasEnoughSpace()) error("Ruang penyimpanan kurang (minimal 20 MB).")
        val dir = File(context.filesDir, "voiceover").apply { mkdirs() }
        val file = File(dir, "vo-${UUID.randomUUID()}.m4a")
        outFile = file
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44_100)
            setAudioEncodingBitRate(128_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        startTimeMs = System.currentTimeMillis()
    }

    fun readAmplitude(): Float = runCatching {
        val amp = recorder?.maxAmplitude ?: 0
        (amp / 32767f).coerceIn(0f, 1f)
    }.getOrDefault(0f)

    fun stopAndBuild(timelineStartMs: Long): AudioItem? {
        val file = outFile ?: return null
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        outFile = null
        val dur = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(200L)
        if (!file.exists() || file.length() == 0L) return null
        return AudioItem(
            uri = Uri.fromFile(file).toString(),
            displayName = "Voiceover",
            source = AudioSource.VOICEOVER,
            startMs = timelineStartMs.coerceAtLeast(0L),
            sourceDurationMs = dur,
        )
    }

    fun cancel() {
        runCatching { recorder?.stop(); recorder?.release() }
        recorder = null
        outFile?.delete()
        outFile = null
    }
}

/** Pembungkus mesin Text-to-Speech bawaan Android (tanpa suara berlisensi). */
object AndroidTtsGenerator {
    suspend fun synthesize(
        context: Context,
        text: String,
        locale: Locale,
        speechRate: Float = 1.0f,
        timelineStartMs: Long = 0L,
    ): Result<AudioItem> = withContext(Dispatchers.Main) {
        if (text.isBlank()) return@withContext Result.failure(IllegalArgumentException("Teks tidak boleh kosong."))
        val dir = File(context.filesDir, "tts").apply { mkdirs() }
        val outFile = File(dir, "tts-${UUID.randomUUID()}.wav")

        suspendCancellableCoroutine { cont ->
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    tts?.shutdown()
                    if (cont.isActive) cont.resume(Result.failure(IllegalStateException("Mesin TTS Android tidak tersedia.")))
                    return@TextToSpeech
                }
                val engine = tts!!
                val langRes = engine.setLanguage(locale)
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.shutdown()
                    if (cont.isActive) cont.resume(Result.failure(IllegalStateException("Bahasa ${locale.displayLanguage} belum terpasang di TTS perangkat.")))
                    return@TextToSpeech
                }
                engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
                val utteranceId = UUID.randomUUID().toString()
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        val dur = readAudioDuration(outFile) ?: 1_500L
                        engine.shutdown()
                        if (cont.isActive) {
                            cont.resume(
                                Result.success(
                                    AudioItem(
                                        uri = Uri.fromFile(outFile).toString(),
                                        displayName = "TTS: ${text.take(20)}",
                                        source = AudioSource.TTS,
                                        startMs = timelineStartMs.coerceAtLeast(0L),
                                        sourceDurationMs = dur,
                                    ),
                                ),
                            )
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        outFile.delete()
                        engine.shutdown()
                        if (cont.isActive) cont.resume(Result.failure(IllegalStateException("Gagal membuat suara TTS.")))
                    }
                })
                engine.synthesizeToFile(text, Bundle(), outFile, utteranceId)
            }
            cont.invokeOnCancellation {
                runCatching { tts?.stop(); tts?.shutdown() }
                outFile.delete()
            }
        }
    }

    private fun readAudioDuration(file: File): Long? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            r.release()
        }
    }
}
