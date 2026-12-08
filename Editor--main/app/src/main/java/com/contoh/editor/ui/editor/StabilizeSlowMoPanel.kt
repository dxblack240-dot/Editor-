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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S23: Panel Stabilisasi Video & Slow-Motion Frame Blending (aman untuk HP menengah). */
@Composable
fun StabilizeSlowMoPanelSheet(
    selectedClip: Clip?,
    stabilizeEffect: ClipEffect?,
    frameBlendEffect: ClipEffect?,
    onSetStabilize: (enabled: Boolean, strength: Float) -> Unit,
    onToggleFrameBlend: (enabled: Boolean) -> Unit,
    onClose: () -> Unit,
) {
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
            Text("Stabilisasi & Halus Gerak", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel stabilisasi", tint = Tokens.text)
            }
        }

        if (selectedClip == null || selectedClip.isImage) {
            Text("Pilih satu klip video di timeline untuk menggunakan stabilisasi atau frame blending.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            return@Column
        }

        val isLongClip = selectedClip.durationMs > 30_000L
        if (isLongClip) {
            Text(
                "Peringatan: klip lebih dari 30 detik memakan CPU/RAM besar saat stabilisasi. Disarankan potong klip lebih pendek terlebih dahulu.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.warning,
            )
        }

        val stabEnabled = stabilizeEffect != null
        val stabStrength = stabilizeEffect?.intensity ?: 0.5f
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                Text("Stabilisasi video", style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                Text("Menghaluskan guncangan kamera dengan pemotongan tepi ringan.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            }
            Switch(
                checked = stabEnabled,
                enabled = !isLongClip,
                onCheckedChange = { onSetStabilize(it, stabStrength) },
            )
        }
        if (stabEnabled) {
            LabeledSliderRow(
                label = "Kekuatan stabilisasi",
                valueText = "${(stabStrength * 100f).roundToInt()}%",
                value = stabStrength,
                valueRange = 0.1f..1f,
                step = 0.1f,
                onValueChange = { onSetStabilize(true, it) },
            )
        }

        val fbEnabled = frameBlendEffect != null
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                Text("Frame blending (Slow-mo)", style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                Text("Memadukan frame berdekatan untuk gerakan lambat lebih halus di HP menengah.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            }
            Switch(checked = fbEnabled, onCheckedChange = onToggleFrameBlend)
        }
    }
}
