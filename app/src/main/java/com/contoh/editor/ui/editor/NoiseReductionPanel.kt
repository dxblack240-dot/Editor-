package com.contoh.editor.ui.editor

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Clip
import com.contoh.editor.ui.components.CompareBeforeAfterToggle
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S24: Panel Reduksi Bising Audio (Spectral Gate Kotlin) dengan tombol bandingkan Sebelum/Sesudah. */
@Composable
fun NoiseReductionPanelSheet(
    selectedClip: Clip?,
    onSetNoiseReduction: (enabled: Boolean, threshold: Float) -> Unit,
    onClose: () -> Unit,
) {
    var comparingBefore by remember { mutableStateOf(false) }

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
            Text("Reduksi Bising Audio", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel reduksi bising", tint = Tokens.text)
            }
        }

        if (selectedClip == null || selectedClip.isImage) {
            Text("Pilih satu klip video di timeline yang memiliki audio.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                Text("Aktifkan reduksi bising", style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                Text("Meredam desis latar dengan gerbang spektral lokal.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            }
            Switch(
                checked = selectedClip.noiseReductionEnabled,
                onCheckedChange = {
                    comparingBefore = false
                    onSetNoiseReduction(it, selectedClip.noiseThreshold)
                },
            )
        }

        if (selectedClip.noiseReductionEnabled) {
            Text("Bandingkan hasil", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            CompareBeforeAfterToggle(
                isComparingBefore = comparingBefore,
                onToggle = { showBefore ->
                    comparingBefore = showBefore
                    onSetNoiseReduction(!showBefore, selectedClip.noiseThreshold)
                },
            )
            LabeledSliderRow(
                label = "Ambang bising",
                valueText = "${(selectedClip.noiseThreshold * 100f).roundToInt()}%",
                value = selectedClip.noiseThreshold,
                valueRange = 0.01f..0.3f,
                step = 0.01f,
                onValueChange = { onSetNoiseReduction(true, it) },
            )
        }
    }
}
