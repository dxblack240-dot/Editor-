package com.contoh.editor.media

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.contoh.editor.domain.TextItem
import com.contoh.editor.domain.TextSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Worker latar belakang (WorkManager) untuk menjalankan transkripsi Whisper
 * tanpa membekukan UI, lengkap dengan progres, batal, dan penanganan error.
 */
class AutoCaptionWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uriStr = inputData.getString(KEY_URI) ?: return failure("URI klip tidak valid.")
        val modelId = inputData.getString(KEY_MODEL_ID) ?: WhisperModelSpec.BASE_ID.id
        val languageCode = inputData.getString(KEY_LANG) ?: "id"
        val clipStartMs = inputData.getLong(KEY_CLIP_START_MS, 0L)
        val sourceInMs = inputData.getLong(KEY_SOURCE_IN_MS, 0L)
        val sourceOutMs = inputData.getLong(KEY_SOURCE_OUT_MS, 0L)

        val spec = WhisperModelSpec.entries.firstOrNull { it.id == modelId } ?: WhisperModelSpec.BASE_ID
        val modelFile = WhisperModelManager.modelFile(applicationContext, spec)
        if (!WhisperModelManager.isModelReady(applicationContext, spec)) {
            return failure("Model Whisper belum siap. Unduh model terlebih dahulu.")
        }

        return try {
            val res = CaptionPipeline.generateFromClip(
                context = applicationContext,
                uri = Uri.parse(uriStr),
                clipStartOnTimelineMs = clipStartMs,
                sourceInMs = sourceInMs,
                sourceOutMs = sourceOutMs,
                modelFile = modelFile,
                languageCode = languageCode,
                onProgress = { pct ->
                    setProgressAsync(workDataOf(KEY_PROGRESS to pct))
                },
            )
            res.fold(
                onSuccess = { items ->
                    val outFile = writeCaptionsJson(applicationContext, items)
                    Result.success(
                        workDataOf(
                            KEY_OUTPUT_FILE to outFile.absolutePath,
                            KEY_COUNT to items.size,
                        ),
                    )
                },
                onFailure = { err ->
                    failure(err.message ?: "Gagal membuat teks otomatis.")
                },
            )
        } catch (_: OutOfMemoryError) {
            failure("Memori HP penuh. Coba pilih model Tiny atau potong durasi klip.")
        } catch (e: Exception) {
            failure(e.message ?: "Terjadi kesalahan saat memproses teks otomatis.")
        }
    }

    private fun failure(msg: String): Result = Result.failure(workDataOf(KEY_ERROR to msg))

    companion object {
        const val KEY_URI = "uri"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_LANG = "lang"
        const val KEY_CLIP_START_MS = "clip_start_ms"
        const val KEY_SOURCE_IN_MS = "source_in_ms"
        const val KEY_SOURCE_OUT_MS = "source_out_ms"
        const val KEY_PROGRESS = "progress"
        const val KEY_OUTPUT_FILE = "output_file"
        const val KEY_COUNT = "count"
        const val KEY_ERROR = "error"

        fun enqueue(
            context: Context,
            uri: String,
            modelSpec: WhisperModelSpec,
            languageCode: String,
            clipStartMs: Long,
            sourceInMs: Long,
            sourceOutMs: Long,
        ): UUID {
            val data: Data = workDataOf(
                KEY_URI to uri,
                KEY_MODEL_ID to modelSpec.id,
                KEY_LANG to languageCode,
                KEY_CLIP_START_MS to clipStartMs,
                KEY_SOURCE_IN_MS to sourceInMs,
                KEY_SOURCE_OUT_MS to sourceOutMs,
            )
            val req = OneTimeWorkRequestBuilder<AutoCaptionWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueue(req)
            return req.id
        }

        fun writeCaptionsJson(context: Context, items: List<TextItem>): File {
            val file = File(context.cacheDir, "captions-${UUID.randomUUID()}.json")
            val arr = JSONArray()
            items.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("content", t.content)
                        put("startMs", t.startMs)
                        put("durationMs", t.durationMs)
                    },
                )
            }
            file.writeText(arr.toString())
            return file
        }

        fun readAndDeleteCaptionsJson(path: String): List<TextItem> {
            val file = File(path)
            if (!file.exists()) return emptyList()
            return try {
                val arr = JSONArray(file.readText())
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            TextItem(
                                content = o.getString("content"),
                                startMs = o.getLong("startMs"),
                                durationMs = o.getLong("durationMs").coerceAtLeast(300L),
                                source = TextSource.CAPTION,
                            ),
                        )
                    }
                }
            } finally {
                runCatching { file.delete() }
            }
        }
    }
}
