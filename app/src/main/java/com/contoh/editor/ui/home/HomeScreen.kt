package com.contoh.editor.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.contoh.editor.R
import com.contoh.editor.data.AppGraph
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.ProjectSummary
import com.contoh.editor.media.MediaImporter
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch

/** S01 (beranda studio modern + hapus proyek + pemilih media multi-pilih). */
@Composable
fun HomeScreen(onOpenProject: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = AppGraph.repo
    val projects by repo.observeAll().collectAsState(initial = emptyList())
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }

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
            val nextNum = (projects.size + 1)
            val p = Project(name = "Proyek $nextNum", clips = clips)
            repo.save(p)
            onOpenProject(p.id)
        }
    }
    val pickMedia = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tokens.bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(Spacing.s16),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            CoverHeader(projectCount = projects.size)

            error?.let {
                Surface(
                    shape = RoundedCornerShape(Corners.md),
                    color = Tokens.danger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Tokens.danger.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        it,
                        color = Tokens.danger,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.s12),
                    )
                }
            }

            if (projects.isEmpty()) {
                EmptyState(Modifier.weight(1f).fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Proyek terbaru",
                        style = MaterialTheme.typography.titleLarge,
                        color = Tokens.text,
                        modifier = Modifier.semantics { heading() },
                    )
                    Surface(
                        shape = RoundedCornerShape(Corners.pill),
                        color = Tokens.surfaceRaised,
                        border = BorderStroke(1.dp, Tokens.border),
                    ) {
                        Text(
                            "${projects.size} tersimpan",
                            style = MaterialTheme.typography.labelSmall,
                            color = Tokens.textMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s12),
                ) {
                    items(
                        items = projects,
                        key = { it.id },
                        contentType = { "project_card" },
                    ) { p ->
                        ProjectCard(
                            p = p,
                            onClick = { onOpenProject(p.id) },
                            onDeleteClick = { deleteTarget = p },
                        )
                    }
                }
            }

            AppButton(
                text = if (importing) "Memuat media…" else "Mulai proyek baru",
                onClick = pickMedia,
                modifier = Modifier.fillMaxWidth(),
                size = ButtonSize.Lg,
                icon = Icons.Filled.Add,
                loading = importing,
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = Tokens.surfaceRaised,
            title = {
                Text("Hapus proyek?", color = Tokens.text)
            },
            text = {
                Text(
                    "Proyek \"${target.name}\" akan dihapus permanen dari daftar proyek Anda.",
                    color = Tokens.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val idToDelete = target.id
                        deleteTarget = null
                        scope.launch { repo.delete(idToDelete) }
                    },
                ) {
                    Text("Hapus", color = Tokens.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Batal", color = Tokens.text)
                }
            },
        )
    }
}

@Composable
private fun CoverHeader(projectCount: Int) {
    val shape = RoundedCornerShape(Corners.lg)
    Surface(
        shape = shape,
        color = Tokens.surface,
        border = BorderStroke(1.dp, Tokens.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Tokens.accent.copy(alpha = 0.20f).compositeOver(Tokens.surface),
                            Tokens.accentAlt.copy(alpha = 0.16f).compositeOver(Tokens.surface),
                        ),
                    ),
                )
                .padding(Spacing.s16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(Corners.md))
                    .background(Tokens.bg)
                    .border(1.dp, Tokens.accent.copy(alpha = 0.45f), RoundedCornerShape(Corners.md)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                )
            }
            Spacer(Modifier.width(Spacing.s16))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Studio Editor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Tokens.text,
                        modifier = Modifier.semantics { heading() },
                    )
                    Surface(
                        shape = RoundedCornerShape(Corners.pill),
                        color = Tokens.accent.copy(alpha = 0.18f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = Tokens.accent, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PRO", style = MaterialTheme.typography.labelSmall, color = Tokens.accent)
                        }
                    }
                }
                Text(
                    "Potong, jedag-jedug, filter real-time, teks, dan ekspor HD langsung dari ponsel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tokens.textMuted,
                )
            }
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
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Tokens.accent.copy(alpha = 0.22f).compositeOver(Tokens.surfaceRaised),
                            Tokens.accentAlt.copy(alpha = 0.22f).compositeOver(Tokens.surfaceRaised),
                        ),
                    ),
                )
                .border(1.dp, Tokens.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Tokens.accent, modifier = Modifier.size(40.dp))
        }
        Text(
            "Belum ada proyek",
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
private fun ProjectCard(
    p: ProjectSummary,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Corners.md)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120),
        label = "project_card_scale",
    )

    Surface(
        shape = shape,
        color = Tokens.surface,
        border = BorderStroke(1.dp, Tokens.border),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = "Buka proyek ${p.name}",
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchMin + Spacing.s16)
                .padding(horizontal = Spacing.s12, vertical = Spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(Corners.sm))
                    .background(
                        Brush.linearGradient(
                            listOf(Tokens.trackVideo, Tokens.accentAlt.copy(alpha = 0.45f).compositeOver(Tokens.trackVideo)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = Tokens.text, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(Spacing.s12))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    p.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Tokens.accent, modifier = Modifier.size(14.dp))
                    Text(
                        formatTimecode(p.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = Tokens.textMuted,
                    )
                }
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Hapus proyek ${p.name}",
                    tint = Tokens.danger,
                )
            }
        }
    }
}
