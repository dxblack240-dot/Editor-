package com.contoh.editor.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.AudioSource
import com.contoh.editor.domain.Clip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

sealed interface ExtractAudioResult {
    data class Success(val item: AudioItem) : ExtractAudioResult
    data object NoAudioTrack : ExtractAudioResult
    data object NotVideoClip : ExtractAudioResult
    data class Failed(val reason: String) : ExtractAudioResult
}

/** Mengekstrak trek audio dari klip video ke berkas .m4a lokal tanpa menyalin video. */
object AudioExtractor {
    suspend fun extract(context: Context, clip: Clip, startMsOnTimeline: Long): ExtractAudioResult =
        withContext(Dispatchers.IO) {
            if (clip.isImage) return@withContext ExtractAudioResult.NotVideoClip

            val outDir = File(context.filesDir, "extracted_audio").apply { mkdirs() }
            val outFile = File(outDir, "extract-${UUID.randomUUID()}.m4a")
            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null

            try {
                extractor.setDataSource(context, Uri.parse(clip.uri), null)
                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = fmt
                        break
                    }
                }
                if (audioTrackIndex < 0 || audioFormat == null) {
                    return@withContext ExtractAudioResult.NoAudioTrack
                }

                extractor.selectTrack(audioTrackIndex)
                val startUs = clip.sourceInMs * 1000L
                val endUs = clip.sourceOutMs * 1000L
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val muxTrack = muxer.addTrack(audioFormat)
                muxer.start()

                val buffer = ByteBuffer.allocate(256 * 1024)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTime = extractor.sampleTime
                    if (sampleTime > endUs) break
                    if (sampleTime >= startUs) {
                        info.offset = 0
                        info.size = sampleSize
                        info.presentationTimeUs = sampleTime - startUs
                        info.flags = extractor.sampleFlags
                        muxer.writeSampleData(muxTrack, buffer, info)
                    }
                    extractor.advance()
                }
                muxer.stop()

                val extractedDuration = clip.durationMs.coerceAtLeast(200L)
                val label = clip.displayName?.let { "Audio: $it" } ?: "Audio ekstrak"
                ExtractAudioResult.Success(
                    AudioItem(
                        uri = Uri.fromFile(outFile).toString(),
                        displayName = label,
                        source = AudioSource.EXTRACTED,
                        startMs = startMsOnTimeline.coerceAtLeast(0L),
                        sourceDurationMs = extractedDuration,
                        sourceInMs = 0L,
                        sourceOutMs = extractedDuration,
                        volume = 1.0f,
                    ),
                )
            } catch (e: Exception) {
                outFile.delete()
                ExtractAudioResult.Failed(e.message ?: "Gagal mengekstrak audio")
            } finally {
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }
        }
}
