package com.contoh.editor.ui.editor

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.TextItem
import com.contoh.editor.media.CaptionPipeline
import com.contoh.editor.media.WhisperAbiCheck
import com.contoh.editor.media.WhisperModelManager
import com.contoh.editor.media.WhisperModelSpec
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.ModelDownloadProgressCard
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** S08: Dialog/panel Auto Captions on-device (Whisper arm64-v8a). */
@Composable
fun AutoCaptionsPanelSheet(
    selectedClip: Clip?,
    clipStartOnTimelineMs: Long,
    onAddCaptions: (List<TextItem>) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isArm64 = remember { WhisperAbiCheck.isArm64() }

    var langIdx by remember { mutableIntStateOf(0) }
    val langs = listOf("id" to "Indonesia", "en" to "Inggris", "auto" to "Otomatis")
    var modelIdx by remember { mutableIntStateOf(0) }
    val models = WhisperModelSpec.entries
    val selectedModel = models[modelIdx]

    var modelReady by remember(selectedModel) { mutableStateOf(WhisperModelManager.isModelReady(ctx, selectedModel)) }
    var isDownloading by remember { mutableStateOf(false) }
    var dlBytes by remember(selectedModel) {
        mutableLongStateOf(WhisperModelManager.partFile(ctx, selectedModel).let { if (it.exists()) it.length() else 0L })
    }
    var dlTotal by remember { mutableLongStateOf(selectedModel.expectedMinBytes) }
    var dlError by remember { mutableStateOf<String?>(null) }
    var dlJob by remember { mutableStateOf<Job?>(null) }

    var processing by remember { mutableStateOf(false) }
    var procPercent by remember { mutableIntStateOf(0) }
    var procMessage by remember { mutableStateOf<String?>(null) }
    var procJob by remember { mutableStateOf<Job?>(null) }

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
            Text("Teks Otomatis", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = { dlJob?.cancel(); procJob?.cancel(); onClose() }) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup teks otomatis", tint = Tokens.text)
            }
        }

        if (!isArm64) {
            Text(
                "Teks otomatis on-device hanya tersedia di perangkat arm64-v8a.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        if (selectedClip == null || selectedClip.isImage) {
            Text(
                "Pilih satu klip video di timeline yang memiliki ucapan.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        Text("Bahasa ucapan", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
        SegmentedTabs(
            options = langs.map { it.second },
            selectedIndex = langIdx,
            onSelect = { langIdx = it },
        )

        Text("Model Whisper (MIT, lokal)", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
        SegmentedTabs(
            options = listOf("Base Multi", "Base ID"),
            selectedIndex = modelIdx,
            onSelect = { modelIdx = it; dlError = null },
        )

        if (!modelReady) {
            ModelDownloadProgressCard(
                title = selectedModel.label,
                sizeLabel = selectedModel.sizeLabel,
                downloadedBytes = dlBytes,
                totalBytes = dlTotal,
                isDownloading = isDownloading,
                errorText = dlError,
                onStartOrResume = {
                    isDownloading = true
                    dlError = null
                    dlJob = scope.launch {
                        val res = WhisperModelManager.download(ctx, selectedModel) { cur, tot ->
                            dlBytes = cur
                            if (tot > 0) dlTotal = tot
                        }
                        isDownloading = false
                        res.onSuccess { modelReady = true }
                            .onFailure { dlError = it.message ?: "Unduhan gagal." }
                    }
                },
                onCancel = {
                    dlJob?.cancel()
                    isDownloading = false
                    dlError = "Unduhan dibatalkan."
                },
            )
        } else if (processing) {
            Text("Mengenali ucapan… $procPercent%", style = MaterialTheme.typography.bodyMedium, color = Tokens.text)
            LinearProgressIndicator(progress = { procPercent / 100f }, modifier = Modifier.fillMaxWidth().height(Spacing.s4))
            AppButton(
                text = "Batal",
                variant = ButtonVariant.Ghost,
                size = ButtonSize.Sm,
                onClick = {
                    procJob?.cancel()
                    processing = false
                    procMessage = "Proses dibatalkan."
                },
            )
        } else {
            procMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.warning)
            }
            AppButton(
                text = "Buat teks otomatis",
                icon = Icons.Filled.Subtitles,
                onClick = {
                    processing = true
                    procPercent = 0
                    procMessage = null
                    procJob = scope.launch {
                        val res = CaptionPipeline.generateFromClip(
                            context = ctx,
                            uri = Uri.parse(selectedClip.uri),
                            clipStartOnTimelineMs = clipStartOnTimelineMs,
                            sourceInMs = selectedClip.sourceInMs,
                            sourceOutMs = selectedClip.sourceOutMs,
                            modelFile = WhisperModelManager.modelFile(ctx, selectedModel),
                            languageCode = langs[langIdx].first,
                            onProgress = { procPercent = it },
                        )
                        processing = false
                        res.onSuccess { items ->
                            if (items.isEmpty()) {
                                procMessage = "Tidak ada ucapan terdeteksi di klip ini."
                            } else {
                                onAddCaptions(items)
                            }
                        }.onFailure { err ->
                            procMessage = err.message ?: "Gagal memproses teks otomatis."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
