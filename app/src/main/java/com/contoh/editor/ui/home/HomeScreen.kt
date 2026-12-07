package com.contoh.editor.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import com.contoh.editor.media.MediaImporter
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch

/** S01 (beranda) + S02 (pemilih media multi-pilih video dan foto lewat Photo Picker sistem). */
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

    Column(
        Modifier.fillMaxSize().padding(Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text("Proyek", style = MaterialTheme.typography.headlineMedium, color = Tokens.text)
        error?.let {
            Text(it, color = Tokens.danger, style = MaterialTheme.typography.bodyMedium)
        }
        if (projects.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Filled.VideoLibrary,
                    contentDescription = null,
                    tint = Tokens.textMuted,
                    modifier = Modifier.size(48.dp),
                )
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
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                items(projects, key = { it.id }) { p ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { onOpenProject(p.id) }
                            .padding(vertical = Spacing.s12),
                    ) {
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
        }
        AppButton(
            text = if (importing) "Memuat media…" else "Mulai proyek",
            onClick = pickMedia,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.Add,
            loading = importing,
        )
    }
}
