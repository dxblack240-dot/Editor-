package com.contoh.editor.ui.editor

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.contoh.editor.domain.Clip
import com.contoh.editor.media.AutoCutAnalyzer
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** S25: Panel Auto Cut (potong jeda ucapan & ikuti ketukan musik). Hasil berupa usulan yang bisa diterima/dibatalkan. */
@Composable
fun AutoCutPanelSheet(
    selectedClip: Clip?,
    onApplyCuts: (clipId: String, relativeCutsMs: List<Long>) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Jeda ucapan, 1 = Ikuti ketukan
    var sensitivity by remember { mutableFloatStateOf(0.5f) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var proposedCuts by remember(selectedClip?.id) { mutableStateOf<List<Long>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = Sizes.sheetMaxHeight)
            .background(Tokens.surface)
            .padding(horizontal = Spacing.s16, vertical = Spacing.s12)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Auto Cut", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel Auto Cut", tint = Tokens.text)
            }
        }

        if (selectedClip == null || selectedClip.isImage) {
            Text("Pilih satu klip video di timeline yang memiliki audio untuk dianalisis.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            return@Column
        }

        SegmentedTabs(
            options = listOf("Jeda ucapan", "Ikuti ketukan"),
            selectedIndex = modeTab,
            onSelect = { modeTab = it; proposedCuts = null; errorMsg = null },
        )

        LabeledSliderRow(
            label = if (modeTab == 0) "Ambang senyap" else "Sensitivitas ketukan",
            valueText = "${(sensitivity * 100f).roundToInt()}%",
            value = sensitivity,
            valueRange = 0.1f..1.0f,
            step = 0.1f,
            onValueChange = { sensitivity = it },
        )

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.danger) }

        val cuts = proposedCuts
        if (cuts == null) {
            AppButton(
                text = if (busy) "Menganalisis audio…" else "Analisis klip",
                icon = Icons.Filled.AutoFixHigh,
                loading = busy,
                onClick = {
                    busy = true
                    errorMsg = null
                    scope.launch {
                        val windowMs = if (modeTab == 0) 100L else 50L
                        val energies = extractWindowRms(ctx, Uri.parse(selectedClip.uri), selectedClip.sourceInMs, selectedClip.sourceOutMs, windowMs)
                        busy = false
                        if (energies == null || energies.isEmpty()) {
                            errorMsg = "Klip ini tidak memiliki trek audio yang bisa dianalisis."
                        } else {
                            val result = if (modeTab == 0) {
                                AutoCutAnalyzer.detectSpeechPauses(energies, windowMs, silenceThreshold = 0.02f + sensitivity * 0.08f)
                            } else {
                                AutoCutAnalyzer.detectBeatOnsets(energies, windowMs, sensitivity = 2.2f - sensitivity * 0.9f)
                            }
                            if (result.isEmpty()) {
                                errorMsg = if (modeTab == 0) "Tidak ada jeda senyap yang cukup panjang." else "Tidak ada ketukan musik yang menonjol."
                            } else {
                                proposedCuts = result
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                "Ditemukan ${cuts.size} titik potong usulan (${cuts.take(4).joinToString(", ") { formatTimecode(it) }}${if (cuts.size > 4) ", …" else ""}).",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.text,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                AppButton(
                    text = "Batalkan",
                    variant = ButtonVariant.Ghost,
                    size = ButtonSize.Sm,
                    onClick = { proposedCuts = null },
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    text = "Terapkan potongan",
                    size = ButtonSize.Sm,
                    onClick = {
                        onApplyCuts(selectedClip.id, cuts)
                        proposedCuts = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private suspend fun extractWindowRms(
    context: android.content.Context,
    uri: Uri,
    inMs: Long,
    outMs: Long,
    windowMs: Long,
): FloatArray? = withContext(Dispatchers.Default) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(context, uri, null)
        var trackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                trackIdx = i; format = f; break
            }
        }
        if (trackIdx < 0 || format == null) return@withContext null
        extractor.selectTrack(trackIdx)
        extractor.seekTo(inMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        val samplesPerWin = (sampleRate * windowMs / 1000L).toInt().coerceAtLeast(1)

        codec = MediaCodec.createDecoderByType(mime).apply { configure(format, null, null, 0); start() }
        val info = MediaCodec.BufferInfo()
        val rmsList = mutableListOf<Float>()
        var sumSq = 0.0
        var count = 0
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
                    while (shorts.remaining() >= channels) {
                        var mono = 0f
                        for (c in 0 until channels) mono += shorts.get() / 32768f
                        mono /= channels
                        sumSq += mono * mono
                        count++
                        if (count >= samplesPerWin) {
                            rmsList.add(sqrt(sumSq / count).toFloat())
                            sumSq = 0.0
                            count = 0
                        }
                    }
                }
                codec.releaseOutputBuffer(outIdx, false)
            }
        }
        rmsList.toFloatArray()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { codec?.stop(); codec?.release() }
        runCatching { extractor.release() }
    }
}
