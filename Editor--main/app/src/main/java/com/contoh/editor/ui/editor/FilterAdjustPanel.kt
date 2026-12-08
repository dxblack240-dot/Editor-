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
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.HideImage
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
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.PresetGridPicker
import com.contoh.editor.ui.components.PresetOption
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S14: Panel Filter warna (min 10 preset) dan Adjust (kecerahan, kontras, saturasi, eksposur, suhu, ketajaman). */
@Composable
fun FilterAdjustPanelSheet(
    selectedClip: Clip?,
    currentFilter: ClipEffect?,
    currentAdjust: ClipEffect?,
    onSelectFilter: (presetKey: String, intensity: Float) -> Unit,
    onClearFilter: () -> Unit,
    onUpdateAdjust: (Map<String, Float>) -> Unit,
    onResetAdjust: () -> Unit,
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
            Text("Filter & Adjust", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel filter", tint = Tokens.text)
            }
        }

        if (selectedClip == null) {
            Text(
                "Pilih satu klip di timeline terlebih dahulu untuk mengatur filter atau warna.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        SegmentedTabs(
            options = listOf("Filter", "Adjust"),
            selectedIndex = tab,
            onSelect = { tab = it },
        )

        if (tab == 0) {
            val activeKey = currentFilter?.presetKey ?: "original"
            val intensity = currentFilter?.intensity ?: 0.8f
            val options = VisualCatalog.filters.map { item ->
                PresetOption(
                    key = item.key,
                    label = item.label,
                    icon = if (item.key == "original") Icons.Filled.HideImage else Icons.Filled.FilterVintage,
                )
            }
            PresetGridPicker(
                options = options,
                selectedKey = activeKey,
                onSelect = { key ->
                    if (key == "original") onClearFilter() else onSelectFilter(key, intensity)
                },
            )
            if (activeKey != "original") {
                LabeledSliderRow(
                    label = "Intensitas filter",
                    valueText = "${(intensity * 100f).roundToInt()}%",
                    value = intensity,
                    valueRange = 0f..1f,
                    step = 0.05f,
                    onValueChange = { onSelectFilter(activeKey, it) },
                )
            }
        } else {
            val params = currentAdjust?.params.orEmpty()
            val fields = listOf(
                "brightness" to "Kecerahan",
                "contrast" to "Kontras",
                "saturation" to "Saturasi",
                "exposure" to "Eksposur",
                "temperature" to "Suhu",
                "sharpness" to "Ketajaman",
            )
            fields.forEach { (key, label) ->
                val v = params[key] ?: 0f
                LabeledSliderRow(
                    label = label,
                    valueText = "${(v * 100f).roundToInt()}%",
                    value = v,
                    valueRange = -1f..1f,
                    step = 0.05f,
                    onValueChange = { newVal ->
                        onUpdateAdjust(params + (key to newVal))
                    },
                )
            }
            AppButton(
                text = "Reset semua",
                size = ButtonSize.Sm,
                variant = ButtonVariant.Secondary,
                onClick = onResetAdjust,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
