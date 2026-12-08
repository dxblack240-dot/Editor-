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
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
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
import com.contoh.editor.domain.EditRules
import com.contoh.editor.domain.EffectKind
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.PresetGridPicker
import com.contoh.editor.ui.components.PresetOption
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S16: Picker animasi klip (Masuk, Keluar, Kombinasi) beserta durasinya. */
@Composable
fun AnimationPanelSheet(
    selectedClip: Clip?,
    animIn: ClipEffect?,
    animOut: ClipEffect?,
    animCombo: ClipEffect?,
    onSelectAnimation: (kind: EffectKind, presetKey: String, durationMs: Long) -> Unit,
    onClearAnimation: (kind: EffectKind) -> Unit,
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
            Text("Animasi Klip", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel animasi", tint = Tokens.text)
            }
        }

        if (selectedClip == null) {
            Text(
                "Pilih satu klip di timeline terlebih dahulu untuk mengatur animasi.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        SegmentedTabs(
            options = listOf("Masuk", "Keluar", "Kombinasi"),
            selectedIndex = tab,
            onSelect = { tab = it },
        )

        val (kind, catalog, current) = when (tab) {
            0 -> Triple(EffectKind.ANIMATION_IN, VisualCatalog.animIn, animIn)
            1 -> Triple(EffectKind.ANIMATION_OUT, VisualCatalog.animOut, animOut)
            else -> Triple(EffectKind.ANIMATION_COMBO, VisualCatalog.animCombo, animCombo)
        }

        val maxMs = selectedClip.timelineDurationMs.coerceAtLeast(EditRules.MIN_TRANSITION_MS)
        val activeKey = current?.presetKey ?: "none"
        val durationMs = (current?.durationMs ?: 500L).coerceIn(EditRules.MIN_TRANSITION_MS, maxMs)

        val options = catalog.map { item ->
            PresetOption(
                key = item.key,
                label = item.label,
                icon = if (item.key == "none") Icons.Filled.Block else Icons.Filled.Animation,
            )
        }

        PresetGridPicker(
            options = options,
            selectedKey = activeKey,
            onSelect = { key ->
                if (key == "none") onClearAnimation(kind) else onSelectAnimation(kind, key, durationMs)
            },
        )

        if (activeKey != "none" && maxMs > EditRules.MIN_TRANSITION_MS) {
            LabeledSliderRow(
                label = "Durasi animasi",
                valueText = "${((durationMs / 100f).roundToInt() / 10f)} dtk",
                value = durationMs.toFloat(),
                valueRange = EditRules.MIN_TRANSITION_MS.toFloat()..maxMs.toFloat(),
                step = 100f,
                onValueChange = { onSelectAnimation(kind, activeKey, it.toLong()) },
            )
        }
    }
}
