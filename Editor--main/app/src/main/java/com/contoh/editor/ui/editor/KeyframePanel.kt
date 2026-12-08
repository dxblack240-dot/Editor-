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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.KeyframeEasing
import com.contoh.editor.domain.KeyframeEvaluator
import com.contoh.editor.domain.KeyframeProperty
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.KeyframeTrackBar
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S18: Editor Keyframe animasi (posisi, skala, rotasi, opasitas, volume) dengan interpolasi linear & ease. */
@Composable
fun KeyframePanelSheet(
    targetId: String?,
    targetLabel: String,
    targetDurationMs: Long,
    localTimeMs: Long,
    keyframes: List<Keyframe>,
    onUpsertKeyframe: (Keyframe) -> Unit,
    onDeleteKeyframe: (targetId: String, property: KeyframeProperty, timeMs: Long) -> Unit,
    onClose: () -> Unit,
) {
    var propIdx by remember { mutableIntStateOf(2) } // default SCALE
    val props = KeyframeProperty.entries
    val activeProp = props[propIdx]

    var easingIdx by remember { mutableIntStateOf(0) }
    val easings = KeyframeEasing.entries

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
            Text("Keyframe", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel keyframe", tint = Tokens.text)
            }
        }

        if (targetId == null || targetDurationMs <= 0L) {
            Text(
                "Pilih klip, overlay, stiker, atau audio di timeline terlebih dahulu untuk menambah keyframe.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        Text(
            "$targetLabel • Waktu lokal ${formatTimecode(localTimeMs.coerceIn(0L, targetDurationMs))}",
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.textMuted,
        )

        SegmentedTabs(
            options = props.map { it.label },
            selectedIndex = propIdx,
            onSelect = { propIdx = it },
        )

        val propKeyframes = keyframes.filter { it.targetId == targetId && it.property == activeProp }
        val durFloat = targetDurationMs.coerceAtLeast(1L).toFloat()
        val fractions = propKeyframes.map { (it.timeMs / durFloat).coerceIn(0f, 1f) }
        val curFrac = (localTimeMs / durFloat).coerceIn(0f, 1f)

        KeyframeTrackBar(keyframeFractions = fractions, currentFraction = curFrac)

        val (range, defaultVal, step) = when (activeProp) {
            KeyframeProperty.POS_X, KeyframeProperty.POS_Y -> Triple(0f..1f, 0.5f, 0.05f)
            KeyframeProperty.SCALE -> Triple(0.2f..3.0f, 1.0f, 0.1f)
            KeyframeProperty.ROTATION -> Triple(-180f..180f, 0f, 5f)
            KeyframeProperty.OPACITY -> Triple(0f..1f, 1.0f, 0.05f)
            KeyframeProperty.VOLUME -> Triple(0f..2f, 1.0f, 0.1f)
        }
        val evaluated = KeyframeEvaluator.evaluate(keyframes, targetId, activeProp, localTimeMs, defaultVal)
        var sliderVal by remember(targetId, activeProp, localTimeMs, evaluated) { mutableFloatStateOf(evaluated) }

        LabeledSliderRow(
            label = activeProp.label,
            valueText = if (activeProp == KeyframeProperty.ROTATION) "${sliderVal.roundToInt()}°" else "${(sliderVal * 100f).roundToInt()}%",
            value = sliderVal.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            step = step,
            onValueChange = { sliderVal = it },
        )

        Text("Interpolasi", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
        SegmentedTabs(
            options = easings.map { it.label },
            selectedIndex = easingIdx,
            onSelect = { easingIdx = it },
        )

        val clampedTime = localTimeMs.coerceIn(0L, targetDurationMs)
        val hasAtCurrent = propKeyframes.any { kotlin.math.abs(it.timeMs - clampedTime) <= 50L }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            AppButton(
                text = if (hasAtCurrent) "Perbarui keyframe" else "Tambah keyframe",
                icon = Icons.Filled.Add,
                size = ButtonSize.Sm,
                onClick = {
                    onUpsertKeyframe(
                        Keyframe(
                            targetId = targetId,
                            property = activeProp,
                            timeMs = clampedTime,
                            value = sliderVal,
                            easing = easings[easingIdx],
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            if (hasAtCurrent) {
                val nearest = propKeyframes.minByOrNull { kotlin.math.abs(it.timeMs - clampedTime) }
                if (nearest != null) {
                    AppButton(
                        text = "Hapus",
                        icon = Icons.Filled.Delete,
                        variant = ButtonVariant.Danger,
                        size = ButtonSize.Sm,
                        onClick = { onDeleteKeyframe(targetId, activeProp, nearest.timeMs) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
