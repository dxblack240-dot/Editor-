package com.contoh.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.contoh.editor.domain.EditRules
import androidx.compose.foundation.horizontalScroll
import com.contoh.editor.domain.TextFontKey
import com.contoh.editor.domain.UserFont
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.FontListPicker
import com.contoh.editor.domain.TextItem
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.ColorSwatchPicker
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

/** S06 (Panel teks) + S07 (Editor gaya teks). Tanpa nilai hex mentah: semua warna dari Tokens. */
@Composable
fun TextPanelSheet(
    textItems: List<TextItem>,
    selectedText: TextItem?,
    currentPositionMs: Long,
    totalDurationMs: Long,
    onSelectText: (String?) -> Unit,
    onAddText: (TextItem) -> Unit,
    onUpdateText: (id: String, content: String, fontKey: String, sizeSp: Float, colorArgb: Int) -> Unit,
    onSetTiming: (id: String, startMs: Long, durationMs: Long) -> Unit,
    userFonts: List<UserFont> = emptyList(),
    fontError: String? = null,
    onImportFont: () -> Unit = {},
    onApplyTemplate: (id: String, templateKey: String, fontKey: String, sizeSp: Float, colorArgb: Int) -> Unit = { _, _, _, _, _ -> },
    onMergeWithNext: (String) -> Unit = {},
    onSplitTextLine: (id: String, splitIdx: Int) -> Unit = { _, _ -> },
    onDeleteText: (String) -> Unit,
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
                if (selectedText == null) "Teks" else "Edit gaya teks",
                style = MaterialTheme.typography.titleLarge,
                color = Tokens.text,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel teks", tint = Tokens.text)
            }
        }

        if (selectedText == null) {
            // S06: Daftar teks & tombol Tambah teks
            AppButton(
                text = "Tambah teks",
                icon = Icons.Filled.Add,
                onClick = {
                    val maxDur = (totalDurationMs - currentPositionMs).coerceAtLeast(EditRules.MIN_TEXT_MS)
                    val newItem = TextItem(
                        content = "Teks baru",
                        startMs = currentPositionMs.coerceAtLeast(0L),
                        durationMs = 3_000L.coerceAtMost(maxDur),
                    )
                    onAddText(newItem)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (textItems.isEmpty()) {
                Text(
                    "Belum ada teks di timeline. Ketuk Tambah teks untuk mulai menulis, lalu seret posisi teks di layar pratinjau.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tokens.textMuted,
                    modifier = Modifier.padding(vertical = Spacing.s8),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    textItems.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Corners.md))
                                .background(Tokens.surfaceRaised)
                                .clickable { onSelectText(item.id) }
                                .padding(Spacing.s12),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                                Text(
                                    item.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Tokens.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${formatTimecode(item.startMs)} • Durasi ${formatTimecode(item.durationMs)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Tokens.textMuted,
                                )
                            }
                            IconButton(onClick = { onDeleteText(item.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus teks", tint = Tokens.danger)
                            }
                        }
                    }
                }
            }
        } else {
            // S07: Editor isi, font, warna, ukuran, durasi & posisi waktu
            var content by remember(selectedText.id, selectedText.content) { mutableStateOf(selectedText.content) }
            var fontKey by remember(selectedText.id, selectedText.fontKey) { mutableStateOf(selectedText.fontKey) }
            var sizeSp by remember(selectedText.id, selectedText.sizeSp) { mutableFloatStateOf(selectedText.sizeSp) }
            var colorArgb by remember(selectedText.id, selectedText.colorArgb) { mutableStateOf(selectedText.colorArgb) }
            var startMs by remember(selectedText.id, selectedText.startMs) { mutableLongStateOf(selectedText.startMs) }
            var durationMs by remember(selectedText.id, selectedText.durationMs) { mutableLongStateOf(selectedText.durationMs) }
            val isBlankError = content.isBlank()

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    if (it.isNotBlank()) onUpdateText(selectedText.id, it, fontKey, sizeSp, colorArgb)
                },
                label = { Text("Isi teks") },
                isError = isBlankError,
                supportingText = if (isBlankError) {
                    { Text("Isi teks tidak boleh kosong", color = Tokens.danger) }
                } else null,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Tokens.accent,
                    unfocusedBorderColor = Tokens.borderInput,
                    errorBorderColor = Tokens.danger,
                    focusedTextColor = Tokens.text,
                    unfocusedTextColor = Tokens.text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Template gaya teks", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                VisualCatalog.textTemplates.forEach { tpl ->
                    AppButton(
                        text = tpl.label,
                        size = ButtonSize.Sm,
                        variant = if (selectedText.templateKey == tpl.key) ButtonVariant.Primary else ButtonVariant.Secondary,
                        onClick = {
                            fontKey = tpl.fontKey
                            sizeSp = tpl.sizeSp
                            colorArgb = tpl.colorArgb
                            onApplyTemplate(selectedText.id, tpl.key, tpl.fontKey, tpl.sizeSp, tpl.colorArgb)
                        },
                    )
                }
            }

            Text("Font (bawaan & lokal .ttf/.otf)", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            val allFonts = TextFontKey.entries.map { it.key to it.label } + userFonts.map { it.id to it.displayName }
            FontListPicker(
                fonts = allFonts,
                selectedKey = fontKey,
                onSelect = { newFontKey ->
                    fontKey = newFontKey
                    if (!isBlankError) onUpdateText(selectedText.id, content, fontKey, sizeSp, colorArgb)
                },
                onImportFont = onImportFont,
                errorText = fontError,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                AppButton(
                    text = "Belah baris",
                    size = ButtonSize.Sm,
                    variant = ButtonVariant.Secondary,
                    enabled = content.trim().length >= 4,
                    onClick = { onSplitTextLine(selectedText.id, content.length / 2) },
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    text = "Gabung berikut",
                    size = ButtonSize.Sm,
                    variant = ButtonVariant.Secondary,
                    enabled = textItems.size >= 2,
                    onClick = { onMergeWithNext(selectedText.id) },
                    modifier = Modifier.weight(1f),
                )
            }

            Text("Warna", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            ColorSwatchPicker(
                selectedColorArgb = colorArgb,
                onSelect = { newArgb ->
                    colorArgb = newArgb
                    if (!isBlankError) onUpdateText(selectedText.id, content, fontKey, sizeSp, colorArgb)
                },
            )

            LabeledSliderRow(
                label = "Ukuran",
                valueText = "${sizeSp.roundToInt()} sp",
                value = sizeSp,
                valueRange = EditRules.MIN_TEXT_SIZE_SP..EditRules.MAX_TEXT_SIZE_SP,
                step = 2f,
                onValueChange = { newSize ->
                    sizeSp = newSize
                    if (!isBlankError) onUpdateText(selectedText.id, content, fontKey, sizeSp, colorArgb)
                },
            )

            val maxStart = (totalDurationMs - EditRules.MIN_TEXT_MS).coerceAtLeast(0L).toFloat()
            if (maxStart > 0f) {
                LabeledSliderRow(
                    label = "Mulai di timeline",
                    valueText = formatTimecode(startMs),
                    value = startMs.toFloat().coerceIn(0f, maxStart),
                    valueRange = 0f..maxStart,
                    step = 250f,
                    onValueChange = { newStart ->
                        startMs = newStart.toLong()
                        onSetTiming(selectedText.id, startMs, durationMs)
                    },
                )
            }

            val maxDur = totalDurationMs.coerceAtLeast(EditRules.MIN_TEXT_MS).toFloat()
            LabeledSliderRow(
                label = "Durasi tampil",
                valueText = formatTimecode(durationMs),
                value = durationMs.toFloat().coerceIn(EditRules.MIN_TEXT_MS.toFloat(), maxDur),
                valueRange = EditRules.MIN_TEXT_MS.toFloat()..maxDur,
                step = 250f,
                onValueChange = { newDur ->
                    durationMs = newDur.toLong()
                    onSetTiming(selectedText.id, startMs, durationMs)
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                AppButton(
                    text = "Hapus",
                    variant = ButtonVariant.Danger,
                    size = ButtonSize.Sm,
                    onClick = { onDeleteText(selectedText.id) },
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    text = "Selesai",
                    size = ButtonSize.Sm,
                    enabled = !isBlankError,
                    onClick = { onSelectText(null) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
