package com.contoh.editor.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.AudioSource
import com.contoh.editor.domain.Clip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaImporter {
    private const val DEFAULT_IMAGE_DURATION_MS = 3_000L
    private const val MAX_IMAGE_DURATION_MS = 30_000L

    /** Baca video atau foto dari URI. Mengembalikan null bila berkas tidak bisa dibaca. */
    suspend fun inspect(context: Context, uri: Uri): Clip? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val mime = context.contentResolver.getType(uri).orEmpty()
        val name = queryDisplayName(context, uri)
        if (mime.startsWith("image/")) {
            val valid = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    opts.outWidth > 0 && opts.outHeight > 0
                } ?: false
            }.getOrDefault(false)
            if (!valid) return@withContext null
            return@withContext Clip(
                uri = uri.toString(),
                sourceDurationMs = MAX_IMAGE_DURATION_MS,
                sourceInMs = 0L,
                sourceOutMs = DEFAULT_IMAGE_DURATION_MS,
                displayName = name,
                isImage = true,
            )
        }

        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: return@withContext null
            if (dur <= 0) return@withContext null
            Clip(uri = uri.toString(), sourceDurationMs = dur, displayName = name, isImage = false)
        } catch (_: Exception) {
            null
        } finally {
            r.release()
        }
    }

    /** Baca berkas audio lokal dari SAF. Mengembalikan null bila tidak bisa dibaca. */
    suspend fun inspectAudio(context: Context, uri: Uri): AudioItem? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = queryDisplayName(context, uri)
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: return@withContext null
            if (dur <= 0) return@withContext null
            AudioItem(
                uri = uri.toString(),
                displayName = name ?: "Musik lokal",
                source = AudioSource.LOCAL,
                sourceDurationMs = dur,
            )
        } catch (_: Exception) {
            null
        } finally {
            r.release()
        }
    }

    /** Ambil thumbnail kecil untuk tampilan timeline. */
    suspend fun loadThumbnail(context: Context, clip: Clip, timeMs: Long = clip.sourceInMs): Bitmap? =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(clip.uri)
            if (clip.isImage) {
                return@withContext runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(context, uri)
                val frame = r.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                frame?.let { Bitmap.createScaledBitmap(it, 96, 96, true) }
            } catch (_: Exception) {
                null
            } finally {
                r.release()
            }
        }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
}
