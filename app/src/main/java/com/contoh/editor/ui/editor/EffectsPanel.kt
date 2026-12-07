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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LensBlur
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Vignette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.PresetGridPicker
import com.contoh.editor.ui.components.PresetOption
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S13: Panel efek visual buatan sendiri (minimal 8 preset) dengan slider intensitas. */
@Composable
fun EffectsPanelSheet(
    selectedClip: Clip?,
    currentEffect: ClipEffect?,
    onSelectEffect: (presetKey: String, intensity: Float) -> Unit,
    onClearEffect: () -> Unit,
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
            Text("Efek Visual", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel efek", tint = Tokens.text)
            }
        }

        if (selectedClip == null) {
            Text(
                "Pilih satu klip di timeline terlebih dahulu untuk menerapkan efek visual.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        val options = VisualCatalog.effects.map { item ->
            val icon = when (item.key) {
                "none" -> Icons.Filled.Block
                "blur" -> Icons.Filled.BlurOn
                "glitch" -> Icons.Filled.Grain
                "vignette" -> Icons.Filled.Vignette
                "pixelate" -> Icons.Filled.LensBlur
                "edge_glow" -> Icons.Filled.AutoAwesome
                "mirror_h" -> Icons.Filled.Flip
                "shake" -> Icons.Filled.Vibration
                else -> Icons.Filled.FlashOn
            }
            PresetOption(item.key, item.label, icon)
        }

        val activeKey = currentEffect?.presetKey ?: "none"
        val intensity = currentEffect?.intensity ?: 0.8f

        PresetGridPicker(
            options = options,
            selectedKey = activeKey,
            onSelect = { key ->
                if (key == "none") onClearEffect() else onSelectEffect(key, intensity)
            },
        )

        if (activeKey != "none") {
            LabeledSliderRow(
                label = "Intensitas",
                valueText = "${(intensity * 100f).roundToInt()}%",
                value = intensity,
                valueRange = 0f..1f,
                step = 0.05f,
                onValueChange = { onSelectEffect(activeKey, it) },
            )
        }
    }
}
