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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.ChromaColorPicker
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.ChromaSwatches
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S22: Panel Cutout Orang (ML Kit Selfie Segmenter) & Chroma Key (GLSL). Tanpa hex mentah. */
@Composable
fun CutoutChromaPanelSheet(
    selectedClip: Clip?,
    chromaEffect: ClipEffect?,
    cutoutEffect: ClipEffect?,
    lowQualityPreview: Boolean,
    onToggleLowQualityPreview: (Boolean) -> Unit,
    onApplyChroma: (colorArgb: Int, tolerance: Float, softness: Float) -> Unit,
    onClearChroma: () -> Unit,
    onToggleCutout: (enabled: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }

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
            Text("Cutout & Chroma Key", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel cutout", tint = Tokens.text)
            }
        }

        if (selectedClip == null) {
            Text("Pilih satu klip di timeline terlebih dahulu.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            return@Column
        }

        SegmentedTabs(options = listOf("Chroma Key", "Cutout Orang"), selectedIndex = tab, onSelect = { tab = it })

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                Text("Mode preview ringan", style = MaterialTheme.typography.bodyMedium, color = Tokens.text)
                Text("Mengurangi beban GPU di HP menengah saat pratinjau.", style = MaterialTheme.typography.labelSmall, color = Tokens.textMuted)
            }
            Switch(checked = lowQualityPreview, onCheckedChange = onToggleLowQualityPreview)
        }

        if (tab == 0) {
            val defaultGreen = ChromaSwatches.all.first().color.toArgb()
            val curColor = (chromaEffect?.params?.get("color") ?: defaultGreen.toFloat()).toInt()
            val curTol = chromaEffect?.params?.get("tolerance") ?: 0.25f
            val curSoft = chromaEffect?.params?.get("softness") ?: 0.08f

            Text("Pilih warna latar yang dihapus", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            ChromaColorPicker(
                selectedColorArgb = curColor,
                onSelect = { onApplyChroma(it, curTol, curSoft) },
            )
            LabeledSliderRow(
                label = "Toleransi warna",
                valueText = "${(curTol * 100f).roundToInt()}%",
                value = curTol,
                valueRange = 0.02f..0.8f,
                step = 0.02f,
                onValueChange = { onApplyChroma(curColor, it, curSoft) },
            )
            LabeledSliderRow(
                label = "Kehalusan tepi",
                valueText = "${(curSoft * 100f).roundToInt()}%",
                value = curSoft,
                valueRange = 0.01f..0.5f,
                step = 0.02f,
                onValueChange = { onApplyChroma(curColor, curTol, it) },
            )
            if (chromaEffect != null) {
                AppButton("Hapus Chroma Key", variant = ButtonVariant.Danger, size = ButtonSize.Sm, onClick = onClearChroma, modifier = Modifier.fillMaxWidth())
            }
        } else {
            val cutoutActive = cutoutEffect != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                    Text("Hapus latar belakang orang", style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                    Text("Hanya mendeteksi orang (ML Kit on-device). Memakai mode stream saat preview dan hasil halus saat ekspor.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
                }
                Switch(checked = cutoutActive, onCheckedChange = onToggleCutout)
            }
        }
    }
}
