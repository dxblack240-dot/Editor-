package com.contoh.editor.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.TemplateCategory
import com.contoh.editor.domain.VideoTemplate
import com.contoh.editor.media.TemplateCatalog
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens

private enum class QuickFilter(val label: String) {
    ALL("Semua"),
    POPULAR("Populer"),
    NEW("Terbaru"),
    FAVORITE("Favorit"),
}

/** S27: Galeri Template Profesional 8 Kategori + Pencarian, Favorit, dan Pratinjau Slot. */
@Composable
fun TemplatePanelSheet(
    availableClips: List<Clip>,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onApplyTemplate: (VideoTemplate) -> Unit,
    onClose: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var quickFilter by remember { mutableStateOf(QuickFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var previewingId by remember { mutableStateOf<String?>(null) }

    val filteredTemplates = remember(searchQuery, quickFilter, selectedCategory, favoriteIds) {
        val q = searchQuery.trim().lowercase()
        TemplateCatalog.all.filter { tpl ->
            val matchCat = selectedCategory == null || tpl.category == selectedCategory
            val matchQuick = when (quickFilter) {
                QuickFilter.ALL -> true
                QuickFilter.POPULAR -> tpl.isPopular
                QuickFilter.NEW -> tpl.isNew
                QuickFilter.FAVORITE -> tpl.id in favoriteIds
            }
            val matchQuery = q.isEmpty() ||
                tpl.name.lowercase().contains(q) ||
                tpl.description.lowercase().contains(q) ||
                tpl.category.label.lowercase().contains(q)
            matchCat && matchQuick && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = Sizes.sheetMaxHeight)
            .background(Tokens.surface)
            .padding(horizontal = Spacing.s16, vertical = Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Template (${filteredTemplates.size})", style = MaterialTheme.typography.titleMedium, color = Tokens.text)
                Text(
                    if (availableClips.isEmpty()) "Tambahkan klip untuk menerapkan template"
                    else "${availableClips.size} media siap dipetakan ke slot",
                    style = MaterialTheme.typography.labelSmall,
                    color = Tokens.textMuted,
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel template", tint = Tokens.text)
            }
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Corners.md))
                .background(Tokens.surfaceRaised)
                .border(1.dp, Tokens.border, RoundedCornerShape(Corners.md))
                .padding(horizontal = Spacing.s12, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Tokens.textMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(Spacing.s8))
            Box(Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Cari template (Cinematic, Jedag Jedug, Gaming...)", style = MaterialTheme.typography.bodySmall, color = Tokens.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Tokens.text),
                    cursorBrush = SolidColor(Tokens.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Hapus pencarian",
                    tint = Tokens.textMuted,
                    modifier = Modifier.size(16.dp).clickable { searchQuery = "" },
                )
            }
        }

        // Quick filter chips (Semua, Populer, Terbaru, Favorit)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickFilter.entries.forEach { qf ->
                val selected = quickFilter == qf
                val label = if (qf == QuickFilter.FAVORITE && favoriteIds.isNotEmpty()) "${qf.label} (${favoriteIds.size})" else qf.label
                Surface(
                    shape = RoundedCornerShape(Corners.pill),
                    color = if (selected) Tokens.accent.copy(alpha = 0.22f) else Tokens.surfaceRaised,
                    border = BorderStroke(1.dp, if (selected) Tokens.accent else Tokens.border),
                    modifier = Modifier.clickable { quickFilter = qf },
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) Tokens.accent else Tokens.textMuted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // 8 Category tabs
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CategoryChip("Semua Kategori", selected = selectedCategory == null) { selectedCategory = null }
            TemplateCategory.entries.forEach { cat ->
                CategoryChip(cat.label, selected = selectedCategory == cat) { selectedCategory = cat }
            }
        }

        if (filteredTemplates.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s16),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Tidak ada template yang cocok dengan filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Tokens.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
                contentPadding = PaddingValues(bottom = Spacing.s8),
            ) {
                items(filteredTemplates, key = { it.id }) { tpl ->
                    TemplateCard(
                        tpl = tpl,
                        isFavorite = tpl.id in favoriteIds,
                        isExpanded = previewingId == tpl.id,
                        canApply = availableClips.isNotEmpty(),
                        onToggleFavorite = { onToggleFavorite(tpl.id) },
                        onTogglePreview = { previewingId = if (previewingId == tpl.id) null else tpl.id },
                        onApply = { onApplyTemplate(tpl) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(Corners.sm),
        color = if (selected) Tokens.text.copy(alpha = 0.14f) else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) Tokens.text.copy(alpha = 0.45f) else Tokens.border),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Tokens.text else Tokens.textMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TemplateCard(
    tpl: VideoTemplate,
    isFavorite: Boolean,
    isExpanded: Boolean,
    canApply: Boolean,
    onToggleFavorite: () -> Unit,
    onTogglePreview: () -> Unit,
    onApply: () -> Unit,
) {
    val totalMs = tpl.slots.sumOf { it.durationMs }
    val accent = Color(tpl.accentColorHex)
    val isJedagJedug = tpl.category == TemplateCategory.JEDAG_JEDUG || tpl.beatSyncBpm != null

    Surface(
        shape = RoundedCornerShape(Corners.md),
        color = Tokens.surfaceRaised,
        border = BorderStroke(1.dp, if (isExpanded) accent.copy(alpha = 0.8f) else Tokens.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.s8),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Visual thumbnail preview (aspect-aware)
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 74.dp)
                        .clip(RoundedCornerShape(Corners.sm))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.45f), Color(0xFF111827))
                            )
                        )
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(Corners.sm)),
                    contentAlignment = Alignment.Center,
                ) {
                    val ratio = (tpl.aspectW.toFloat() / tpl.aspectH.coerceAtLeast(1)).coerceIn(0.45f, 1.8f)
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .fillMaxWidth(if (ratio >= 1f) 0.9f else 0.72f)
                            .aspectRatio(ratio)
                            .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${tpl.aspectW}:${tpl.aspectH}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Metadata & Badges
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            tpl.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (tpl.isPopular) {
                            BadgePill("POPULER", Tokens.accent)
                        } else if (tpl.isNew) {
                            BadgePill("BARU", Color(0xFF10B981))
                        }
                    }
                    Text(
                        tpl.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Tokens.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${tpl.slots.size} slot • ${formatTimecode(totalMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                        if (isJedagJedug && tpl.beatSyncBpm != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bolt, null, tint = accent, modifier = Modifier.size(12.dp))
                                Text("${tpl.beatSyncBpm} BPM", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                    }
                }

                // Actions: Favorite & Preview toggle
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                        Icon(
                            if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorit template",
                            tint = if (isFavorite) Tokens.accent else Tokens.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onTogglePreview, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = "Pratinjau detail template",
                            tint = if (isExpanded) accent else Tokens.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Pre-apply detail preview
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Corners.sm))
                        .background(Tokens.surface.copy(alpha = 0.7f))
                        .padding(Spacing.s8),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Pratinjau Konfigurasi (${tpl.category.label})",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val specs = buildList {
                        tpl.filterKey?.let { add("Filter: $it") }
                        tpl.effectKey?.let { add("Efek: $it") }
                        tpl.transitionKey?.let { add("Transisi: $it") }
                        tpl.animInKey?.let { add("Animasi: $it") }
                        if (tpl.speed != 1.0f) add("Kecepatan: ${tpl.speed}x")
                        tpl.defaultText?.let { add("Teks: \"$it\"") }
                    }.joinToString(" • ")
                    if (specs.isNotEmpty()) {
                        Text(specs, style = MaterialTheme.typography.labelSmall, color = Tokens.textMuted)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        tpl.slots.forEach { slot ->
                            Surface(
                                shape = RoundedCornerShape(Corners.sm),
                                color = accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                            ) {
                                Text(
                                    "${slot.label} (${slot.durationMs / 1000f}s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Tokens.text,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            AppButton(
                text = if (canApply) "Terapkan Template" else "Tambahkan Media Dulu",
                icon = if (tpl.isPopular) Icons.Filled.Star else Icons.Filled.ViewCarousel,
                size = ButtonSize.Sm,
                enabled = canApply,
                onClick = onApply,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(Corners.pill),
        color = color.copy(alpha = 0.2f),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}
