package com.contoh.editor.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.StatFs
import com.contoh.editor.domain.TextItem
import com.contoh.editor.domain.TextSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

import android.app.ActivityManager

enum class WhisperModelSpec(
    val id: String,
    val label: String,
    val fileName: String,
    val url: String,
    val expectedMinBytes: Long,
    val sizeLabel: String,
    val license: String,
) {
    TINY_MULTI(
        id = "tiny-multi",
        label = "Tiny Ringan (HP RAM kecil)",
        fileName = "ggml-tiny.bin",
        url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin",
        expectedMinBytes = 70_000_000L,
        sizeLabel = "75 MB",
        license = "MIT",
    ),
    BASE_MULTI(
        id = "base-multi",
        label = "Base Multibahasa (Default)",
        fileName = "ggml-base.bin",
        url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
        expectedMinBytes = 140_000_000L,
        sizeLabel = "148 MB",
        license = "MIT",
    ),
    BASE_ID(
        id = "base-id",
        label = "Base Indonesia (Fine-tune)",
        fileName = "ggml-base-id.bin",
        url = "https://huggingface.co/Sparkplugx1904/Indonesia-Whisper-GGML/resolve/main/ggml-base.bin",
        expectedMinBytes = 140_000_000L,
        sizeLabel = "148 MB",
        license = "MIT",
    ),
}

object WhisperDeviceCapability {
    private const val LOW_RAM_BYTES = 4_200_000_000L // ~4 GB

    fun recommendModel(totalRamBytes: Long, cpuCores: Int, lowMemory: Boolean = false): WhisperModelSpec {
        return if (lowMemory || totalRamBytes < LOW_RAM_BYTES || cpuCores < 4) {
            WhisperModelSpec.TINY_MULTI
        } else {
            WhisperModelSpec.BASE_ID
        }
    }

    fun recommendModel(context: Context): WhisperModelSpec {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val cores = Runtime.getRuntime().availableProcessors()
        return recommendModel(info.totalMem, cores, info.lowMemory)
    }
}

object WhisperAbiCheck {
    fun isArm64(): Boolean = Build.SUPPORTED_ABIS.any { it.equals("arm64-v8a", ignoreCase = true) }
}

data class WhisperSegment(val startMs: Long, val endMs: Long, val text: String)

/** Pembagi sampel PCM 16 kHz menjadi potongan 30 detik agar video panjang tidak memicu OOM. */
object AudioChunker {
    const val SAMPLE_RATE_HZ = 16_000
    const val CHUNK_SECONDS = 30
    const val CHUNK_SAMPLES = SAMPLE_RATE_HZ * CHUNK_SECONDS

    fun chunkSamples(samples: FloatArray, chunkSize: Int = CHUNK_SAMPLES): List<FloatArray> {
        if (samples.isEmpty() || chunkSize <= 0) return emptyList()
        val out = mutableListOf<FloatArray>()
        var offset = 0
        while (offset < samples.size) {
            val end = (offset + chunkSize).coerceAtMost(samples.size)
            out.add(samples.copyOfRange(offset, end))
            offset = end
        }
        return out
    }
}

object WhisperModelManager {
    private const val MIN_FREE_BYTES = 200L * 1024L * 1024L

    fun modelFile(context: Context, spec: WhisperModelSpec): File =
        File(File(context.filesDir, "whisper_models").apply { mkdirs() }, spec.fileName)

    fun partFile(context: Context, spec: WhisperModelSpec): File =
        File(File(context.filesDir, "whisper_models").apply { mkdirs() }, spec.fileName + ".part")

    fun isModelReady(context: Context, spec: WhisperModelSpec): Boolean {
        val f = modelFile(context, spec)
        return f.exists() && f.length() >= spec.expectedMinBytes
    }

    fun hasEnoughStorage(context: Context): Boolean {
        val stat = StatFs(context.filesDir.absolutePath)
        return stat.availableBytes >= MIN_FREE_BYTES
    }

    suspend fun download(
        context: Context,
        spec: WhisperModelSpec,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!hasEnoughStorage(context)) {
            return@withContext Result.failure(IllegalStateException("Ruang penyimpanan kurang (butuh minimal 200 MB)."))
        }
        val part = partFile(context, spec)
        val finalFile = modelFile(context, spec)
        var existing = if (part.exists()) part.length() else 0L
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(spec.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
            }
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299 && code != 206) {
                return@withContext Result.failure(IllegalStateException("Gagal mengunduh model (HTTP $code)."))
            }
            if (code == 200) {
                existing = 0L
                part.delete()
            }
            val contentLen = conn.contentLengthLong.coerceAtLeast(0L)
            val total = if (code == 206) existing + contentLen else contentLen
            var downloaded = existing
            onProgress(downloaded, total)

            conn.inputStream.use { input ->
                RandomAccessFile(part, "rw").use { raf ->
                    raf.seek(existing)
                    val buf = ByteArray(16 * 1024)
                    while (coroutineContext.isActive) {
                        val read = input.read(buf)
                        if (read < 0) break
                        raf.write(buf, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                }
            }
            if (!coroutineContext.isActive) {
                return@withContext Result.failure(IllegalStateException("Unduhan dibatalkan."))
            }
            if (part.length() < spec.expectedMinBytes) {
                return@withContext Result.failure(IllegalStateException("Berkas model tidak lengkap. Coba lanjutkan unduhan."))
            }
            if (finalFile.exists()) finalFile.delete()
            check(part.renameTo(finalFile)) { "Gagal menyimpan model" }
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Koneksi gagal atau offline: ${e.message ?: "periksa internet"}"))
        } finally {
            conn?.disconnect()
        }
    }
}

/** Jembatan JNI ke whisper.cpp (MIT). Memerlukan libwhisper_jni.so (arm64-v8a) saat build rilis. */
object WhisperNative {
    private val loaded: Boolean = runCatching {
        System.loadLibrary("whisper_jni")
        true
    }.getOrDefault(false)

    val isNativeAvailable: Boolean get() = loaded

    @Suppress("UNUSED_PARAMETER")
    external fun transcribeChunk(
        modelPath: String,
        samples: FloatArray,
        languageCode: String,
    ): Array<WhisperSegment>
}

object CaptionPipeline {
    suspend fun generateFromClip(
        context: Context,
        uri: Uri,
        clipStartOnTimelineMs: Long,
        sourceInMs: Long,
        sourceOutMs: Long,
        modelFile: File,
        languageCode: String,
        onProgress: (percent: Int) -> Unit,
    ): Result<List<TextItem>> = withContext(Dispatchers.Default) {
        if (!WhisperAbiCheck.isArm64()) {
            return@withContext Result.failure(IllegalStateException("Fitur ini hanya mendukung perangkat arm64-v8a."))
        }
        if (!WhisperNative.isNativeAvailable) {
            return@withContext Result.failure(IllegalStateException("Library native whisper_jni belum dikompilasi di APK."))
        }
        val pcm = decodeMono16k(context, uri, sourceInMs, sourceOutMs)
            ?: return@withContext Result.failure(IllegalStateException("Klip tidak memiliki trek audio yang bisa dibaca."))
        val chunks = AudioChunker.chunkSamples(pcm)
        if (chunks.isEmpty()) {
            return@withContext Result.success(emptyList())
        }

        val items = mutableListOf<TextItem>()
        chunks.forEachIndexed { idx, chunk ->
            if (!coroutineContext.isActive) return@withContext Result.failure(IllegalStateException("Dibatalkan"))
            val chunkOffsetMs = idx.toLong() * AudioChunker.CHUNK_SECONDS * 1000L
            val segs = WhisperNative.transcribeChunk(modelFile.absolutePath, chunk, languageCode)
            segs.forEach { s ->
                val clean = s.text.trim()
                if (clean.isNotEmpty()) {
                    val dur = (s.endMs - s.startMs).coerceAtLeast(300L)
                    items.add(
                        TextItem(
                            content = clean,
                            startMs = clipStartOnTimelineMs + chunkOffsetMs + s.startMs,
                            durationMs = dur,
                            source = TextSource.CAPTION,
                        ),
                    )
                }
            }
            onProgress((((idx + 1).toFloat() / chunks.size) * 100f).toInt().coerceIn(0, 100))
            delay(50) // Jeda singkat antar potongan agar suhu CPU HP menengah terjaga
        }
        Result.success(items)
    }

    private fun decodeMono16k(context: Context, uri: Uri, inMs: Long, outMs: Long): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var trackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                    trackIdx = i; format = f; break
                }
            }
            if (trackIdx < 0 || format == null) return null
            extractor.selectTrack(trackIdx)
            extractor.seekTo(inMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val rawMono = mutableListOf<Float>()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val endUs = outMs * 1000L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        val pts = extractor.sampleTime
                        if (sz < 0 || pts > endUs) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, pts, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shorts = outBuf.asShortBuffer()
                        val frameCount = shorts.remaining() / channels.coerceAtLeast(1)
                        for (f in 0 until frameCount) {
                            var sum = 0f
                            for (ch in 0 until channels) sum += shorts.get() / 32768f
                            rawMono.add(sum / channels.coerceAtLeast(1))
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                }
            }
            if (sampleRate == AudioChunker.SAMPLE_RATE_HZ) {
                rawMono.toFloatArray()
            } else {
                // Resample linear sederhana menuju 16 kHz
                val ratio = sampleRate.toDouble() / AudioChunker.SAMPLE_RATE_HZ
                val outLen = (rawMono.size / ratio).toInt().coerceAtLeast(1)
                FloatArray(outLen) { i ->
                    val srcIdx = (i * ratio).toInt().coerceIn(0, rawMono.lastIndex)
                    rawMono[srcIdx]
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
