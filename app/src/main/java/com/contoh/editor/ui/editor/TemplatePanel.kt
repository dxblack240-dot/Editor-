package com.contoh.editor.ui.editor

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.VideoTemplate
import com.contoh.editor.media.VisualCatalog
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens

/** S27: Mesin Template Video Berslot (3 template contoh buatan sendiri). */
@Composable
fun TemplatePanelSheet(
    availableClips: List<Clip>,
    onApplyTemplate: (VideoTemplate) -> Unit,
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
            Text("Template Berslot", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel template", tint = Tokens.text)
            }
        }

        if (availableClips.isEmpty()) {
            Text("Tambahkan minimal 1 video atau foto ke proyek untuk mengisi slot template.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
            return@Column
        }

        VisualCatalog.videoTemplates.forEach { tpl ->
            val totalMs = tpl.slots.sumOf { it.durationMs }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Corners.md))
                    .background(Tokens.surfaceRaised)
                    .padding(Spacing.s12),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                Text(tpl.name, style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                Text(
                    "${tpl.description} (${tpl.slots.size} slot • ${formatTimecode(totalMs)} • ${tpl.aspectW}:${tpl.aspectH})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tokens.textMuted,
                )
                AppButton(
                    text = "Terapkan template",
                    icon = Icons.Filled.ViewCarousel,
                    size = ButtonSize.Sm,
                    onClick = { onApplyTemplate(tpl) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
