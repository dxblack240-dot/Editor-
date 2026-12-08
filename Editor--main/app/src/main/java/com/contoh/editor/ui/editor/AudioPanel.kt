package com.contoh.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.AudioSource
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EditRules
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S09 (Panel audio): Musik lokal, Ekstrak audio dari video, dan Volume per klip / per item audio. */
@Composable
fun AudioPanelSheet(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    selectedClip: Clip?,
    audioItems: List<AudioItem>,
    totalDurationMs: Long,
    loading: Boolean,
    errorMessage: String?,
    onPickLocalAudio: () -> Unit,
    onExtractFromSelectedClip: () -> Unit,
    onSetClipVolume: (clipId: String, volume: Float) -> Unit,
    onSetAudioVolume: (audioId: String, volume: Float) -> Unit,
    onSetAudioStart: (audioId: String, startMs: Long) -> Unit,
    onSetAudioFade: (audioId: String, fadeInMs: Long, fadeOutMs: Long) -> Unit = { _, _, _ -> },
    onDeleteAudio: (audioId: String) -> Unit,
    onClose: () -> Unit,
) {
    val tabs = listOf("Musik lokal", "Ekstrak", "Volume")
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
            Text("Audio", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel audio", tint = Tokens.text)
            }
        }

        SegmentedTabs(
            options = tabs,
            selectedIndex = selectedTab.coerceIn(0, tabs.lastIndex),
            onSelect = onSelectTab,
        )

        errorMessage?.let {
            Text(it, color = Tokens.danger, style = MaterialTheme.typography.bodyMedium)
        }

        when (selectedTab) {
            0 -> {
                AppButton(
                    text = if (loading) "Memuat audio…" else "Impor audio lokal",
                    icon = Icons.Filled.AudioFile,
                    loading = loading,
                    onClick = onPickLocalAudio,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (audioItems.isEmpty()) {
                    Text(
                        "Belum ada musik atau audio tambahan. Pilih file audio dari penyimpanan perangkat Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tokens.textMuted,
                        modifier = Modifier.padding(vertical = Spacing.s8),
                    )
                } else {
                    AudioItemsList(
                        audioItems = audioItems,
                        totalDurationMs = totalDurationMs,
                        onSetAudioVolume = onSetAudioVolume,
                        onSetAudioStart = onSetAudioStart,
                        onSetAudioFade = onSetAudioFade,
                        onDeleteAudio = onDeleteAudio,
                    )
                }
            }
            1 -> {
                when {
                    selectedClip == null -> {
                        Text(
                            "Pilih satu klip video di timeline terlebih dahulu untuk mengekstrak audionya.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.textMuted,
                        )
                    }
                    selectedClip.isImage -> {
                        Text(
                            "Klip yang dipilih adalah foto dan tidak memiliki trek audio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.textMuted,
                        )
                    }
                    else -> {
                        Text(
                            "Klip terpilih: ${selectedClip.displayName ?: "Klip video"} (${formatTimecode(selectedClip.durationMs)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppButton(
                            text = if (loading) "Mengekstrak audio…" else "Ekstrak audio dari klip",
                            icon = Icons.Filled.GraphicEq,
                            loading = loading,
                            size = ButtonSize.Md,
                            onClick = onExtractFromSelectedClip,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                val extracted = audioItems.filter { it.source == AudioSource.EXTRACTED }
                if (extracted.isNotEmpty()) {
                    AudioItemsList(
                        audioItems = extracted,
                        totalDurationMs = totalDurationMs,
                        onSetAudioVolume = onSetAudioVolume,
                        onSetAudioStart = onSetAudioStart,
                        onSetAudioFade = onSetAudioFade,
                        onDeleteAudio = onDeleteAudio,
                    )
                }
            }
            else -> {
                // Volume per klip terpilih & per item audio
                if (selectedClip == null) {
                    Text(
                        "Ketuk satu klip video di timeline untuk mengatur volumenya.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tokens.textMuted,
                    )
                } else if (selectedClip.isImage) {
                    Text(
                        "Klip foto terpilih tidak memiliki audio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tokens.textMuted,
                    )
                } else {
                    LabeledSliderRow(
                        label = "Volume klip (${selectedClip.displayName ?: "Terpilih"})",
                        valueText = "${(selectedClip.volume * 100f).roundToInt()}%",
                        value = selectedClip.volume,
                        valueRange = 0f..EditRules.MAX_VOLUME,
                        step = 0.1f,
                        onValueChange = { onSetClipVolume(selectedClip.id, it) },
                    )
                }
                if (audioItems.isEmpty()) {
                    Text(
                        "Belum ada item di track audio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tokens.textMuted,
                    )
                } else {
                    audioItems.forEach { a ->
                        LabeledSliderRow(
                            label = a.displayName ?: "Audio",
                            valueText = "${(a.volume * 100f).roundToInt()}%",
                            value = a.volume,
                            valueRange = 0f..EditRules.MAX_VOLUME,
                            step = 0.1f,
                            onValueChange = { onSetAudioVolume(a.id, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioItemsList(
    audioItems: List<AudioItem>,
    totalDurationMs: Long,
    onSetAudioVolume: (audioId: String, volume: Float) -> Unit,
    onSetAudioStart: (audioId: String, startMs: Long) -> Unit,
    onSetAudioFade: (audioId: String, fadeInMs: Long, fadeOutMs: Long) -> Unit = { _, _, _ -> },
    onDeleteAudio: (audioId: String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        audioItems.forEach { a ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Corners.md))
                    .background(Tokens.surfaceRaised)
                    .padding(Spacing.s12),
                verticalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                        Text(
                            a.displayName ?: "Audio",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${if (a.source == AudioSource.EXTRACTED) "Ekstrak" else "Lokal"} • Mulai ${formatTimecode(a.startMs)} • Durasi ${formatTimecode(a.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.textMuted,
                        )
                    }
                    IconButton(onClick = { onDeleteAudio(a.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus audio", tint = Tokens.danger)
                    }
                }
                LabeledSliderRow(
                    label = "Volume",
                    valueText = "${(a.volume * 100f).roundToInt()}%",
                    value = a.volume,
                    valueRange = 0f..EditRules.MAX_VOLUME,
                    step = 0.1f,
                    onValueChange = { onSetAudioVolume(a.id, it) },
                )
                val maxFade = a.durationMs.coerceAtMost(5_000L).toFloat()
                if (maxFade >= 250f) {
                    LabeledSliderRow(
                        label = "Fade in",
                        valueText = "${((a.fadeInMs / 100f).roundToInt() / 10f)} dtk",
                        value = a.fadeInMs.toFloat().coerceIn(0f, maxFade),
                        valueRange = 0f..maxFade,
                        step = 250f,
                        onValueChange = { onSetAudioFade(a.id, it.toLong(), a.fadeOutMs) },
                    )
                    LabeledSliderRow(
                        label = "Fade out",
                        valueText = "${((a.fadeOutMs / 100f).roundToInt() / 10f)} dtk",
                        value = a.fadeOutMs.toFloat().coerceIn(0f, maxFade),
                        valueRange = 0f..maxFade,
                        step = 250f,
                        onValueChange = { onSetAudioFade(a.id, a.fadeInMs, it.toLong()) },
                    )
                }
                val maxStart = (totalDurationMs - EditRules.MIN_AUDIO_MS).coerceAtLeast(0L).toFloat()
                if (maxStart > 0f) {
                    LabeledSliderRow(
                        label = "Posisi mulai",
                        valueText = formatTimecode(a.startMs),
                        value = a.startMs.toFloat().coerceIn(0f, maxStart),
                        valueRange = 0f..maxStart,
                        step = 250f,
                        onValueChange = { onSetAudioStart(a.id, it.toLong()) },
                    )
                }
            }
        }
    }
}
