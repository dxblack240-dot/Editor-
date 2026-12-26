package com.contoh.editor.ui.editor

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.contoh.editor.domain.TextItem
import com.contoh.editor.media.AiTone
import com.contoh.editor.media.GeminiAiService
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch

/** Panel AI Studio (Gemini API opsional + fallback AI lokal yang langsung aktif). */
@Composable
fun AiStudioPanelSheet(
    totalDurationMs: Long,
    onApplyCaptions: (List<TextItem>) -> Unit,
    onOpenAutoCut: () -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var topic by remember { mutableStateOf("") }
    var toneIndex by remember { mutableIntStateOf(0) }
    var showKeyConfig by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(GeminiAiService.loadApiKey(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var previewLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var statusText by remember {
        mutableStateOf(if (apiKey.isNotBlank()) "Mode: Gemini Live aktif" else "Mode: AI Lokal siap dipakai (tanpa API key)")
    }

    val tones = AiTone.entries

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
            Text("AI Studio", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showKeyConfig = !showKeyConfig }) {
                    Icon(Icons.Filled.Key, contentDescription = "Pengaturan Gemini API Key", tint = Tokens.accent)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup panel AI Studio", tint = Tokens.text)
                }
            }
        }

        if (showKeyConfig) {
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Gemini API Key (Opsional)") },
                placeholder = { Text("AIza...") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            AppButton(
                text = "Simpan API Key",
                size = ButtonSize.Sm,
                variant = ButtonVariant.Ghost,
                onClick = {
                    GeminiAiService.saveConfig(ctx, apiKey)
                    statusText = if (apiKey.isNotBlank()) "API Key tersimpan • Gemini Live siap" else "API Key kosong • Mode AI Lokal aktif"
                    showKeyConfig = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topik / Ide Video") },
            placeholder = { Text("Contoh: Review kopi susu kekinian") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        SegmentedTabs(
            options = tones.map { it.label },
            selectedIndex = toneIndex,
            onSelect = { toneIndex = it },
        )

        Text(statusText, style = MaterialTheme.typography.bodySmall, color = Tokens.textMuted)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            AppButton(
                text = if (busy) "Membuat…" else "Buat Naskah & Teks",
                icon = Icons.Filled.AutoAwesome,
                loading = busy,
                size = ButtonSize.Sm,
                onClick = {
                    busy = true
                    scope.launch {
                        val result = GeminiAiService.generateScript(
                            topic = topic,
                            tone = tones[toneIndex],
                            apiKey = apiKey,
                        )
                        previewLines = result.lines
                        statusText = "Sumber: ${result.sourceLabel}"
                        busy = false
                    }
                },
                modifier = Modifier.weight(1f),
            )
            AppButton(
                text = "Auto Cut",
                variant = ButtonVariant.Ghost,
                size = ButtonSize.Sm,
                onClick = onOpenAutoCut,
            )
        }

        if (previewLines.isNotEmpty()) {
            previewLines.forEachIndexed { idx, line ->
                Text("${idx + 1}. $line", style = MaterialTheme.typography.bodyMedium, color = Tokens.text)
            }
            AppButton(
                text = "Terapkan ${previewLines.size} Caption ke Timeline",
                size = ButtonSize.Sm,
                onClick = {
                    val items = GeminiAiService.buildTimedCaptions(previewLines, totalDurationMs)
                    if (items.isNotEmpty()) onApplyCaptions(items)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
