package com.contoh.editor.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.media.VoiceoverRecorder
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.MicLevelMeter
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.TimecodeStyle
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.delay

/** S11: Perekam voiceover mikrofon dengan indikator level dan penanganan izin. */
@Composable
fun VoiceoverPanelSheet(
    currentPositionMs: Long,
    onAddVoiceover: (AudioItem) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val recorder = remember { VoiceoverRecorder(ctx) }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }

    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permDenied by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        permDenied = !granted
    }

    var recording by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(recording) {
        if (recording) {
            val start = System.currentTimeMillis()
            while (recording) {
                level = recorder.readAmplitude()
                elapsedMs = System.currentTimeMillis() - start
                delay(80)
            }
        } else {
            level = 0f
            elapsedMs = 0L
        }
    }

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
            Text("Voiceover", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = { recorder.cancel(); onClose() }) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel voiceover", tint = Tokens.text)
            }
        }

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.danger) }

        if (!hasPerm) {
            Text(
                "Untuk merekam suara, izinkan akses mikrofon pada aplikasi ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.textMuted,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                AppButton(
                    text = "Izinkan mikrofon",
                    icon = Icons.Filled.Mic,
                    onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    modifier = Modifier.weight(1f),
                )
                if (permDenied) {
                    AppButton(
                        text = "Buka pengaturan",
                        variant = ButtonVariant.Secondary,
                        onClick = {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", ctx.packageName, null)),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            return@Column
        }

        MicLevelMeter(level = level)
        Text(
            if (recording) "Merekam: ${formatTimecode(elapsedMs)}" else "Siap merekam mulai posisi ${formatTimecode(currentPositionMs)}",
            style = TimecodeStyle,
            color = if (recording) Tokens.accent else Tokens.textMuted,
        )

        if (!recording) {
            AppButton(
                text = "Mulai rekam",
                icon = Icons.Filled.Mic,
                onClick = {
                    errorMsg = null
                    recorder.start()
                        .onSuccess { recording = true }
                        .onFailure { errorMsg = it.message ?: "Gagal memulai perekam mikrofon." }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                AppButton(
                    text = "Batal",
                    variant = ButtonVariant.Ghost,
                    size = ButtonSize.Sm,
                    onClick = { recorder.cancel(); recording = false },
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    text = "Stop & Simpan",
                    icon = Icons.Filled.Stop,
                    variant = ButtonVariant.Danger,
                    size = ButtonSize.Sm,
                    onClick = {
                        recording = false
                        val item = recorder.stopAndBuild(currentPositionMs)
                        if (item == null) {
                            errorMsg = "Rekaman kosong atau gagal disimpan."
                        } else {
                            onAddVoiceover(item)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
