package com.contoh.editor.ui.editor

import android.net.Uri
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
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableIntStateOf
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.media.FaceTrackerEngine
import com.contoh.editor.media.ObjectTrackerEngine
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch

/** S26: Panel Pelacakan Objek & Wajah (ML Kit) agar teks atau stiker mengikuti target. */
@Composable
fun TrackingPanelSheet(
    selectedClip: Clip?,
    targetId: String?,
    targetLabel: String,
    onApplyTrackingKeyframes: (targetId: String, keyframes: List<Keyframe>) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var modeIdx by remember { mutableIntStateOf(0) } // 0 = Objek, 1 = Wajah
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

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
            Text("Pelacakan AI", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel pelacakan", tint = Tokens.text)
            }
        }

        if (selectedClip == null || selectedClip.isImage || targetId == null) {
            Text(
                "Pilih satu klip video dan satu teks atau stiker yang ingin mengikuti objek atau wajah.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            return@Column
        }

        SegmentedTabs(
            options = listOf("Objek", "Wajah (ML Kit)"),
            selectedIndex = modeIdx,
            onSelect = { modeIdx = it; statusMsg = null; isError = false },
        )

        Text(
            "Target: $targetLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.text,
        )
        Text(
            if (modeIdx == 1) {
                "Deteksi wajah on-device tiap 0,4 detik untuk menempelkan teks/stiker di wajah utama."
            } else {
                "Batas akurasi: pelacakan memakai deteksi objek tiap 0,5 detik; objek yang bergerak sangat cepat atau tertutup bisa meleset."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.textMuted,
        )

        statusMsg?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = if (isError) Tokens.danger else Tokens.success)
        }

        AppButton(
            text = if (busy) "Melacak…" else if (modeIdx == 1) "Lacak wajah" else "Mulai lacak objek",
            icon = Icons.Filled.CenterFocusStrong,
            loading = busy,
            onClick = {
                busy = true
                statusMsg = null
                isError = false
                scope.launch {
                    val res = if (modeIdx == 1) {
                        FaceTrackerEngine.trackFace(
                            context = ctx,
                            uri = Uri.parse(selectedClip.uri),
                            targetId = targetId,
                            sourceInMs = selectedClip.sourceInMs,
                            sourceOutMs = selectedClip.sourceOutMs,
                        )
                    } else {
                        ObjectTrackerEngine.trackClip(
                            context = ctx,
                            uri = Uri.parse(selectedClip.uri),
                            targetId = targetId,
                            sourceInMs = selectedClip.sourceInMs,
                            sourceOutMs = selectedClip.sourceOutMs,
                        )
                    }
                    busy = false
                    res.onSuccess { kfs ->
                        onApplyTrackingKeyframes(targetId, kfs)
                        statusMsg = "Berhasil membuat ${kfs.size / 2} titik pelacakan."
                    }.onFailure { err ->
                        isError = true
                        statusMsg = err.message ?: "Gagal melacak target."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
