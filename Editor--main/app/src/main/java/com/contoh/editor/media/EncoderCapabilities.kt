package com.contoh.editor.media

import android.content.Context
import android.graphics.Typeface
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import com.contoh.editor.domain.UserFont
import java.io.File
import java.util.UUID

data class DeviceExportCapabilities(
    val supports4k: Boolean,
    val supportedFps: List<Int>,
    val supportsHdr: Boolean,
)

object EncoderCapabilities {
    fun querySupported(): DeviceExportCapabilities {
        var max4k = false
        var supports60 = false
        var supportsHdr = false
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (!info.isEncoder) continue
                for (type in info.supportedTypes) {
                    if (type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) ||
                        type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true)
                    ) {
                        val caps = info.getCapabilitiesForType(type).videoCapabilities ?: continue
                        if (caps.isSizeSupported(3840, 2160) || caps.isSizeSupported(2160, 3840)) {
                            max4k = true
                        }
                        if (caps.supportedFrameRates.upper >= 60) {
                            supports60 = true
                        }
                        if (type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true)) {
                            val hasHdr10 = info.getCapabilitiesForType(type).profileLevels.any {
                                it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 ||
                                    it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus
                            }
                            if (hasHdr10) supportsHdr = true
                        }
                    }
                }
            }
        }
        val fpsList = if (supports60) listOf(24, 30, 60) else listOf(24, 30)
        return DeviceExportCapabilities(supports4k = max4k, supportedFps = fpsList, supportsHdr = supportsHdr)
    }

    fun hasEnoughSpaceForExport(context: Context, estimatedBytes: Long = 100L * 1024L * 1024L): Boolean {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val stat = StatFs(dir.absolutePath)
        return stat.availableBytes >= estimatedBytes
    }
}

object FontImporter {
    fun importFont(context: Context, uri: Uri): UserFont? {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: "Font lokal"

        val ext = if (name.endsWith(".otf", ignoreCase = true)) "otf" else "ttf"
        val dir = File(context.filesDir, "user_fonts").apply { mkdirs() }
        val out = File(dir, "font-${UUID.randomUUID()}.$ext")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            // Validasi bahwa berkas font tidak rusak
            val tf = Typeface.createFromFile(out)
            if (tf == null || out.length() < 128L) {
                out.delete()
                return null
            }
            UserFont(displayName = name.substringBeforeLast('.'), filePath = out.absolutePath)
        } catch (_: Exception) {
            out.delete()
            null
        }
    }
}
