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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipEffect
import com.contoh.editor.domain.EditRules
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.PresetGridPicker
import com.contoh.editor.ui.components.PresetOption
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S15: Picker transisi antar dua klip di timeline (min 8 preset orisinal + durasi). */
@Composable
fun TransitionPanelSheet(
    clipA: Clip?,
    clipB: Clip?,
    currentTransition: ClipEffect?,
    onSelectTransition: (presetKey: String, durationMs: Long) -> Unit,
    onClearTransition: () -> Unit,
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
            Text("Transisi", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel transisi", tint = Tokens.text)
            }
        }

        if (clipA == null || clipB == null) {
            Text(
                "Transisi membutuhkan dua klip yang bersebelahan di track utama.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        val maxMs = minOf(clipA.timelineDurationMs, clipB.timelineDurationMs, EditRules.MAX_TRANSITION_MS)
            .coerceAtLeast(EditRules.MIN_TRANSITION_MS)
        val activeKey = currentTransition?.presetKey ?: "none"
        val durationMs = (currentTransition?.durationMs ?: 500L).coerceIn(EditRules.MIN_TRANSITION_MS, maxMs)

        val options = VisualCatalog.transitions.map { item ->
            PresetOption(
                key = item.key,
                label = item.label,
                icon = if (item.key == "none") Icons.Filled.Block else Icons.Filled.CompareArrows,
            )
        }

        PresetGridPicker(
            options = options,
            selectedKey = activeKey,
            onSelect = { key ->
                if (key == "none") onClearTransition() else onSelectTransition(key, durationMs)
            },
        )

        if (activeKey != "none" && maxMs > EditRules.MIN_TRANSITION_MS) {
            LabeledSliderRow(
                label = "Durasi transisi",
                valueText = "${((durationMs / 100f).roundToInt() / 10f)} dtk",
                value = durationMs.toFloat(),
                valueRange = EditRules.MIN_TRANSITION_MS.toFloat()..maxMs.toFloat(),
                step = 100f,
                onValueChange = { onSelectTransition(activeKey, it.toLong()) },
            )
        }
    }
}
