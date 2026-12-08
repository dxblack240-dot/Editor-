package com.contoh.editor.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.ProBadge
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.components.ToolButton
import com.contoh.editor.ui.theme.AppTheme
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.TimecodeStyle
import com.contoh.editor.ui.theme.Tokens

// Layar uji untuk memeriksa design system. Pasang sebagai rute debug "design" dan lihat di HP.
// Pemeriksaan visual: bandingkan dengan components.md; semua teks harus terbaca jelas.
@Composable
fun DesignGallery() {
    AppTheme {
        Column(
            Modifier
                .fillMaxSize()
                .background(Tokens.bg)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.s16),
            verticalArrangement = Arrangement.spacedBy(Spacing.s24),
        ) {
            Section("Warna (peran)") {
                val swatches = listOf(
                    "bg" to Tokens.bg, "surface" to Tokens.surface, "surface-raised" to Tokens.surfaceRaised,
                    "border" to Tokens.border, "border-input" to Tokens.borderInput, "accent" to Tokens.accent,
                    "danger" to Tokens.danger, "success" to AppTheme.colors.success, "warning" to AppTheme.colors.warning,
                    "premium" to AppTheme.colors.premium, "track-video" to AppTheme.colors.trackVideo,
                    "track-overlay" to AppTheme.colors.trackOverlay, "track-text" to AppTheme.colors.trackText,
                    "track-audio" to AppTheme.colors.trackAudio,
                )
                swatches.forEach { (name, color) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(Corners.sm))
                                .background(color),
                        )
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Section("Tipografi") {
                Text("Display 40", style = MaterialTheme.typography.displaySmall)
                Text("Judul besar 28", style = MaterialTheme.typography.headlineMedium)
                Text("Judul 20", style = MaterialTheme.typography.titleLarge)
                Text("Isi 16: potong, susun, ekspor.", style = MaterialTheme.typography.bodyLarge)
                Text("Isi kecil 14: teks bantu", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
                Text("Label 12", style = MaterialTheme.typography.labelSmall)
                Text("00:12.480 / 01:05.000", style = TimecodeStyle)
            }
            Section("Tombol") {
                ButtonVariant.entries.forEach { v ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        AppButton("Ekspor", onClick = {}, variant = v)
                        AppButton("Nonaktif", onClick = {}, variant = v, enabled = false)
                        AppButton("Proses", onClick = {}, variant = v, loading = true)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    ButtonSize.entries.forEach { s -> AppButton(s.name, onClick = {}, size = s, icon = Icons.Filled.Add) }
                }
            }
            Section("Toolbar bawah") {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    ToolButton(Icons.Filled.ContentCut, "Potong", onClick = {})
                    ToolButton(Icons.Filled.TextFields, "Teks", onClick = {}, selected = true)
                    ToolButton(Icons.Filled.MusicNote, "Audio", onClick = {})
                    ToolButton(Icons.Filled.AutoAwesome, "Efek", onClick = {}, locked = true)
                    ToolButton(Icons.Filled.Tune, "Filter", onClick = {})
                    ToolButton(Icons.Filled.Speed, "Kecepatan", onClick = {})
                    ToolButton(Icons.Filled.Delete, "Hapus", onClick = {}, enabled = false)
                }
            }
            Section("Tab dan lencana") {
                var tab by remember { mutableIntStateOf(0) }
                SegmentedTabs(listOf("Baru", "Gaya", "Teks otomatis"), tab, { tab = it })
                ProBadge()
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Tokens.accent)
        content()
    }
}
