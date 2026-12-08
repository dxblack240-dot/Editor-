package com.contoh.editor.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.contoh.editor.R
import com.contoh.editor.ui.theme.Corners
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.contoh.editor.data.AppGraph
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.ProjectSummary
import com.contoh.editor.media.MediaImporter
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch

/** S01 (beranda, tampilan baru: sampul + daftar proyek berbentuk kartu; desain dari design-system/editor/MASTER.md) + S02 (pemilih media multi-pilih video dan foto lewat Photo Picker sistem). */
@Composable
fun HomeScreen(onOpenProject: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = AppGraph.repo
    val projects by repo.observeAll().collectAsState(initial = emptyList())
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        error = null
        scope.launch {
            val clips = uris.mapNotNull { MediaImporter.inspect(ctx, it) }
            importing = false
            if (clips.isEmpty()) {
                error = "Media yang dipilih tidak bisa dibaca. Coba pilih video atau foto lain."
                return@launch
            }
            val failedCount = uris.size - clips.size
            if (failedCount > 0) {
                error = "$failedCount file tidak bisa dibaca dan dilewati."
            }
            val p = Project(name = "Proyek ${projects.size + 1}", clips = clips)
            repo.save(p)
            onOpenProject(p.id)
        }
    }
    val pickMedia = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxSize().widthIn(max = 640.dp).padding(Spacing.s16),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            CoverHeader()
            error?.let {
                Text(it, color = Tokens.danger, style = MaterialTheme.typography.bodyMedium)
            }
            if (projects.isEmpty()) {
                EmptyState(Modifier.weight(1f).fillMaxWidth())
            } else {
                Text(
                    "Proyek terbaru",
                    style = MaterialTheme.typography.titleLarge,
                    color = Tokens.text,
                    modifier = Modifier.semantics { heading() },
                )
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    items(projects, key = { it.id }) { p -> ProjectCard(p, onClick = { onOpenProject(p.id) }) }
                }
            }
            AppButton(
                text = if (importing) "Memuat media…" else "Mulai proyek",
                onClick = pickMedia,
                modifier = Modifier.fillMaxWidth(),
                size = ButtonSize.Lg,
                icon = Icons.Filled.Add,
                loading = importing,
            )
        }
    }
}

/** Sampul beranda: logo E + nama + satu kalimat nilai. Teks tetap di atas permukaan gelap (kontras >= 4,5:1). */
@Composable
private fun CoverHeader() {
    val shape = RoundedCornerShape(Corners.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Tokens.accent.copy(alpha = 0.22f).compositeOver(Tokens.surface),
                        Tokens.accentAlt.copy(alpha = 0.22f).compositeOver(Tokens.surface),
                    ),
                ),
            )
            .padding(Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null, // dekoratif: nama aplikasi sudah tertulis di sebelahnya
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(Corners.md)).background(Tokens.bg),
        )
        Spacer(Modifier.width(Spacing.s16))
        Column(Modifier.weight(1f)) {
            Text(
                "Editor",
                style = MaterialTheme.typography.headlineMedium,
                color = Tokens.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Sunting video dari ponsel: potong, beri teks, atur suara, lalu ekspor.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.text,
            )
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(80.dp).clip(RoundedCornerShape(Corners.pill)).background(Tokens.surfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Tokens.accent, modifier = Modifier.size(40.dp))
        }
        Text(
            "Belum ada proyek.",
            style = MaterialTheme.typography.titleLarge,
            color = Tokens.text,
            modifier = Modifier.padding(top = Spacing.s16),
        )
        Text(
            "Pilih video atau foto dari galeri untuk mulai menyunting.",
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.textMuted,
            modifier = Modifier.padding(vertical = Spacing.s8),
        )
    }
}

@Composable
private fun ProjectCard(p: ProjectSummary, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Corners.md)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchMin + Spacing.s16)
            .clip(shape)
            .background(Tokens.surface)
            .clickable(onClickLabel = "Buka proyek ${p.name}", role = Role.Button, onClick = onClick)
            .padding(Spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(Corners.sm))
                .background(Tokens.trackVideo),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Movie, contentDescription = null, tint = Tokens.text, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(Spacing.s12))
        Column(Modifier.weight(1f)) {
            Text(
                p.name,
                style = MaterialTheme.typography.bodyLarge,
                color = Tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                formatTimecode(p.durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
        }
    }
}
