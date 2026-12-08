package com.contoh.editor.ui.editor

import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.contoh.editor.data.AppGraph
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.ClipMotion
import com.contoh.editor.domain.SpeedCurve
import com.contoh.editor.domain.EditRules
import com.contoh.editor.domain.EffectKind
import com.contoh.editor.domain.KeyframeEvaluator
import com.contoh.editor.domain.KeyframeProperty
import com.contoh.editor.domain.StickerItem
import com.contoh.editor.domain.TextFontKey
import com.contoh.editor.domain.TrackKind
import com.contoh.editor.media.AudioExtractor
import com.contoh.editor.media.EffectSpecMapper
import com.contoh.editor.media.ExtractAudioResult
import com.contoh.editor.media.FontImporter
import com.contoh.editor.media.MediaImporter
import com.contoh.editor.media.WhisperAbiCheck
import com.contoh.editor.ui.components.AppButton
import com.contoh.editor.ui.components.ButtonSize
import com.contoh.editor.ui.components.SegmentedTabs
import com.contoh.editor.ui.components.ToolButton
import com.contoh.editor.ui.components.TrackHeaderBadge
import com.contoh.editor.ui.formatTimecode
import com.contoh.editor.ui.theme.AppTheme
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.TimecodeStyle
import com.contoh.editor.ui.theme.Tokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

private const val MIN_DP_PER_SEC = 20f
private const val DEFAULT_DP_PER_SEC = 80f
private const val MAX_DP_PER_SEC = 400f
private val RATIOS = listOf("9:16" to (9 to 16), "16:9" to (16 to 9), "1:1" to (1 to 1))

private enum class ActiveSheet {
    NONE, TEXT, AUDIO, FORMAT, SPEED, EFFECTS, FILTER, TRANSITION, ANIMATION, STICKER, OVERLAY, CAPTIONS, VOICEOVER, TTS, KEYFRAME, CUTOUT, STABILIZE, NOISE_REDUCTION, AUTO_CUT, TRACKING, TEMPLATE
}

/** S03 + S04 + panel M3/M4: Editor multi-track (Video, Overlay, Teks, Stiker, Audio). */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(projectId: String, onBack: () -> Unit, onExport: () -> Unit) {
    val vm: EditorViewModel = viewModel(
        key = "editor-$projectId",
        factory = viewModelFactory { initializer { EditorViewModel(projectId, AppGraph.repo) } },
    )
    val project by vm.project.collectAsState()
    val canUndo by vm.canUndo.collectAsState()
    val canRedo by vm.canRedo.collectAsState()
    val notFound by vm.notFound.collectAsState()
    val selectedId by vm.selectedId.collectAsState()
    val selectedTextId by vm.selectedTextId.collectAsState()
    val selectedAudioId by vm.selectedAudioId.collectAsState()
    val selectedStickerId by vm.selectedStickerId.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val mainClips = project?.mainClips.orEmpty()
    val overlayClips = project?.overlayClips.orEmpty()
    val textItems = project?.textItems.orEmpty()
    val audioItems = project?.audioItems.orEmpty()
    val stickers = project?.stickers.orEmpty()
    val effects = project?.effects.orEmpty()
    val keyframes = project?.keyframes.orEmpty()
    val userFonts = project?.userFonts.orEmpty()
    val isArm64 = remember { WhisperAbiCheck.isArm64() }

    val clipsState = rememberUpdatedState(mainClips)
    val total = mainClips.sumOf { it.timelineDurationMs }
    val selected: Clip? = project?.clips?.firstOrNull { it.id == selectedId }
    val selectedMain: Clip? = mainClips.firstOrNull { it.id == selectedId }
    val selectedOverlay: Clip? = overlayClips.firstOrNull { it.id == selectedId }
    val selectedText = textItems.firstOrNull { it.id == selectedTextId }
    val selectedSticker = stickers.firstOrNull { it.id == selectedStickerId }

    val player = remember { ExoPlayer.Builder(ctx).build() }
    val audioPlayer = remember { ExoPlayer.Builder(ctx).build() }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            audioPlayer.release()
        }
    }

    var playing by remember { mutableStateOf(false) }
    var decodeError by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var transitionClipAId by remember { mutableStateOf<String?>(null) }
    var audioTab by remember { mutableIntStateOf(0) }
    var audioBusy by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var dpPerSecond by remember { mutableFloatStateOf(DEFAULT_DP_PER_SEC) }
    var pickAsOverlay by remember { mutableStateOf(false) }
    var fontError by remember { mutableStateOf<String?>(null) }

    val thumbCache = remember { mutableStateMapOf<String, Bitmap?>() }

    fun globalPos(): Long {
        var acc = 0L
        val cs = clipsState.value
        cs.forEachIndexed { i, c -> if (i < player.currentMediaItemIndex) acc += c.timelineDurationMs }
        val active = cs.getOrNull(player.currentMediaItemIndex)
        val spd = active?.effectiveSpeed ?: 1f
        val pos = player.currentPosition
        return acc + if (active != null && active.speedCurve.size >= 2) {
            SpeedCurve.timelineMsAtSource(active.speedCurve, active.durationMs, pos)
        } else {
            (pos / spd).toLong()
        }
    }

    fun seekGlobal(ms: Long) {
        var acc = 0L
        val cs = clipsState.value
        for ((i, c) in cs.withIndex()) {
            if (ms < acc + c.timelineDurationMs || i == cs.lastIndex) {
                val localSourceOffset = if (c.speedCurve.size >= 2) {
                    (SpeedCurve.sourceFractionAt(c.speedCurve, c.durationMs, (ms - acc).coerceAtLeast(0)) * c.durationMs).toLong()
                } else {
                    ((ms - acc).coerceIn(0, c.timelineDurationMs) * c.effectiveSpeed).toLong()
                }
                player.seekTo(i, localSourceOffset.coerceIn(0, c.durationMs))
                player.volume = c.volume.coerceIn(0f, 1f)
                player.setPlaybackSpeed(c.effectiveSpeed.coerceIn(0.1f, 100f))
                return
            }
            acc += c.timelineDurationMs
        }
    }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(error: PlaybackException) { decodeError = true }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    // Playlist utama + terapkan efek GPU bersama (EffectSpecMapper) untuk paritas preview vs ekspor.
    val projectKeyframes = project?.keyframes ?: emptyList()
    val aspectRatio = project?.let { it.aspectW.toFloat() / it.aspectH.toFloat() } ?: (9f / 16f)
    var activeIndex by remember { mutableIntStateOf(0) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                activeIndex = player.currentMediaItemIndex // efek klip berikutnya dipasang ulang
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    val mainClipsSignature = remember(mainClips) {
        mainClips.joinToString("|") { "${it.id}:${it.uri}:${it.sourceInMs}:${it.sourceOutMs}:${it.isImage}:${it.effectiveSpeed}" }
    }

    LaunchedEffect(mainClipsSignature, decodeError) {
        decodeError = false
        if (mainClips.isEmpty()) { player.clearMediaItems(); return@LaunchedEffect }
        player.setMediaItems(
            mainClips.map { c ->
                if (c.isImage) {
                    MediaItem.Builder().setUri(c.uri).setImageDurationMs(c.timelineDurationMs).build()
                } else {
                    val cfg = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(c.sourceInMs).setEndPositionMs(c.sourceOutMs).build()
                    MediaItem.Builder().setUri(c.uri).setClippingConfiguration(cfg).build()
                }
            },
        )
        val activeIdx = player.currentMediaItemIndex.coerceIn(0, mainClips.lastIndex)
        val activeClip = mainClips[activeIdx]
        val mapped = EffectSpecMapper.buildVideoEffects(
            activeClip, effects.filter { it.clipId == activeClip.id }, projectKeyframes, aspectRatio,
        )
        runCatching { player.setVideoEffects(mapped) }
        player.prepare()
        seekGlobal(position.coerceIn(0, total))
    }

    // Terapkan ulang efek secara real-time saat filter/adjust/efek/keyframe berubah (termasuk saat dijeda)
    LaunchedEffect(activeIndex, effects, projectKeyframes, aspectRatio) {
        if (mainClips.isEmpty()) return@LaunchedEffect
        val c = mainClips.getOrNull(activeIndex.coerceIn(0, mainClips.lastIndex)) ?: return@LaunchedEffect
        val wasPlaying = player.isPlaying
        val mapped = EffectSpecMapper.buildVideoEffects(
            c, effects.filter { it.clipId == c.id }, projectKeyframes, aspectRatio,
        )
        runCatching {
            player.setVideoEffects(mapped)
            player.prepare()
            seekGlobal(position.coerceIn(0, total))
            if (wasPlaying) player.play()
        }
    }

    LaunchedEffect(audioItems) {
        if (audioItems.isEmpty()) {
            audioPlayer.clearMediaItems()
        } else {
            val first = audioItems.first()
            val cfg = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(first.sourceInMs)
                .setEndPositionMs(first.sourceOutMs)
                .build()
            audioPlayer.setMediaItem(MediaItem.Builder().setUri(first.uri).setClippingConfiguration(cfg).build())
            audioPlayer.volume = first.volume.coerceIn(0f, 1f)
            audioPlayer.prepare()
        }
    }

    LaunchedEffect(playing, audioItems) {
        val firstAudio = audioItems.firstOrNull()
        if (firstAudio == null) {
            audioPlayer.pause()
        } else {
            audioPlayer.volume = firstAudio.volume.coerceIn(0f, 1f)
            if (playing) {
                val rel = position - firstAudio.startMs
                if (rel in 0..firstAudio.durationMs) {
                    audioPlayer.seekTo(rel)
                    audioPlayer.play()
                } else {
                    audioPlayer.pause()
                }
            } else {
                audioPlayer.pause()
            }
        }
    }

    val scroll = rememberScrollState()
    val pxPerMs = with(LocalDensity.current) { dpPerSecond.dp.toPx() } / 1000f
    LaunchedEffect(playing, dpPerSecond) {
        while (playing) {
            position = globalPos()
            val curIdx = player.currentMediaItemIndex
            clipsState.value.getOrNull(curIdx)?.let { c ->
                player.volume = c.volume.coerceIn(0f, 1f)
                val speed = if (c.speedCurve.size >= 2 && c.sourceOutMs > c.sourceInMs) {
                    val frac = (player.currentPosition.toFloat() / c.durationMs).coerceIn(0f, 1f)
                    SpeedCurve.speedAt(c.speedCurve, frac) // kecepatan mengikuti kurva, sama dengan ekspor
                } else {
                    c.effectiveSpeed
                }
                player.setPlaybackSpeed(speed.coerceIn(0.1f, 100f))
            }
            scroll.scrollTo((position * pxPerMs).toInt())
            delay(50)
        }
    }
    LaunchedEffect(scroll, dpPerSecond) {
        snapshotFlow { scroll.value }.collect { v ->
            if (!player.isPlaying) {
                position = (v / pxPerMs).toLong().coerceIn(0L, total)
                seekGlobal(position)
            }
        }
    }
    val dragged by scroll.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) player.pause() }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val added = uris.mapNotNull { MediaImporter.inspect(ctx, it) }
            if (added.isEmpty()) {
                message = "Media yang dipilih tidak bisa dibaca. Coba pilih file lain."
            } else {
                val failed = uris.size - added.size
                message = if (failed > 0) "$failed file gagal dibaca dan dilewati." else null
                if (pickAsOverlay) {
                    vm.addOverlayClip(added.first(), position)
                    pickAsOverlay = false
                } else {
                    vm.addClips(added)
                }
            }
        }
    }
    val pickMedia = { asOverlay: Boolean ->
        pickAsOverlay = asOverlay
        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        audioBusy = true
        audioError = null
        scope.launch {
            val item = MediaImporter.inspectAudio(ctx, uri)
            audioBusy = false
            if (item == null) {
                audioError = "File audio tidak bisa dibaca atau tidak didukung."
            } else {
                vm.addAudio(item.copy(startMs = position))
            }
        }
    }


    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fontError = null
        val imported = FontImporter.importFont(ctx, uri)
        if (imported == null) {
            fontError = "File font (.ttf/.otf) rusak atau tidak bisa dibaca."
        } else {
            vm.addUserFont(imported)
            selectedTextId?.let { tid ->
                val t = textItems.firstOrNull { it.id == tid }
                if (t != null) vm.updateText(tid, t.content, imported.id, t.sizeSp, t.colorArgb)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Sizes.topBar).padding(horizontal = Spacing.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Tokens.text) }
            Text(
                project?.name ?: "",
                style = MaterialTheme.typography.titleLarge,
                color = Tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.s8),
            )
            AppButton("Ekspor", onClick = { player.pause(); onExport() }, size = ButtonSize.Sm, enabled = mainClips.isNotEmpty())
        }
        message?.let { Text(it, color = Tokens.danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.s16)) }

        when {
            notFound -> Message("Proyek tidak ditemukan.", "Kembali ke beranda dan buka proyek lain.", null, null)
            project == null -> Message("Memuat proyek…", null, null, null)
            mainClips.isEmpty() -> Message("Timeline kosong.", "Tambahkan video atau foto untuk mulai menyunting.", "Tambah klip", { pickMedia(false) })
            else -> {
                val p = project!!
                // Preview canvas: video utama + overlay + teks + stiker
                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxWidth().background(Tokens.bg)
                        .clickable {
                            vm.selectText(null)
                            vm.selectSticker(null)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val ratio = p.aspectW.toFloat() / p.aspectH
                    val fitWidth = maxWidth.value / maxHeight.value < ratio
                    Box(
                        modifier = if (fitWidth) Modifier.fillMaxWidth().aspectRatio(ratio) else Modifier.fillMaxHeight().aspectRatio(ratio),
                    ) {
                        AndroidView(
                            factory = { PlayerView(it).apply { this.player = player; useController = false } },
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Real-time beat-flash overlay untuk efek Jedag-Jedug & Flash
                        val activeClipAtPos = remember(mainClips, position) {
                            var acc = 0L
                            var found: Pair<Clip, Long>? = null
                            for (mc in mainClips) {
                                val d = mc.timelineDurationMs
                                if (position < acc + d) {
                                    found = mc to (position - acc)
                                    break
                                }
                                acc += d
                            }
                            found
                        }
                        val flashAlpha = remember(activeClipAtPos, effects) {
                            val (clipNow, localMs) = activeClipAtPos ?: return@remember 0f
                            val fx = effects.firstOrNull {
                                it.clipId == clipNow.id && it.kind == EffectKind.EFFECT &&
                                    (it.presetKey == "jj_flash_strobe" || it.presetKey == "flash_pulse")
                            } ?: return@remember 0f
                            val phase = (localMs % 468L) / 468f
                            (1f - phase).pow(3.2f) * 0.42f * fx.intensity.coerceIn(0.2f, 1.2f)
                        }
                        if (flashAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = flashAlpha.coerceIn(0f, 0.55f))),
                            )
                        }
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                            // Overlay clips aktif (gambar/thumbnail pratinjau dengan gestur pindah/skala/putar)
                            overlayClips.filter { o ->
                                val st = o.timelineStartMs ?: 0L
                                position >= st && position < st + o.timelineDurationMs
                            }.forEach { o ->
                                val thumb = thumbCache[o.id]
                                LaunchedEffect(o.id) {
                                    if (!thumbCache.containsKey(o.id)) {
                                        thumbCache[o.id] = MediaImporter.loadThumbnail(ctx, o, o.sourceInMs)
                                    }
                                }
                                val isOvSel = o.id == selectedId
                                var ovX by remember(o.id, o.posX) { mutableFloatStateOf(o.posX) }
                                var ovY by remember(o.id, o.posY) { mutableFloatStateOf(o.posY) }
                                var ovScale by remember(o.id, o.scale) { mutableFloatStateOf(o.scale) }
                                var ovRot by remember(o.id, o.rotationDeg) { mutableFloatStateOf(o.rotationDeg) }
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset((ovX * canvasW).roundToInt() - 48, (ovY * canvasH).roundToInt() - 48) }
                                        .size(Sizes.stickerBox)
                                        .graphicsLayer(
                                            scaleX = ovScale,
                                            scaleY = ovScale,
                                            rotationZ = ovRot,
                                            alpha = o.opacity,
                                        )
                                        .then(if (isOvSel) Modifier.border(Sizes.playheadWidth, Tokens.accent) else Modifier)
                                        .pointerInput(o.id) {
                                            detectTransformGestures { _, pan, zoom, rot ->
                                                ovX = (ovX + pan.x / canvasW).coerceIn(0.05f, 0.95f)
                                                ovY = (ovY + pan.y / canvasH).coerceIn(0.05f, 0.95f)
                                                ovScale = (ovScale * zoom).coerceIn(0.2f, 3.0f)
                                                ovRot += rot
                                                vm.transformOverlay(o.id, ovX, ovY, ovScale, ovRot, null)
                                            }
                                        }
                                        .clickable {
                                            vm.select(o.id)
                                            activeSheet = ActiveSheet.OVERLAY
                                        },
                                ) {
                                    if (thumb != null) {
                                        Image(thumb.asImageBitmap(), contentDescription = "Overlay", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Box(Modifier.fillMaxSize().background(AppTheme.colors.trackOverlay))
                                    }
                                }
                            }

                            // Teks aktif
                            textItems.filter { position >= it.startMs && position < it.startMs + it.durationMs }.forEach { t ->
                                val isTextSel = t.id == selectedTextId
                                var dragX by remember(t.id, t.posX) { mutableFloatStateOf(t.posX) }
                                var dragY by remember(t.id, t.posY) { mutableFloatStateOf(t.posY) }
                                val customFont = userFonts.firstOrNull { it.id == t.fontKey || it.filePath == t.fontKey }
                                val fontEnum = TextFontKey.fromKey(t.fontKey)
                                val family = if (customFont != null) {
                                    runCatching { FontFamily(Typeface.createFromFile(customFont.filePath)) }.getOrElse { FontFamily.SansSerif }
                                } else {
                                    when (fontEnum) {
                                        TextFontKey.SANS, TextFontKey.BOLD_DISPLAY, TextFontKey.IMPACT,
                                        TextFontKey.NEON_THIN, TextFontKey.CONDENSED, TextFontKey.ROUNDED -> FontFamily.SansSerif
                                        TextFontKey.SERIF, TextFontKey.EDITORIAL_ITALIC -> FontFamily.Serif
                                        TextFontKey.MONO -> FontFamily.Monospace
                                        TextFontKey.CURSIVE -> FontFamily.Cursive
                                    }
                                }
                                val fontWeight = when (fontEnum) {
                                    TextFontKey.BOLD_DISPLAY -> FontWeight.Bold
                                    TextFontKey.IMPACT -> FontWeight.Black
                                    TextFontKey.NEON_THIN -> FontWeight.Light
                                    TextFontKey.ROUNDED -> FontWeight.Medium
                                    else -> FontWeight.Normal
                                }
                                val fontStyle = if (fontEnum == TextFontKey.EDITORIAL_ITALIC) FontStyle.Italic else FontStyle.Normal
                                val letterSp = when (fontEnum) {
                                    TextFontKey.NEON_THIN -> 3.sp
                                    TextFontKey.CONDENSED -> (-0.8).sp
                                    TextFontKey.IMPACT -> 1.2.sp
                                    else -> 0.sp
                                }
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset((dragX * canvasW).roundToInt() - 40, (dragY * canvasH).roundToInt() - 20) }
                                        .then(if (isTextSel) Modifier.border(Sizes.playheadWidth, Tokens.accent, RoundedCornerShape(Corners.sm)) else Modifier)
                                        .padding(Spacing.s4)
                                        .pointerInput(t.id) {
                                            detectDragGestures(
                                                onDragStart = { vm.selectText(t.id) },
                                                onDragEnd = { vm.moveTextPosition(t.id, dragX, dragY) },
                                            ) { change, dragAmount ->
                                                change.consume()
                                                dragX = (dragX + dragAmount.x / canvasW).coerceIn(0.05f, 0.95f)
                                                dragY = (dragY + dragAmount.y / canvasH).coerceIn(0.05f, 0.95f)
                                            }
                                        }
                                        .clickable {
                                            vm.selectText(t.id)
                                            activeSheet = ActiveSheet.TEXT
                                        },
                                ) {
                                    Text(t.content, color = Color(t.colorArgb), fontSize = t.sizeSp.sp, fontFamily = family, fontWeight = fontWeight, fontStyle = fontStyle, letterSpacing = letterSp)
                                }
                            }

                            // Stiker aktif dengan gestur geser, skala, dan putar
                            stickers.filter { position >= it.startMs && position < it.startMs + it.durationMs }.forEach { st ->
                                val isStSel = st.id == selectedStickerId
                                var stX by remember(st.id, st.posX) { mutableFloatStateOf(st.posX) }
                                var stY by remember(st.id, st.posY) { mutableFloatStateOf(st.posY) }
                                var stScale by remember(st.id, st.scale) { mutableFloatStateOf(st.scale) }
                                var stRot by remember(st.id, st.rotationDeg) { mutableFloatStateOf(st.rotationDeg) }
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset((stX * canvasW).roundToInt() - 32, (stY * canvasH).roundToInt() - 32) }
                                        .graphicsLayer(scaleX = stScale, scaleY = stScale, rotationZ = stRot)
                                        .then(if (isStSel) Modifier.border(Sizes.playheadWidth, Tokens.accent, RoundedCornerShape(Corners.sm)) else Modifier)
                                        .padding(Spacing.s4)
                                        .pointerInput(st.id) {
                                            detectTransformGestures { _, pan, zoom, rot ->
                                                stX = (stX + pan.x / canvasW).coerceIn(0.05f, 0.95f)
                                                stY = (stY + pan.y / canvasH).coerceIn(0.05f, 0.95f)
                                                stScale = (stScale * zoom).coerceIn(0.2f, 3.0f)
                                                stRot += rot
                                                vm.transformSticker(st.id, stX, stY, stScale, stRot)
                                            }
                                        }
                                        .clickable {
                                            vm.selectSticker(st.id)
                                            activeSheet = ActiveSheet.STICKER
                                        },
                                ) {
                                    Text(st.stickerKey, fontSize = 36.sp)
                                }
                            }
                        }
                    }
                    if (decodeError) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        Text("Video ini tidak bisa diputar.", color = Tokens.danger)
                        AppButton("Coba lagi", onClick = { decodeError = false }, size = ButtonSize.Sm)
                    }
                }

                // Transport row
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Sizes.transportRow).padding(horizontal = Spacing.s8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (playing) player.pause() else { if (player.playbackState == Player.STATE_ENDED) seekGlobal(0); player.play() }
                    }) {
                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Jeda" else "Putar", tint = Tokens.text, modifier = Modifier.size(Spacing.s32))
                    }
                    Text(
                        "${formatTimecode(position)} / ${formatTimecode(total)}",
                        style = TimecodeStyle,
                        color = Tokens.textMuted,
                        modifier = Modifier.weight(1f).padding(start = Spacing.s4),
                    )
                    IconButton(onClick = { dpPerSecond = (dpPerSecond / 1.25f).coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC) }) {
                        Icon(Icons.Filled.ZoomOut, "Perkecil timeline", tint = Tokens.text)
                    }
                    IconButton(onClick = { dpPerSecond = (dpPerSecond * 1.25f).coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC) }) {
                        Icon(Icons.Filled.ZoomIn, "Perbesar timeline", tint = Tokens.text)
                    }
                    IconButton(onClick = vm::undo, enabled = canUndo) {
                        Icon(Icons.Filled.Undo, "Urungkan", tint = if (canUndo) Tokens.text else Tokens.textMuted.copy(alpha = 0.5f))
                    }
                    IconButton(onClick = vm::redo, enabled = canRedo) {
                        Icon(Icons.Filled.Redo, "Ulangi", tint = if (canRedo) Tokens.text else Tokens.textMuted.copy(alpha = 0.5f))
                    }
                }

                // Timeline multi-track
                val density = LocalDensity.current
                val dpPerMs = dpPerSecond / 1000f
                val totalWidthDp = (total * dpPerMs).coerceAtLeast(120f).dp
                BoxWithConstraints(
                    Modifier.fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .background(Tokens.surface)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    dpPerSecond = (dpPerSecond * zoom).coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC)
                                }
                            }
                        },
                ) {
                    val half = maxWidth / 2
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        // 1. Penggaris waktu
                        Row(
                            Modifier.horizontalScroll(scroll).padding(start = half, end = half).height(Sizes.timelineRuler),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            val stepSec = if (dpPerSecond < 40f) 5 else if (dpPerSecond < 70f) 2 else 1
                            val totalSecs = ((total / 1000L) + 1).toInt()
                            for (sec in 0..totalSecs step stepSec) {
                                Box(Modifier.width((stepSec * dpPerSecond).dp).fillMaxHeight()) {
                                    Box(Modifier.width(1.dp).height(Sizes.rulerTickMajor).background(Tokens.borderInput).align(Alignment.BottomStart))
                                    Text("${sec}d", style = MaterialTheme.typography.labelSmall, color = Tokens.textMuted, modifier = Modifier.padding(start = Spacing.s4, top = Spacing.s4))
                                }
                            }
                        }

                        // 2. Track Video Utama + Tombol Transisi antar klip
                        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
                            TrackHeaderBadge(Icons.Filled.Movie, "Video", AppTheme.colors.trackVideo)
                            Row(Modifier.horizontalScroll(scroll).padding(start = half, end = half), verticalAlignment = Alignment.CenterVertically) {
                                mainClips.forEachIndexed { i, c ->
                                    val isSel = c.id == selectedId
                                    val thumb = thumbCache[c.id]
                                    LaunchedEffect(c.id, c.uri, c.sourceInMs) {
                                        if (!thumbCache.containsKey(c.id)) {
                                            thumbCache[c.id] = MediaImporter.loadThumbnail(ctx, c, c.sourceInMs)
                                        }
                                    }
                                    val clipWidthDp = (c.timelineDurationMs * dpPerMs).coerceAtLeast(16f).dp
                                    Box(
                                        Modifier.width(clipWidthDp).height(Sizes.trackVideo)
                                            .clip(RoundedCornerShape(Corners.sm))
                                            .background(AppTheme.colors.trackVideo)
                                            .border(Sizes.playheadWidth, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.sm))
                                            .selectable(isSel, role = Role.Button, onClick = { vm.select(if (isSel) null else c.id) })
                                            .pointerInput(c.id, mainClips.size) {
                                                var dragTotal = 0f
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { dragTotal = 0f; vm.select(c.id) },
                                                    onDragEnd = {
                                                        val stepPx = with(density) { 60.dp.toPx() }
                                                        val shift = (dragTotal / stepPx).roundToInt()
                                                        if (shift != 0) vm.moveClipTo(c.id, i + shift)
                                                    },
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    dragTotal += dragAmount.x
                                                }
                                            }
                                            .semantics { contentDescription = "Klip ${i + 1} dari ${mainClips.size}, durasi ${c.timelineDurationMs / 1000} detik" },
                                    ) {
                                        if (thumb != null) {
                                            Image(thumb.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        Text(
                                            c.displayName ?: "Klip ${i + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Tokens.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.TopStart).background(Tokens.bg.copy(alpha = 0.6f)).padding(horizontal = Spacing.s4),
                                        )
                                        if (isSel) {
                                            var leftAccMs by remember(c.id, c.sourceInMs) { mutableLongStateOf(c.sourceInMs) }
                                            Box(
                                                Modifier.align(Alignment.CenterStart).width(Sizes.trimHandleVisible).fillMaxHeight().background(Tokens.accent)
                                                    .pointerInput(c.id, dpPerSecond) {
                                                        detectHorizontalDragGestures(onDragEnd = { vm.trimClip(c.id, leftAccMs, c.sourceOutMs) }) { change, dragAmount ->
                                                            change.consume()
                                                            val dMs = (dragAmount / with(density) { (dpPerSecond / 1000f).dp.toPx() }).toLong()
                                                            leftAccMs = (leftAccMs + dMs).coerceIn(0L, c.sourceOutMs - EditRules.MIN_CLIP_MS)
                                                        }
                                                    },
                                            )
                                            var rightAccMs by remember(c.id, c.sourceOutMs) { mutableLongStateOf(c.sourceOutMs) }
                                            Box(
                                                Modifier.align(Alignment.CenterEnd).width(Sizes.trimHandleVisible).fillMaxHeight().background(Tokens.accent)
                                                    .pointerInput(c.id, dpPerSecond) {
                                                        detectHorizontalDragGestures(onDragEnd = { vm.trimClip(c.id, c.sourceInMs, rightAccMs) }) { change, dragAmount ->
                                                            change.consume()
                                                            val dMs = (dragAmount / with(density) { (dpPerSecond / 1000f).dp.toPx() }).toLong()
                                                            rightAccMs = (rightAccMs + dMs).coerceIn(c.sourceInMs + EditRules.MIN_CLIP_MS, c.sourceDurationMs)
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                    // Tombol transisi di antara klip
                                    if (i < mainClips.lastIndex) {
                                        val hasTrans = effects.any { it.clipId == c.id && it.kind == EffectKind.TRANSITION_OUT }
                                        Box(
                                            modifier = Modifier
                                                .size(Sizes.transitionBadge)
                                                .clip(CircleShape)
                                                .background(if (hasTrans) Tokens.accent else Tokens.surfaceRaised)
                                                .border(1.dp, Tokens.borderInput, CircleShape)
                                                .clickable {
                                                    transitionClipAId = c.id
                                                    activeSheet = ActiveSheet.TRANSITION
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Filled.CompareArrows,
                                                contentDescription = "Transisi antar klip",
                                                tint = if (hasTrans) Tokens.onAccent else Tokens.text,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Track Overlay
                        if (overlayClips.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
                                TrackHeaderBadge(Icons.Filled.Layers, "Overlay", AppTheme.colors.trackOverlay)
                                Box(Modifier.horizontalScroll(scroll).padding(start = half, end = half).width(totalWidthDp).height(Sizes.trackOther)) {
                                    overlayClips.forEach { o ->
                                        val isSel = o.id == selectedId
                                        val st = o.timelineStartMs ?: 0L
                                        Box(
                                            Modifier.offset(x = (st * dpPerMs).dp)
                                                .width((o.timelineDurationMs * dpPerMs).coerceAtLeast(24f).dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(Corners.sm))
                                                .background(AppTheme.colors.trackOverlay)
                                                .border(1.dp, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.sm))
                                                .clickable {
                                                    vm.select(o.id)
                                                    activeSheet = ActiveSheet.OVERLAY
                                                }
                                                .padding(horizontal = Spacing.s4),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(o.displayName ?: "Overlay", style = MaterialTheme.typography.labelSmall, color = Tokens.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Track Teks
                        if (textItems.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
                                TrackHeaderBadge(Icons.Filled.TextFields, "Teks", AppTheme.colors.trackText)
                                Box(Modifier.horizontalScroll(scroll).padding(start = half, end = half).width(totalWidthDp).height(Sizes.trackOther)) {
                                    textItems.forEach { t ->
                                        val isSel = t.id == selectedTextId
                                        Box(
                                            Modifier.offset(x = (t.startMs * dpPerMs).dp)
                                                .width((t.durationMs * dpPerMs).coerceAtLeast(24f).dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(Corners.sm))
                                                .background(AppTheme.colors.trackText)
                                                .border(1.dp, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.sm))
                                                .clickable {
                                                    vm.selectText(t.id)
                                                    activeSheet = ActiveSheet.TEXT
                                                }
                                                .padding(horizontal = Spacing.s4),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(t.content, style = MaterialTheme.typography.labelSmall, color = Tokens.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Track Stiker
                        if (stickers.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
                                TrackHeaderBadge(Icons.Filled.EmojiEmotions, "Stiker", AppTheme.colors.trackOverlay)
                                Box(Modifier.horizontalScroll(scroll).padding(start = half, end = half).width(totalWidthDp).height(Sizes.trackOther)) {
                                    stickers.forEach { st ->
                                        val isSel = st.id == selectedStickerId
                                        Box(
                                            Modifier.offset(x = (st.startMs * dpPerMs).dp)
                                                .width((st.durationMs * dpPerMs).coerceAtLeast(24f).dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(Corners.sm))
                                                .background(AppTheme.colors.trackOverlay)
                                                .border(1.dp, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.sm))
                                                .clickable {
                                                    vm.selectSticker(st.id)
                                                    activeSheet = ActiveSheet.STICKER
                                                }
                                                .padding(horizontal = Spacing.s4),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(st.stickerKey, style = MaterialTheme.typography.labelSmall, color = Tokens.text, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Track Audio
                        if (audioItems.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
                                TrackHeaderBadge(Icons.Filled.MusicNote, "Audio", AppTheme.colors.trackAudio)
                                Box(Modifier.horizontalScroll(scroll).padding(start = half, end = half).width(totalWidthDp).height(Sizes.trackOther)) {
                                    audioItems.forEach { a ->
                                        val isSel = a.id == selectedAudioId
                                        Box(
                                            Modifier.offset(x = (a.startMs * dpPerMs).dp)
                                                .width((a.durationMs * dpPerMs).coerceAtLeast(24f).dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(Corners.sm))
                                                .background(AppTheme.colors.trackAudio)
                                                .border(1.dp, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.sm))
                                                .clickable {
                                                    vm.selectAudio(a.id)
                                                    audioTab = 0
                                                    activeSheet = ActiveSheet.AUDIO
                                                }
                                                .padding(horizontal = Spacing.s4),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(a.displayName ?: "Audio", style = MaterialTheme.typography.labelSmall, color = Tokens.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.Center).width(Sizes.playheadWidth).fillMaxHeight().background(AppTheme.colors.playhead))
                }

                // Panel sheet aktif
                when (activeSheet) {
                    ActiveSheet.TEXT -> TextPanelSheet(
                        textItems = textItems,
                        selectedText = selectedText,
                        currentPositionMs = position,
                        totalDurationMs = total,
                        onSelectText = { vm.selectText(it) },
                        onAddText = { vm.addText(it) },
                        onUpdateText = { id, content, font, size, color -> vm.updateText(id, content, font, size, color) },
                        onSetTiming = { id, start, dur -> vm.setTextTiming(id, start, dur) },
                        userFonts = userFonts,
                        fontError = fontError,
                        onImportFont = { fontPicker.launch(arrayOf("font/*", "application/octet-stream")) },
                        onApplyTemplate = { id, tpl, fk, sz, col -> vm.applyTextTemplate(id, tpl, fk, sz, col) },
                        onMergeWithNext = { vm.mergeTextWithNext(it) },
                        onSplitTextLine = { id, idx -> vm.splitTextLine(id, idx) },
                        onDeleteText = { vm.deleteText(it) },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.AUDIO -> AudioPanelSheet(
                        selectedTab = audioTab,
                        onSelectTab = { audioTab = it; audioError = null },
                        selectedClip = selected,
                        audioItems = audioItems,
                        totalDurationMs = total,
                        loading = audioBusy,
                        errorMessage = audioError,
                        onPickLocalAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        onExtractFromSelectedClip = {
                            val c = selected ?: return@AudioPanelSheet
                            audioBusy = true; audioError = null
                            scope.launch {
                                var startOnTimeline = 0L
                                for (item in mainClips) {
                                    if (item.id == c.id) break
                                    startOnTimeline += item.timelineDurationMs
                                }
                                when (val res = AudioExtractor.extract(ctx, c, startOnTimeline)) {
                                    is ExtractAudioResult.Success -> vm.addAudio(res.item)
                                    ExtractAudioResult.NoAudioTrack -> audioError = "Video ini tidak memiliki trek audio."
                                    ExtractAudioResult.NotVideoClip -> audioError = "Klip foto tidak memiliki trek audio."
                                    is ExtractAudioResult.Failed -> audioError = res.reason
                                }
                                audioBusy = false
                            }
                        },
                        onSetClipVolume = { cid, vol -> vm.setClipVolume(cid, vol) },
                        onSetAudioVolume = { aid, vol -> vm.setAudioVolume(aid, vol) },
                        onSetAudioStart = { aid, startMs ->
                            val item = audioItems.firstOrNull { it.id == aid } ?: return@AudioPanelSheet
                            vm.setAudioTiming(aid, startMs, item.sourceInMs, item.sourceOutMs)
                        },
                        onSetAudioFade = { aid, fi, fo -> vm.setAudioFade(aid, fi, fo) },
                        onDeleteAudio = { vm.deleteAudio(it) },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.SPEED -> SpeedPanelSheet(
                        selectedClip = selected,
                        onSetSpeed = { s -> selected?.let { vm.setClipSpeed(it.id, s) } },
                        onSetSpeedCurve = { pts -> selected?.let { vm.setClipSpeedCurve(it.id, pts) } },
                        onFreezeFrame = { selected?.let { vm.freezeFrame(it.id, position) } },
                        onToggleReverse = { selected?.let { vm.toggleReverse(it.id) } },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.EFFECTS -> EffectsPanelSheet(
                        selectedClip = selected,
                        currentEffect = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.EFFECT } },
                        onSelectEffect = { key, intensity -> selected?.let { vm.applyClipEffect(it.id, EffectKind.EFFECT, key, intensity) } },
                        onClearEffect = { selected?.let { vm.removeClipEffect(it.id, EffectKind.EFFECT) } },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.FILTER -> FilterAdjustPanelSheet(
                        selectedClip = selected,
                        currentFilter = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.FILTER } },
                        currentAdjust = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.ADJUST } },
                        onSelectFilter = { key, intensity -> selected?.let { vm.applyClipEffect(it.id, EffectKind.FILTER, key, intensity) } },
                        onClearFilter = { selected?.let { vm.removeClipEffect(it.id, EffectKind.FILTER) } },
                        onUpdateAdjust = { params -> selected?.let { vm.applyClipEffect(it.id, EffectKind.ADJUST, "adjust", 1f, null, params) } },
                        onResetAdjust = { selected?.let { vm.removeClipEffect(it.id, EffectKind.ADJUST) } },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.TRANSITION -> {
                        val idxA = mainClips.indexOfFirst { it.id == transitionClipAId }
                        val clipA = mainClips.getOrNull(idxA)
                        val clipB = mainClips.getOrNull(idxA + 1)
                        TransitionPanelSheet(
                            clipA = clipA,
                            clipB = clipB,
                            currentTransition = clipA?.let { a -> effects.firstOrNull { it.clipId == a.id && it.kind == EffectKind.TRANSITION_OUT } },
                            onSelectTransition = { key, dur -> clipA?.let { vm.applyClipEffect(it.id, EffectKind.TRANSITION_OUT, key, 1f, dur) } },
                            onClearTransition = { clipA?.let { vm.removeClipEffect(it.id, EffectKind.TRANSITION_OUT) } },
                            onClose = { activeSheet = ActiveSheet.NONE },
                        )
                    }
                    ActiveSheet.ANIMATION -> AnimationPanelSheet(
                        selectedClip = selected,
                        animIn = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.ANIMATION_IN } },
                        animOut = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.ANIMATION_OUT } },
                        animCombo = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.ANIMATION_COMBO } },
                        onSelectAnimation = { kind, key, dur -> selected?.let { vm.applyClipEffect(it.id, kind, key, 1f, dur) } },
                        onClearAnimation = { kind -> selected?.let { vm.removeClipEffect(it.id, kind) } },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.STICKER -> StickerPanelSheet(
                        selectedSticker = selectedSticker,
                        totalDurationMs = total,
                        onAddSticker = { key -> vm.addSticker(StickerItem(stickerKey = key, startMs = position)) },
                        onTransformSticker = { id, scale, rot -> vm.transformSticker(id, scale = scale, rotationDeg = rot) },
                        onSetStickerTiming = { id, start, dur -> vm.setStickerTiming(id, start, dur) },
                        onDeleteSticker = { vm.deleteSticker(it) },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.OVERLAY -> OverlayPanelSheet(
                        selectedOverlay = selectedOverlay,
                        totalDurationMs = total,
                        onPickOverlayMedia = { pickMedia(true) },
                        onTransformOverlay = { id, scale, rot, op -> vm.transformOverlay(id, scale = scale, rotationDeg = rot, opacity = op) },
                        onSetOverlayStart = { id, st -> vm.setOverlayTiming(id, st) },
                        onDeleteOverlay = { vm.deleteSelected() },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.CAPTIONS -> {
                        var clipStart = 0L
                        val targetClip = selectedMain ?: mainClips.firstOrNull()
                        if (targetClip != null) {
                            for (c in mainClips) {
                                if (c.id == targetClip.id) break
                                clipStart += c.timelineDurationMs
                            }
                        }
                        AutoCaptionsPanelSheet(
                            selectedClip = targetClip,
                            clipStartOnTimelineMs = clipStart,
                            onAddCaptions = { items ->
                                vm.addCaptions(items)
                                activeSheet = ActiveSheet.NONE
                            },
                            onClose = { activeSheet = ActiveSheet.NONE },
                        )
                    }
                    ActiveSheet.VOICEOVER -> VoiceoverPanelSheet(
                        currentPositionMs = position,
                        onAddVoiceover = { item ->
                            vm.addAudio(item)
                            activeSheet = ActiveSheet.NONE
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.TTS -> TtsPanelSheet(
                        selectedText = selectedText,
                        currentPositionMs = position,
                        onAddTtsAudio = { item ->
                            vm.addAudio(item)
                            activeSheet = ActiveSheet.NONE
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.KEYFRAME -> {
                        val kfTargetId = selected?.id ?: selectedSticker?.id ?: selectedAudioId
                        val kfLabel = selected?.displayName ?: selectedSticker?.stickerKey ?: "Item terpilih"
                        val kfDur = selected?.timelineDurationMs ?: selectedSticker?.durationMs ?: 3_000L
                        KeyframePanelSheet(
                            targetId = kfTargetId,
                            targetLabel = kfLabel,
                            targetDurationMs = kfDur,
                            localTimeMs = position,
                            keyframes = keyframes,
                            onUpsertKeyframe = { vm.upsertKeyframe(it) },
                            onDeleteKeyframe = { tid, prop, tms -> vm.deleteKeyframe(tid, prop, tms) },
                            onClose = { activeSheet = ActiveSheet.NONE },
                        )
                    }
                    ActiveSheet.CUTOUT -> CutoutChromaPanelSheet(
                        selectedClip = selected,
                        chromaEffect = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.CHROMA_KEY } },
                        cutoutEffect = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.CUTOUT } },
                        lowQualityPreview = p.lowQualityPreview,
                        onToggleLowQualityPreview = { vm.setLowQualityPreview(it) },
                        onApplyChroma = { col, tol, soft ->
                            selected?.let {
                                vm.applyClipEffect(
                                    it.id, EffectKind.CHROMA_KEY, "chroma", 1f, null,
                                    mapOf("color" to col.toFloat(), "tolerance" to tol, "softness" to soft),
                                )
                            }
                        },
                        onClearChroma = { selected?.let { vm.removeClipEffect(it.id, EffectKind.CHROMA_KEY) } },
                        onToggleCutout = { en ->
                            selected?.let {
                                if (en) vm.applyClipEffect(it.id, EffectKind.CUTOUT, "person", 1f)
                                else vm.removeClipEffect(it.id, EffectKind.CUTOUT)
                            }
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.STABILIZE -> StabilizeSlowMoPanelSheet(
                        selectedClip = selected,
                        stabilizeEffect = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.STABILIZE } },
                        frameBlendEffect = selected?.let { c -> effects.firstOrNull { it.clipId == c.id && it.kind == EffectKind.FRAME_BLEND } },
                        onSetStabilize = { en, str ->
                            selected?.let {
                                if (en) vm.applyClipEffect(it.id, EffectKind.STABILIZE, "stabilize", str)
                                else vm.removeClipEffect(it.id, EffectKind.STABILIZE)
                            }
                        },
                        onToggleFrameBlend = { en ->
                            selected?.let {
                                if (en) vm.applyClipEffect(it.id, EffectKind.FRAME_BLEND, "frame_blend", 1f)
                                else vm.removeClipEffect(it.id, EffectKind.FRAME_BLEND)
                            }
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.NOISE_REDUCTION -> NoiseReductionPanelSheet(
                        selectedClip = selected,
                        onSetNoiseReduction = { en, th -> selected?.let { vm.setNoiseReduction(it.id, en, th) } },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.AUTO_CUT -> AutoCutPanelSheet(
                        selectedClip = selectedMain ?: mainClips.firstOrNull(),
                        onApplyCuts = { cid, cuts ->
                            vm.applyAutoCuts(cid, cuts)
                            activeSheet = ActiveSheet.NONE
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.TRACKING -> {
                        val trTargetId = selectedText?.id ?: selectedSticker?.id
                        val trLabel = selectedText?.content ?: selectedSticker?.stickerKey ?: "Target"
                        TrackingPanelSheet(
                            selectedClip = selectedMain ?: mainClips.firstOrNull(),
                            targetId = trTargetId,
                            targetLabel = trLabel,
                            onApplyTrackingKeyframes = { tid, kfs -> vm.applyTrackingKeyframes(tid, kfs) },
                            onClose = { activeSheet = ActiveSheet.NONE },
                        )
                    }
                    ActiveSheet.TEMPLATE -> TemplatePanelSheet(
                        availableClips = p.clips,
                        onApplyTemplate = { tpl ->
                            vm.applyTemplate(tpl)
                            activeSheet = ActiveSheet.NONE
                        },
                        onClose = { activeSheet = ActiveSheet.NONE },
                    )
                    ActiveSheet.FORMAT -> {
                        val idx = RATIOS.indexOfFirst { it.second == (p.aspectW to p.aspectH) }.coerceAtLeast(0)
                        Row(Modifier.fillMaxWidth().background(Tokens.surface).padding(horizontal = Spacing.s16, vertical = Spacing.s8)) {
                            SegmentedTabs(RATIOS.map { it.first }, idx, onSelect = { vm.setAspect(RATIOS[it].second.first, RATIOS[it].second.second) })
                        }
                    }
                    ActiveSheet.NONE -> if (selectedMain != null) TrimControl(selectedMain, vm::trim)
                }

                // Toolbar bawah
                Row(Modifier.fillMaxWidth().background(Tokens.surface).horizontalScroll(rememberScrollState())) {
                    ToolButton(Icons.Filled.Add, "Tambah", onClick = { pickMedia(false) })
                    ToolButton(Icons.Filled.ContentCut, "Belah", onClick = { player.pause(); vm.split(globalPos()) })
                    ToolButton(Icons.Filled.Speed, "Kecepatan", onClick = { activeSheet = if (activeSheet == ActiveSheet.SPEED) ActiveSheet.NONE else ActiveSheet.SPEED }, selected = activeSheet == ActiveSheet.SPEED)
                    ToolButton(Icons.Filled.Layers, "Overlay", onClick = { activeSheet = if (activeSheet == ActiveSheet.OVERLAY) ActiveSheet.NONE else ActiveSheet.OVERLAY }, selected = activeSheet == ActiveSheet.OVERLAY)
                    ToolButton(Icons.Filled.TextFields, "Teks", onClick = { activeSheet = if (activeSheet == ActiveSheet.TEXT) ActiveSheet.NONE else ActiveSheet.TEXT }, selected = activeSheet == ActiveSheet.TEXT)
                    ToolButton(Icons.Filled.EmojiEmotions, "Stiker", onClick = { activeSheet = if (activeSheet == ActiveSheet.STICKER) ActiveSheet.NONE else ActiveSheet.STICKER }, selected = activeSheet == ActiveSheet.STICKER)
                    if (isArm64) {
                        ToolButton(Icons.Filled.Subtitles, "Teks auto", onClick = { activeSheet = if (activeSheet == ActiveSheet.CAPTIONS) ActiveSheet.NONE else ActiveSheet.CAPTIONS }, selected = activeSheet == ActiveSheet.CAPTIONS)
                    }
                    ToolButton(Icons.Filled.Mic, "Voiceover", onClick = { activeSheet = if (activeSheet == ActiveSheet.VOICEOVER) ActiveSheet.NONE else ActiveSheet.VOICEOVER }, selected = activeSheet == ActiveSheet.VOICEOVER)
                    ToolButton(Icons.Filled.RecordVoiceOver, "TTS", onClick = { activeSheet = if (activeSheet == ActiveSheet.TTS) ActiveSheet.NONE else ActiveSheet.TTS }, selected = activeSheet == ActiveSheet.TTS)
                    ToolButton(Icons.Filled.Diamond, "Keyframe", onClick = { activeSheet = if (activeSheet == ActiveSheet.KEYFRAME) ActiveSheet.NONE else ActiveSheet.KEYFRAME }, selected = activeSheet == ActiveSheet.KEYFRAME)
                    ToolButton(Icons.Filled.MusicNote, "Audio", onClick = { audioTab = 0; activeSheet = if (activeSheet == ActiveSheet.AUDIO) ActiveSheet.NONE else ActiveSheet.AUDIO }, selected = activeSheet == ActiveSheet.AUDIO && audioTab != 2)
                    ToolButton(Icons.Filled.AutoAwesome, "Efek", onClick = { activeSheet = if (activeSheet == ActiveSheet.EFFECTS) ActiveSheet.NONE else ActiveSheet.EFFECTS }, selected = activeSheet == ActiveSheet.EFFECTS)
                    ToolButton(Icons.Filled.FilterVintage, "Filter", onClick = { activeSheet = if (activeSheet == ActiveSheet.FILTER) ActiveSheet.NONE else ActiveSheet.FILTER }, selected = activeSheet == ActiveSheet.FILTER)
                    ToolButton(Icons.Filled.Animation, "Animasi", onClick = { activeSheet = if (activeSheet == ActiveSheet.ANIMATION) ActiveSheet.NONE else ActiveSheet.ANIMATION }, selected = activeSheet == ActiveSheet.ANIMATION)
                    ToolButton(Icons.Filled.VolumeUp, "Volume", onClick = { audioTab = 2; activeSheet = ActiveSheet.AUDIO }, selected = activeSheet == ActiveSheet.AUDIO && audioTab == 2)
                    ToolButton(Icons.Filled.Delete, "Hapus", onClick = vm::deleteSelected, enabled = selected != null)
                    ToolButton(Icons.Filled.KeyboardArrowLeft, "Ke kiri", onClick = { vm.move(-1) }, enabled = selectedMain != null && mainClips.first().id != selectedMain.id)
                    ToolButton(Icons.Filled.KeyboardArrowRight, "Ke kanan", onClick = { vm.move(1) }, enabled = selectedMain != null && mainClips.last().id != selectedMain.id)
                    ToolButton(Icons.Filled.PersonRemove, "Cutout", onClick = { activeSheet = if (activeSheet == ActiveSheet.CUTOUT) ActiveSheet.NONE else ActiveSheet.CUTOUT }, selected = activeSheet == ActiveSheet.CUTOUT)
                    ToolButton(Icons.Filled.Tune, "Stabil", onClick = { activeSheet = if (activeSheet == ActiveSheet.STABILIZE) ActiveSheet.NONE else ActiveSheet.STABILIZE }, selected = activeSheet == ActiveSheet.STABILIZE)
                    ToolButton(Icons.Filled.GraphicEq, "Bising", onClick = { activeSheet = if (activeSheet == ActiveSheet.NOISE_REDUCTION) ActiveSheet.NONE else ActiveSheet.NOISE_REDUCTION }, selected = activeSheet == ActiveSheet.NOISE_REDUCTION)
                    ToolButton(Icons.Filled.AutoFixHigh, "Auto Cut", onClick = { activeSheet = if (activeSheet == ActiveSheet.AUTO_CUT) ActiveSheet.NONE else ActiveSheet.AUTO_CUT }, selected = activeSheet == ActiveSheet.AUTO_CUT)
                    ToolButton(Icons.Filled.CenterFocusStrong, "Lacak", onClick = { activeSheet = if (activeSheet == ActiveSheet.TRACKING) ActiveSheet.NONE else ActiveSheet.TRACKING }, selected = activeSheet == ActiveSheet.TRACKING)
                    ToolButton(Icons.Filled.ViewCarousel, "Template", onClick = { activeSheet = if (activeSheet == ActiveSheet.TEMPLATE) ActiveSheet.NONE else ActiveSheet.TEMPLATE }, selected = activeSheet == ActiveSheet.TEMPLATE)
                    ToolButton(Icons.Filled.AspectRatio, "Format", onClick = { activeSheet = if (activeSheet == ActiveSheet.FORMAT) ActiveSheet.NONE else ActiveSheet.FORMAT }, selected = activeSheet == ActiveSheet.FORMAT)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimControl(clip: Clip, onCommit: (Long, Long) -> Unit) {
    var range by remember(clip.id, clip.sourceInMs, clip.sourceOutMs) {
        mutableStateOf(clip.sourceInMs.toFloat()..clip.sourceOutMs.toFloat())
    }
    Column(Modifier.fillMaxWidth().background(Tokens.surface).padding(horizontal = Spacing.s16)) {
        RangeSlider(
            value = range,
            onValueChange = { r -> if (r.endInclusive - r.start >= EditRules.MIN_CLIP_MS) range = r },
            onValueChangeFinished = { onCommit(range.start.toLong(), range.endInclusive.toLong()) },
            valueRange = 0f..clip.sourceDurationMs.toFloat(),
            modifier = Modifier.semantics { contentDescription = "Titik awal dan akhir potongan klip terpilih" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Awal ${formatTimecode(range.start.toLong())}", style = TimecodeStyle, color = Tokens.textMuted)
            Text("Akhir ${formatTimecode(range.endInclusive.toLong())}", style = TimecodeStyle, color = Tokens.textMuted)
        }
    }
}

@Composable
private fun Message(title: String, body: String?, action: String?, onAction: (() -> Unit)?) {
    Column(Modifier.fillMaxSize().padding(Spacing.s24), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Tokens.text)
        body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.textMuted, modifier = Modifier.padding(vertical = Spacing.s8)) }
        if (action != null && onAction != null) AppButton(action, onClick = onAction)
    }
}
