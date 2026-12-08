package com.contoh.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.KeyframeEasing
import com.contoh.editor.domain.KeyframeProperty
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume

/**
 * Abstraksi segmentasi orang agar mudah diganti bila ML Kit Selfie Segmentation (beta) berubah.
 */
interface PersonSegmenter {
    suspend fun segmentMask(bitmap: Bitmap, streamMode: Boolean): Result<ByteBuffer>
    fun close()
}

class MlKitPersonSegmenter : PersonSegmenter {
    private val streamClient by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
                .build(),
        )
    }
    private val accurateClient by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build(),
        )
    }

    override suspend fun segmentMask(bitmap: Bitmap, streamMode: Boolean): Result<ByteBuffer> =
        suspendCancellableCoroutine { cont ->
            val client = if (streamMode) streamClient else accurateClient
            val img = InputImage.fromBitmap(bitmap, 0)
            client.process(img)
                .addOnSuccessListener { mask ->
                    if (cont.isActive) cont.resume(Result.success(mask.buffer))
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
        }

    override fun close() {
        runCatching { streamClient.close() }
        runCatching { accurateClient.close() }
    }
}

/**
 * Pelacak objek on-device memakai ML Kit Object Detection (STREAM_MODE).
 * Menghasilkan daftar Keyframe POS_X dan POS_Y untuk objek paling menonjol.
 */
object ObjectTrackerEngine {
    suspend fun trackClip(
        context: Context,
        uri: Uri,
        targetId: String,
        sourceInMs: Long,
        sourceOutMs: Long,
        stepMs: Long = 500L,
    ): Result<List<Keyframe>> = withContext(Dispatchers.Default) {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .build()
        val detector = ObjectDetection.getClient(options)
        val retriever = MediaMetadataRetriever()
        val keyframes = mutableListOf<Keyframe>()

        try {
            retriever.setDataSource(context, uri)
            var t = sourceInMs
            while (t <= sourceOutMs) {
                val frame = retriever.getFrameAtTime(t * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val w = frame.width.toFloat().coerceAtLeast(1f)
                    val h = frame.height.toFloat().coerceAtLeast(1f)
                    val boxCenter = detectCenter(detector, frame)
                    if (boxCenter != null) {
                        val relMs = (t - sourceInMs).coerceAtLeast(0L)
                        keyframes.add(
                            Keyframe(
                                targetId = targetId,
                                property = KeyframeProperty.POS_X,
                                timeMs = relMs,
                                value = (boxCenter.first / w).coerceIn(0.05f, 0.95f),
                                easing = KeyframeEasing.LINEAR,
                            ),
                        )
                        keyframes.add(
                            Keyframe(
                                targetId = targetId,
                                property = KeyframeProperty.POS_Y,
                                timeMs = relMs,
                                value = (boxCenter.second / h).coerceIn(0.05f, 0.95f),
                                easing = KeyframeEasing.LINEAR,
                            ),
                        )
                    }
                    frame.recycle()
                }
                t += stepMs.coerceAtLeast(250L)
            }
            if (keyframes.isEmpty()) {
                Result.failure(IllegalStateException("Tidak ada objek yang terdeteksi di klip ini."))
            } else {
                Result.success(keyframes)
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
            runCatching { detector.close() }
        }
    }

    private suspend fun detectCenter(
        detector: com.google.mlkit.vision.objects.ObjectDetector,
        bitmap: Bitmap,
    ): Pair<Float, Float>? = suspendCancellableCoroutine { cont ->
        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { objs ->
                val first = objs.firstOrNull()
                if (cont.isActive) {
                    cont.resume(first?.boundingBox?.let { it.exactCenterX() to it.exactCenterY() })
                }
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }
}
