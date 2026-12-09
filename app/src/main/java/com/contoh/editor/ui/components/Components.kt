package com.contoh.editor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.contoh.editor.domain.SpeedPoint
import com.contoh.editor.ui.theme.AppTheme
import com.contoh.editor.ui.theme.ChromaSwatches
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.SwatchToken
import com.contoh.editor.ui.theme.TextSwatches
import com.contoh.editor.ui.theme.Tokens
import kotlin.math.roundToInt

enum class ButtonVariant { Primary, Secondary, Ghost, Danger }

// Tinggi visual. Area sentuh tetap minimal 48dp (Button Material 3 menjaganya).
enum class ButtonSize(val height: Dp) { Sm(40.dp), Md(48.dp), Lg(56.dp) }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(Corners.md)
    val m = modifier
        .heightIn(min = size.height)
        .semantics { if (loading) stateDescription = "Sedang diproses" }
    val active = enabled && !loading
    val content: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
            Spacer(Modifier.width(Spacing.s8))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.s8))
        }
        Text(text) // label tetap tampil saat loading
    }
    when (variant) {
        ButtonVariant.Primary -> Button(onClick = onClick, modifier = m, enabled = active, shape = shape, content = content)
        ButtonVariant.Secondary -> OutlinedButton(
            onClick = onClick, modifier = m, enabled = active, shape = shape,
            border = BorderStroke(1.dp, Tokens.borderInput), content = content,
        )
        ButtonVariant.Ghost -> TextButton(onClick = onClick, modifier = m, enabled = active, shape = shape, content = content)
        ButtonVariant.Danger -> Button(
            onClick = onClick, modifier = m, enabled = active, shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = Tokens.danger, contentColor = Tokens.onDanger),
            content = content,
        )
    }
}

@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Corners.pill))
            .background(AppTheme.colors.premium)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            "PRO",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onPremium,
        )
    }
}

// Tombol di toolbar bawah editor: ikon 24dp + label. Minimal 64 x 72dp.
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    locked: Boolean = false,
    enabled: Boolean = true,
) {
    val tint: Color = when {
        !enabled -> Tokens.textMuted.copy(alpha = 0.5f)
        selected -> Tokens.accent
        else -> Tokens.text
    }
    Box(
        modifier = modifier
            .sizeIn(minWidth = Sizes.touchMin + 16.dp, minHeight = Sizes.toolbarBottom)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                if (locked) stateDescription = "Fitur Pro"
            }
            .padding(horizontal = Spacing.s8, vertical = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
        if (locked) ProBadge(Modifier.align(Alignment.TopEnd))
    }
}

// Tab pilihan (mis. Teks / Template / Teks otomatis). Terpilih ditandai warna + latar + tebal, bukan warna saja.
@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .heightIn(min = Sizes.touchMin)
                    .clip(RoundedCornerShape(Corners.pill))
                    .background(if (isSelected) Tokens.surfaceRaised else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = Spacing.s16),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) Tokens.accent else Tokens.textMuted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}


data class PresetOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/** Grid pilihan preset orisinal (efek, filter, transisi, animasi, stiker). Tanpa hex mentah. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetGridPicker(
    options: List<PresetOption>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        options.forEach { opt ->
            val isSel = opt.key == selectedKey
            Column(
                modifier = Modifier
                    .sizeIn(minWidth = Sizes.tileMin, minHeight = Sizes.tileMin)
                    .clip(RoundedCornerShape(Corners.md))
                    .background(if (isSel) Tokens.surfaceRaised else Tokens.bg)
                    .border(
                        width = if (isSel) Sizes.playheadWidth else 1.dp,
                        color = if (isSel) Tokens.accent else Tokens.border,
                        shape = RoundedCornerShape(Corners.md),
                    )
                    .clickable(role = Role.RadioButton, onClick = { onSelect(opt.key) })
                    .semantics {
                        contentDescription = opt.label
                        selected = isSel
                    }
                    .padding(Spacing.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = opt.icon,
                    contentDescription = null,
                    tint = if (isSel) Tokens.accent else Tokens.text,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.size(Spacing.s4))
                Text(
                    text = opt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) Tokens.accent else Tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Editor kurva kecepatan (0.1x..10x) dengan titik yang bisa diseret. */
@Composable
fun SpeedCurveEditor(
    points: List<SpeedPoint>,
    onUpdatePoint: (index: Int, newSpeed: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safePoints = if (points.size >= 2) points else listOf(
        SpeedPoint(0f, 1f), SpeedPoint(0.25f, 1f), SpeedPoint(0.5f, 1f), SpeedPoint(0.75f, 1f), SpeedPoint(1f, 1f),
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.curveHeight)
                .clip(RoundedCornerShape(Corners.md))
                .background(Tokens.bg)
                .border(1.dp, Tokens.border, RoundedCornerShape(Corners.md))
                .padding(Spacing.s12),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.curveHeight)
                    .pointerInput(safePoints) {
                        var activeIdx = -1
                        detectDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                activeIdx = safePoints.indices.minByOrNull { idx ->
                                    kotlin.math.abs(safePoints[idx].fraction * w - offset.x)
                                } ?: -1
                            },
                            onDragEnd = { activeIdx = -1 },
                        ) { change, _ ->
                            change.consume()
                            if (activeIdx in safePoints.indices) {
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val normY = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                                val speed = 0.1f + normY * 9.9f
                                onUpdatePoint(activeIdx, speed)
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val baseY = h * (1f - (1f - 0.1f) / 9.9f)
                drawLine(Tokens.border, Offset(0f, baseY), Offset(w, baseY), strokeWidth = 2f)

                val path = Path()
                safePoints.forEachIndexed { idx, pt ->
                    val x = pt.fraction * w
                    val normY = ((pt.speed - 0.1f) / 9.9f).coerceIn(0f, 1f)
                    val y = h * (1f - normY)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, Tokens.accent, style = Stroke(width = 4f))

                safePoints.forEach { pt ->
                    val x = pt.fraction * w
                    val normY = ((pt.speed - 0.1f) / 9.9f).coerceIn(0f, 1f)
                    val y = h * (1f - normY)
                    drawCircle(Tokens.playhead, radius = 12f, center = Offset(x, y))
                    drawCircle(Tokens.accent, radius = 8f, center = Offset(x, y))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            safePoints.forEach { pt ->
                Text(
                    "${((pt.speed * 10f).roundToInt() / 10f)}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = Tokens.textMuted,
                )
            }
        }
    }
}

/** Kontrol aksesibel skala, rotasi, dan opasitas untuk Overlay & Stiker (alternatif gestur). */
@Composable
fun TransformControlsPanel(
    scale: Float,
    rotationDeg: Float,
    opacity: Float?,
    onScaleChange: (Float) -> Unit,
    onRotationChange: (Float) -> Unit,
    onOpacityChange: ((Float) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        LabeledSliderRow(
            label = "Skala",
            valueText = "${(scale * 100f).roundToInt()}%",
            value = scale,
            valueRange = 0.2f..3.0f,
            step = 0.1f,
            onValueChange = onScaleChange,
        )
        LabeledSliderRow(
            label = "Rotasi",
            valueText = "${rotationDeg.roundToInt()}°",
            value = rotationDeg,
            valueRange = -180f..180f,
            step = 5f,
            onValueChange = onRotationChange,
        )
        if (opacity != null && onOpacityChange != null) {
            LabeledSliderRow(
                label = "Opasitas",
                valueText = "${(opacity * 100f).roundToInt()}%",
                value = opacity,
                valueRange = 0f..1f,
                step = 0.05f,
                onValueChange = onOpacityChange,
            )
        }
    }
}

/** Indikator level mikrofon real-time (0f..1f) tanpa warna hex mentah. */
@Composable
fun MicLevelMeter(
    level: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = level.coerceIn(0f, 1f)
    val barColor = when {
        clamped > 0.85f -> Tokens.danger
        clamped > 0.6f -> Tokens.warning
        else -> Tokens.success
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Sizes.meterHeight)
            .clip(RoundedCornerShape(Corners.pill))
            .background(Tokens.bg)
            .border(1.dp, Tokens.border, RoundedCornerShape(Corners.pill))
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped.coerceAtLeast(0.02f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(Corners.pill))
                .background(barColor),
        )
    }
}

/** Kartu unduh model Whisper on-device dengan progres, resume, dan pesan privasi. */
@Composable
fun ModelDownloadProgressCard(
    title: String,
    sizeLabel: String,
    downloadedBytes: Long,
    totalBytes: Long,
    isDownloading: Boolean,
    errorText: String?,
    onStartOrResume: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Corners.md))
            .background(Tokens.surfaceRaised)
            .padding(Spacing.s12),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = Tokens.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Ukuran $sizeLabel • Diproses lokal di HP, tidak ada audio dikirim keluar", style = MaterialTheme.typography.labelSmall, color = Tokens.textMuted)
            }
        }
        if (isDownloading) {
            val pct = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(Spacing.s4))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${(pct * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Tokens.accent)
                AppButton("Batal", size = ButtonSize.Sm, variant = ButtonVariant.Ghost, onClick = onCancel)
            }
        } else {
            errorText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.danger) }
            AppButton(
                text = if (downloadedBytes > 0L) "Lanjutkan unduhan" else "Unduh model",
                icon = Icons.Filled.CloudDownload,
                size = ButtonSize.Sm,
                onClick = onStartOrResume,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Penanda keyframe berbentuk belah ketupat sepanjang durasi item. */
@Composable
fun KeyframeTrackBar(
    keyframeFractions: List<Float>,
    currentFraction: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Sizes.meterHeight)
            .clip(RoundedCornerShape(Corners.sm))
            .background(Tokens.bg)
            .border(1.dp, Tokens.border, RoundedCornerShape(Corners.sm)),
        contentAlignment = Alignment.CenterStart,
    ) {
        BoxWithIndicator(currentFraction, Tokens.playhead)
        keyframeFractions.forEach { frac ->
            BoxWithIndicator(frac, Tokens.accent, isDiamond = true)
        }
    }
}

@Composable
private fun BoxWithIndicator(fraction: Float, color: Color, isDiamond: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val leftWeight = fraction.coerceIn(0.001f, 0.999f)
        Spacer(Modifier.weight(leftWeight))
        Box(
            modifier = Modifier
                .size(if (isDiamond) Sizes.keyframeDiamond else 2.dp)
                .then(if (isDiamond) Modifier.rotate(45f) else Modifier.fillMaxHeight())
                .background(color),
        )
        Spacer(Modifier.weight((1f - leftWeight).coerceAtLeast(0.001f)))
    }
}

/** Daftar font bawaan + font lokal (.ttf/.otf) dengan tombol impor. */
@Composable
fun FontListPicker(
    fonts: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    onImportFont: () -> Unit,
    errorText: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        errorText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tokens.danger) }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            fonts.forEach { (key, label) ->
                val isSel = key == selectedKey
                Row(
                    modifier = Modifier
                        .heightIn(min = Sizes.fontRowHeight)
                        .clip(RoundedCornerShape(Corners.pill))
                        .background(if (isSel) Tokens.surfaceRaised else Tokens.bg)
                        .border(1.dp, if (isSel) Tokens.accent else Tokens.border, RoundedCornerShape(Corners.pill))
                        .clickable { onSelect(key) }
                        .padding(horizontal = Spacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
                ) {
                    Icon(Icons.Filled.FontDownload, contentDescription = null, tint = if (isSel) Tokens.accent else Tokens.textMuted, modifier = Modifier.size(16.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (isSel) Tokens.accent else Tokens.text)
                }
            }
            AppButton("Impor font", size = ButtonSize.Sm, variant = ButtonVariant.Secondary, onClick = onImportFont)
        }
    }
}

/** Pemilih warna kunci chroma (hijau layar, biru layar, dll.) dari token tanpa hex mentah. */
@Composable
fun ChromaColorPicker(
    selectedColorArgb: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ColorSwatchPicker(
        selectedColorArgb = selectedColorArgb,
        onSelect = onSelect,
        swatches = ChromaSwatches.all,
        modifier = modifier,
    )
}

/** Tombol bandingkan Sebelum / Sesudah (mis. untuk Reduksi Bising & Efek). */
@Composable
fun CompareBeforeAfterToggle(
    isComparingBefore: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedTabs(
        options = listOf("Sesudah", "Sebelum (Asli)"),
        selectedIndex = if (isComparingBefore) 1 else 0,
        onSelect = { idx -> onToggle(idx == 1) },
        modifier = modifier,
    )
}

@Composable
fun ColorSwatchPicker(
    selectedColorArgb: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    swatches: List<SwatchToken> = TextSwatches.all,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        swatches.forEach { sw ->
            val argb = sw.color.toArgb()
            val isSelected = argb == selectedColorArgb
            Box(
                modifier = Modifier
                    .size(Sizes.swatchTouch)
                    .clickable(role = Role.RadioButton, onClick = { onSelect(argb) })
                    .semantics {
                        contentDescription = sw.label
                        selected = isSelected
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(Sizes.swatchVisual)
                        .clip(CircleShape)
                        .background(sw.color)
                        .border(
                            width = if (isSelected) Sizes.playheadWidth else 1.dp,
                            color = if (isSelected) Tokens.accent else Tokens.borderInput,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        val iconTint = if (sw.key == "white" || sw.key == "yellow" || sw.key == "cream") {
                            Tokens.onAccent
                        } else {
                            Tokens.text
                        }
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Tokens.text)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = Tokens.accent)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onValueChange((value - step).coerceIn(valueRange.start, valueRange.endInclusive)) },
                enabled = enabled && value > valueRange.start,
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Kurangi $label", tint = Tokens.text)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .semantics { stateDescription = "$label $valueText" },
            )
            IconButton(
                onClick = { onValueChange((value + step).coerceIn(valueRange.start, valueRange.endInclusive)) },
                enabled = enabled && value < valueRange.endInclusive,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah $label", tint = Tokens.text)
            }
        }
    }
}

@Composable
fun TrackHeaderBadge(
    icon: ImageVector,
    label: String,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(Sizes.trackHeaderWidth)
            .clip(RoundedCornerShape(Corners.sm))
            .background(trackColor)
            .padding(horizontal = Spacing.s4, vertical = Spacing.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Tokens.text, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Tokens.text, maxLines = 1)
    }
}
