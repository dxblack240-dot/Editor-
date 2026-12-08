package com.contoh.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EditRules
import com.contoh.editor.domain.StickerItem
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.TransformControlsPanel
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens

/** Panel Stiker (gestur + durasi) dan Overlay (posisi, skala, rotasi, opasitas). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StickerPanelSheet(
    selectedSticker: StickerItem?,
    totalDurationMs: Long,
    onAddSticker: (String) -> Unit,
    onTransformSticker: (id: String, scale: Float, rotationDeg: Float) -> Unit,
    onSetStickerTiming: (id: String, startMs: Long, durationMs: Long) -> Unit,
    onDeleteSticker: (String) -> Unit,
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
            Text(
                if (selectedSticker == null) "Stiker" else "Atur stiker",
                style = MaterialTheme.typography.titleLarge,
                color = Tokens.text,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel stiker", tint = Tokens.text)
            }
        }

        if (selectedSticker == null) {
            Text(
                "Pilih stiker buatan sendiri, lalu seret, cubit, atau putar langsung di layar pratinjau.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                VisualCatalog.stickers.forEach { st ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Corners.md))
                            .background(Tokens.surfaceRaised)
                            .clickable { onAddSticker(st.key) }
                            .padding(Spacing.s12),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(st.key, fontSize = 28.sp)
                        Text(st.label, style = MaterialTheme.typography.labelSmall, color = Tokens.textMuted)
                    }
                }
            }
        } else {
            TransformControlsPanel(
                scale = selectedSticker.scale,
                rotationDeg = selectedSticker.rotationDeg,
                opacity = null,
                onScaleChange = { onTransformSticker(selectedSticker.id, it, selectedSticker.rotationDeg) },
                onRotationChange = { onTransformSticker(selectedSticker.id, selectedSticker.scale, it) },
            )
            val maxStart = (totalDurationMs - EditRules.MIN_STICKER_MS).coerceAtLeast(0L).toFloat()
            if (maxStart > 0f) {
                LabeledSliderRow(
                    label = "Mulai di timeline",
                    valueText = formatTimecode(selectedSticker.startMs),
                    value = selectedSticker.startMs.toFloat().coerceIn(0f, maxStart),
                    valueRange = 0f..maxStart,
                    step = 250f,
                    onValueChange = { onSetStickerTiming(selectedSticker.id, it.toLong(), selectedSticker.durationMs) },
                )
            }
            val maxDur = totalDurationMs.coerceAtLeast(EditRules.MIN_STICKER_MS).toFloat()
            LabeledSliderRow(
                label = "Durasi tampil",
                valueText = formatTimecode(selectedSticker.durationMs),
                value = selectedSticker.durationMs.toFloat().coerceIn(EditRules.MIN_STICKER_MS.toFloat(), maxDur),
                valueRange = EditRules.MIN_STICKER_MS.toFloat()..maxDur,
                step = 250f,
                onValueChange = { onSetStickerTiming(selectedSticker.id, selectedSticker.startMs, it.toLong()) },
            )
            AppButton(
                text = "Hapus stiker",
                variant = ButtonVariant.Danger,
                size = ButtonSize.Sm,
                onClick = { onDeleteSticker(selectedSticker.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun OverlayPanelSheet(
    selectedOverlay: Clip?,
    totalDurationMs: Long,
    onPickOverlayMedia: () -> Unit,
    onTransformOverlay: (id: String, scale: Float, rotationDeg: Float, opacity: Float) -> Unit,
    onSetOverlayStart: (id: String, startMs: Long) -> Unit,
    onDeleteOverlay: (String) -> Unit,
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
            Text("Overlay", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel overlay", tint = Tokens.text)
            }
        }

        AppButton(
            text = "Tambah overlay video/foto",
            icon = Icons.Filled.AddPhotoAlternate,
            onClick = onPickOverlayMedia,
            modifier = Modifier.fillMaxWidth(),
        )

        if (selectedOverlay == null) {
            Text(
                "Tambahkan video atau foto di atas video utama, lalu ketuk item di track overlay untuk mengatur posisi, skala, rotasi, dan opasitas.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
        } else {
            TransformControlsPanel(
                scale = selectedOverlay.scale,
                rotationDeg = selectedOverlay.rotationDeg,
                opacity = selectedOverlay.opacity,
                onScaleChange = { onTransformOverlay(selectedOverlay.id, it, selectedOverlay.rotationDeg, selectedOverlay.opacity) },
                onRotationChange = { onTransformOverlay(selectedOverlay.id, selectedOverlay.scale, it, selectedOverlay.opacity) },
                onOpacityChange = { onTransformOverlay(selectedOverlay.id, selectedOverlay.scale, selectedOverlay.rotationDeg, it) },
            )
            val maxStart = totalDurationMs.coerceAtLeast(100L).toFloat()
            LabeledSliderRow(
                label = "Posisi mulai",
                valueText = formatTimecode(selectedOverlay.timelineStartMs ?: 0L),
                value = (selectedOverlay.timelineStartMs ?: 0L).toFloat().coerceIn(0f, maxStart),
                valueRange = 0f..maxStart,
                step = 250f,
                onValueChange = { onSetOverlayStart(selectedOverlay.id, it.toLong()) },
            )
            AppButton(
                text = "Hapus overlay",
                variant = ButtonVariant.Danger,
                size = ButtonSize.Sm,
                onClick = { onDeleteOverlay(selectedOverlay.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
