package com.contoh.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EditRules
import com.contoh.editor.domain.SpeedPoint
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.components.SpeedCurveEditor
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S05: Panel kecepatan (konstan 0.1x–100x, kurva kecepatan, freeze frame, dan reverse). */
@Composable
fun SpeedPanelSheet(
    selectedClip: Clip?,
    onSetSpeed: (Float) -> Unit,
    onSetSpeedCurve: (List<SpeedPoint>) -> Unit,
    onFreezeFrame: () -> Unit,
    onToggleReverse: () -> Unit,
    onClose: () -> Unit,
) {
    var tab by remember(selectedClip?.id) {
        mutableIntStateOf(if (selectedClip?.speedCurve?.isNotEmpty() == true) 1 else 0)
    }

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
            Text("Kecepatan & Waktu", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel kecepatan", tint = Tokens.text)
            }
        }

        if (selectedClip == null) {
            Text(
                "Pilih satu klip di timeline terlebih dahulu untuk mengatur kecepatan, freeze, atau reverse.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        Text(
            "Durasi di timeline: ${formatTimecode(selectedClip.timelineDurationMs)}",
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.textMuted,
        )

        SegmentedTabs(
            options = listOf("Normal", "Kurva"),
            selectedIndex = tab,
            onSelect = { tab = it },
        )

        if (tab == 0) {
            val rounded = (selectedClip.speed * 10f).roundToInt() / 10f
            LabeledSliderRow(
                label = "Kecepatan konstan",
                valueText = "${rounded}x",
                value = selectedClip.speed,
                valueRange = EditRules.MIN_SPEED..EditRules.MAX_SPEED,
                step = 0.5f,
                onValueChange = onSetSpeed,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                listOf(0.2f, 0.5f, 1.0f, 2.0f, 5.0f, 10.0f).forEach { preset ->
                    AppButton(
                        text = "${preset}x",
                        size = ButtonSize.Sm,
                        variant = if (kotlin.math.abs(selectedClip.speed - preset) < 0.05f && selectedClip.speedCurve.isEmpty()) {
                            ButtonVariant.Primary
                        } else {
                            ButtonVariant.Secondary
                        },
                        onClick = { onSetSpeed(preset) },
                    )
                }
            }
        } else {
            val currentPoints = selectedClip.speedCurve.ifEmpty {
                VisualCatalog.speedCurvePresets.values.first()
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                VisualCatalog.speedCurvePresets.forEach { (label, pts) ->
                    AppButton(
                        text = label,
                        size = ButtonSize.Sm,
                        variant = ButtonVariant.Secondary,
                        onClick = { onSetSpeedCurve(pts) },
                    )
                }
            }
            SpeedCurveEditor(
                points = currentPoints,
                onUpdatePoint = { idx, newSpeed ->
                    val updated = currentPoints.toMutableList()
                    updated[idx] = updated[idx].copy(speed = newSpeed)
                    onSetSpeedCurve(updated)
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            AppButton(
                text = "Freeze frame",
                icon = Icons.Filled.PauseCircle,
                size = ButtonSize.Sm,
                variant = ButtonVariant.Secondary,
                onClick = onFreezeFrame,
                modifier = Modifier.weight(1f),
            )
            AppButton(
                text = if (selectedClip.isReversed) "Batal reverse" else "Reverse",
                icon = Icons.Filled.FastRewind,
                size = ButtonSize.Sm,
                variant = if (selectedClip.isReversed) ButtonVariant.Primary else ButtonVariant.Secondary,
                enabled = !selectedClip.isImage,
                onClick = onToggleReverse,
                modifier = Modifier.weight(1f),
            )
        }
        if (selectedClip.isImage) {
            Text(
                "Reverse tidak berlaku untuk klip foto.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
        } else if (selectedClip.isReversed && selectedClip.durationMs > 30_000L) {
            Text(
                "Catatan: reverse pada klip di atas 30 detik lebih berat di HP menengah.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.warning,
            )
        }
    }
}
