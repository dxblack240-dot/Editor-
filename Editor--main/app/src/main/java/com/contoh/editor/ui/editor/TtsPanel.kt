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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.TextItem
import com.contoh.editor.media.AndroidTtsGenerator
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.LabeledSliderRow
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** S12: Panel Text-to-Speech memakai mesin TTS bawaan Android (tanpa suara berlisensi). */
@Composable
fun TtsPanelSheet(
    selectedText: TextItem?,
    currentPositionMs: Long,
    onAddTtsAudio: (AudioItem) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var script by remember(selectedText?.id) { mutableStateOf(selectedText?.content ?: "") }
    var langIdx by remember { mutableIntStateOf(0) }
    val locales = listOf(Locale("id", "ID") to "Indonesia", Locale.US to "Inggris")
    var rate by remember { mutableFloatStateOf(1.0f) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
            Text("Teks ke Suara (TTS)", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup panel TTS", tint = Tokens.text)
            }
        }

        OutlinedTextField(
            value = script,
            onValueChange = { script = it; errorMsg = null },
            label = { Text("Teks yang akan dibacakan") },
            isError = script.isBlank() && errorMsg != null,
            maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Tokens.accent,
                unfocusedBorderColor = Tokens.borderInput,
                focusedTextColor = Tokens.text,
                unfocusedTextColor = Tokens.text,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Suara & bahasa bawaan Android", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
        SegmentedTabs(
            options = locales.map { it.second },
            selectedIndex = langIdx,
            onSelect = { langIdx = it },
        )

        LabeledSliderRow(
            label = "Kecepatan bicara",
            valueText = "${((rate * 10f).roundToInt() / 10f)}x",
            value = rate,
            valueRange = 0.5f..2.0f,
            step = 0.1f,
            onValueChange = { rate = it },
        )

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.danger) }

        AppButton(
            text = if (busy) "Membuat suara…" else "Terapkan ke timeline",
            icon = Icons.Filled.RecordVoiceOver,
            loading = busy,
            enabled = script.isNotBlank(),
            onClick = {
                busy = true
                errorMsg = null
                scope.launch {
                    val res = AndroidTtsGenerator.synthesize(
                        context = ctx,
                        text = script,
                        locale = locales[langIdx].first,
                        speechRate = rate,
                        timelineStartMs = selectedText?.startMs ?: currentPositionMs,
                    )
                    busy = false
                    res.onSuccess { onAddTtsAudio(it) }
                        .onFailure { errorMsg = it.message ?: "Gagal membuat suara TTS." }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
