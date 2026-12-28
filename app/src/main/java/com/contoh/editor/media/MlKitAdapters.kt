package com.contoh.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.KeyframeEasing
import com.contoh.editor.domain.KeyframeProperty
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.resume

/**
 * Abstraksi segmentasi orang agar mudah diganti antara MediaPipe Image Segmenter
 * (Apache-2.0) dan ML Kit Selfie Segmentation.
 */
interface PersonSegmenter {
    suspend fun segmentMask(bitmap: Bitmap, streamMode: Boolean): Result<ByteBuffer>
    fun close()
}

class MediaPipePersonSegmenter(
    private val context: Context,
    private val modelAssetOrPath: String = "selfie_segmenter.tflite",
    private val fallback: PersonSegmenter = MlKitPersonSegmenter(),
) : PersonSegmenter {
    private var segmenter: ImageSegmenter? = null
    private var initAttempted = false

    private fun getOrCreateSegmenter(): ImageSegmenter? {
        if (initAttempted) return segmenter
        initAttempted = true
        segmenter = runCatching {
            val baseBuilder = BaseOptions.builder()
            val file = File(modelAssetOrPath)
            if (file.exists()) {
                baseBuilder.setModelAssetPath(file.absolutePath)
            } else {
                baseBuilder.setModelAssetPath(modelAssetOrPath)
            }
            val options = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseBuilder.build())
                .setRunningMode(RunningMode.IMAGE)
                .setOutputConfidenceMasks(true)
                .build()
            ImageSegmenter.createFromOptions(context, options)
        }.getOrNull()
        return segmenter
    }

    override suspend fun segmentMask(bitmap: Bitmap, streamMode: Boolean): Result<ByteBuffer> {
        val mp = getOrCreateSegmenter() ?: return fallback.segmentMask(bitmap, streamMode)
        return runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val res = mp.segment(mpImage)
            val maskOpt = res.confidenceMasks()
            if (maskOpt.isPresent && maskOpt.get().isNotEmpty()) {
                ByteBufferExtractor.extract(maskOpt.get()[0])
            } else {
                error("Masker MediaPipe kosong")
            }
        }.recoverCatching {
            fallback.segmentMask(bitmap, streamMode).getOrThrow()
        }
    }

    override fun close() {
        runCatching { segmenter?.close() }
        fallback.close()
    }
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
 * Pelacak wajah on-device memakai ML Kit Face Detection (FAST mode).
 * Menghasilkan daftar Keyframe POS_X dan POS_Y untuk wajah utama di klip.
 */
object FaceTrackerEngine {
    suspend fun trackFace(
        context: Context,
        uri: Uri,
        targetId: String,
        sourceInMs: Long,
        sourceOutMs: Long,
        stepMs: Long = 400L,
    ): Result<List<Keyframe>> = withContext(Dispatchers.Default) {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
        val detector = FaceDetection.getClient(options)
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
                    val center = detectFaceCenter(detector, frame)
                    if (center != null) {
                        val relMs = (t - sourceInMs).coerceAtLeast(0L)
                        keyframes.add(
                            Keyframe(
                                targetId = targetId,
                                property = KeyframeProperty.POS_X,
                                timeMs = relMs,
                                value = (center.first / w).coerceIn(0.05f, 0.95f),
                                easing = KeyframeEasing.EASE_IN_OUT,
                            ),
                        )
                        keyframes.add(
                            Keyframe(
                                targetId = targetId,
                                property = KeyframeProperty.POS_Y,
                                timeMs = relMs,
                                value = (center.second / h).coerceIn(0.05f, 0.95f),
                                easing = KeyframeEasing.EASE_IN_OUT,
                            ),
                        )
                    }
                    frame.recycle()
                }
                t += stepMs.coerceAtLeast(250L)
            }
            if (keyframes.isEmpty()) {
                Result.failure(IllegalStateException("Tidak ada wajah terdeteksi di klip ini."))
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

    private suspend fun detectFaceCenter(
        detector: com.google.mlkit.vision.face.FaceDetector,
        bitmap: Bitmap,
    ): Pair<Float, Float>? = suspendCancellableCoroutine { cont ->
        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { faces ->
                val largest = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                if (cont.isActive) {
                    cont.resume(largest?.boundingBox?.let { it.exactCenterX() to it.exactCenterY() })
                }
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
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
