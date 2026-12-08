package com.contoh.editor.ui.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.util.UnstableApi
import com.contoh.editor.data.AppGraph
import com.contoh.editor.data.ProjectRepository
import com.contoh.editor.domain.Project
import com.contoh.editor.media.EncoderCapabilities
import com.contoh.editor.media.ExportManager
import com.contoh.editor.media.ExportResolution
import com.contoh.editor.media.ExportService
import com.contoh.editor.media.ExportState
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonVariant
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ExportUi {
    data object Settings : ExportUi
    data class Running(val percent: Int) : ExportUi
    data class Done(val uri: Uri) : ExportUi
    data class Failed(val code: String) : ExportUi
}

@UnstableApi
class ExportViewModel(
    private val appContext: Context,
    private val projectId: String,
    private val repo: ProjectRepository,
    private val manager: ExportManager,
) : ViewModel() {
    val ui: StateFlow<ExportUi> get() = _ui
    private val _ui = MutableStateFlow<ExportUi>(ExportUi.Settings)
    val resolution = MutableStateFlow(ExportResolution.P1080)
    val fps = MutableStateFlow(30)
    val bitrateKbps = MutableStateFlow<Int?>(null)
    val hdrEnabled = MutableStateFlow(false)
    private var job: Job? = null

    fun start() {
        job?.cancel()
        _ui.value = ExportUi.Running(0)
        runCatching { ExportService.updateProgress(appContext, 0) }
        job = viewModelScope.launch {
            val p: Project = repo.load(projectId) ?: run {
                runCatching { ExportService.stop(appContext) }
                _ui.value = ExportUi.Failed("proyek")
                return@launch
            }
            manager.start(p, resolution.value, fps.value, bitrateKbps.value, hdrEnabled.value).collect { s ->
                _ui.value = when (s) {
                    is ExportState.Running -> {
                        runCatching { ExportService.updateProgress(appContext, s.percent) }
                        ExportUi.Running(s.percent)
                    }
                    is ExportState.Done -> {
                        runCatching { ExportService.stop(appContext) }
                        ExportUi.Done(s.galleryUri)
                    }
                    is ExportState.Failed -> {
                        runCatching { ExportService.stop(appContext) }
                        ExportUi.Failed(s.code)
                    }
                }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        runCatching { ExportService.stop(appContext) }
        _ui.value = ExportUi.Settings
    }

    fun back() { _ui.value = ExportUi.Settings }
    override fun onCleared() { job?.cancel() }
}

/** S19 (pengaturan 4K/fps/bitrate/watermark) + S20 (progres dan hasil). */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ExportScreen(projectId: String, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val vm: ExportViewModel = viewModel(
        key = "export-$projectId",
        factory = viewModelFactory {
            initializer { ExportViewModel(ctx.applicationContext, projectId, AppGraph.repo, ExportManager(ctx.applicationContext)) }
        },
    )
    val ui by vm.ui.collectAsState()
    val res by vm.resolution.collectAsState()
    val fps by vm.fps.collectAsState()
    val bitrate by vm.bitrateKbps.collectAsState()
    val hdr by vm.hdrEnabled.collectAsState()

    val caps = remember { EncoderCapabilities.querySupported() }
    val resolutions = remember(caps) {
        ExportResolution.entries.filter { it != ExportResolution.P2160 || caps.supports4k }
    }
    LaunchedEffect(caps) {
        if (!caps.supports4k && res == ExportResolution.P2160) vm.resolution.value = ExportResolution.P1080
        if (fps !in caps.supportedFps) vm.fps.value = caps.supportedFps.lastOrNull() ?: 30
    }

    Column(
        Modifier.fillMaxSize().padding(Spacing.s16).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = ui !is ExportUi.Running) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Tokens.text)
            }
            Text("Ekspor", style = MaterialTheme.typography.titleLarge, color = Tokens.text)
        }
        when (val s = ui) {
            ExportUi.Settings -> {
                Text("Resolusi", style = MaterialTheme.typography.labelLarge, color = Tokens.textMuted)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    resolutions.forEach { r ->
                        AppButton(
                            text = r.label,
                            onClick = { vm.resolution.value = r },
                            variant = if (r == res) ButtonVariant.Primary else ButtonVariant.Secondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (!caps.supports4k) {
                    Text(
                        "Perangkat ini tidak mendukung encoder 4K (2160p).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tokens.textMuted,
                    )
                }

                Text("Kecepatan frame (FPS)", style = MaterialTheme.typography.labelLarge, color = Tokens.textMuted)
                val fpsIdx = caps.supportedFps.indexOf(fps).coerceAtLeast(0)
                SegmentedTabs(
                    options = caps.supportedFps.map { "$it fps" },
                    selectedIndex = fpsIdx,
                    onSelect = { vm.fps.value = caps.supportedFps[it] },
                )

                Text("Bitrate video", style = MaterialTheme.typography.labelLarge, color = Tokens.textMuted)
                val bitrates = listOf<Int?>(null, 8_000, 15_000, 30_000)
                val bitrateLabels = listOf("Otomatis", "8 Mbps", "15 Mbps", "30 Mbps")
                val brIdx = bitrates.indexOf(bitrate).coerceAtLeast(0)
                SegmentedTabs(
                    options = bitrateLabels,
                    selectedIndex = brIdx,
                    onSelect = { vm.bitrateKbps.value = bitrates[it] },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = Spacing.s8)) {
                        Text("Ekspor HDR", style = MaterialTheme.typography.bodyLarge, color = Tokens.text)
                        Text(
                            if (caps.supportsHdr) "Pertahankan rentang dinamis HDR (10-bit HEVC)."
                            else "Perangkat tidak mendukung HDR; otomatis memakai SDR (tone-mapping).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.textMuted,
                        )
                    }
                    Switch(
                        checked = hdr && caps.supportsHdr,
                        enabled = caps.supportsHdr,
                        onCheckedChange = { vm.hdrEnabled.value = it },
                    )
                }

                Text(
                    "Pastikan Anda berhak memakai semua video dan audio di proyek ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tokens.textMuted,
                )
                AppButton("Ekspor", onClick = vm::start, modifier = Modifier.fillMaxWidth())
            }
            is ExportUi.Running -> {
                Text(
                    "Mengekspor… ${s.percent}%",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Tokens.text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth().height(Spacing.s4))
                Text("Proses berjalan di layanan latar. Anda bisa melihat progres di notifikasi.", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
                AppButton("Batal", onClick = vm::cancel, variant = ButtonVariant.Ghost)
            }
            is ExportUi.Done -> {
                Text("Video tersimpan di galeri.", style = MaterialTheme.typography.titleLarge, color = Tokens.success)
                AppButton(
                    "Bagikan",
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, s.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, null))
                    },
                    icon = Icons.Filled.Share,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton("Selesai", onClick = onDone, variant = ButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            }
            is ExportUi.Failed -> {
                Text("Ekspor gagal. Coba lagi atau turunkan resolusi.", style = MaterialTheme.typography.bodyLarge, color = Tokens.danger)
                Text("Kode: ${s.code}", style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted)
                AppButton("Coba lagi", onClick = vm::start, modifier = Modifier.fillMaxWidth())
                AppButton("Ubah pengaturan", onClick = vm::back, variant = ButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
