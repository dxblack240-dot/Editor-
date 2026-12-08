// DIHASILKAN oleh generate_android.py dari tokens.json. JANGAN diedit tangan.
package com.contoh.editor.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Tokens {
    val bg = Color(0xFF0F172A)
    val surface = Color(0xFF192134)
    val surfaceRaised = Color(0xFF232D45)
    val border = Color(0xFF2F3B57)
    val borderInput = Color(0xFF8391AB)
    val text = Color(0xFFF8FAFC)
    val textMuted = Color(0xFFA7B3C7)
    val accent = Color(0xFFF472B6)
    val onAccent = Color(0xFF000000)
    val danger = Color(0xFFFF7A7A)
    val onDanger = Color(0xFF1A0A0A)
    val success = Color(0xFF5FD38D)
    val warning = Color(0xFFF2B84B)
    val premium = Color(0xFFE6C26A)
    val onPremium = Color(0xFF1B1608)
    val playhead = Color(0xFFFFFFFF)
    val trackVideo = Color(0xFF1E3A8A)
    val trackOverlay = Color(0xFF5B2A6E)
    val trackText = Color(0xFF5A4520)
    val trackAudio = Color(0xFF1D4D42)
    val accentAlt = Color(0xFF60A5FA)
    val onAccentAlt = Color(0xFF000000)
}

object Spacing {
    val s0 = 0.dp
    val s4 = 4.dp
    val s8 = 8.dp
    val s12 = 12.dp
    val s16 = 16.dp
    val s24 = 24.dp
    val s32 = 32.dp
    val s48 = 48.dp
    val s64 = 64.dp
}

object Corners {
    val sm = 6.dp
    val md = 12.dp
    val lg = 20.dp
    val pill = 999.dp
}

object Motion {
    const val fastMs = 120
    const val baseMs = 200
}

object Sizes {
    val touchMin = 48.dp
    val topBar = 56.dp
    val transportRow = 48.dp
    val toolbarBottom = 72.dp
    val timelineRuler = 24.dp
    val trackVideo = 56.dp
    val trackOther = 36.dp
    val playheadWidth = 2.dp
    val trimHandleVisible = 16.dp
    val trimHandleTouch = 48.dp
    val swatchVisual = 32.dp
    val swatchTouch = 48.dp
    val trackHeaderWidth = 56.dp
    val rulerTickMajor = 12.dp
    val rulerTickMinor = 6.dp
    val sheetMaxHeight = 340.dp
    val tileMin = 88.dp
    val curveHeight = 140.dp
    val transitionBadge = 28.dp
    val stickerBox = 96.dp
    val meterHeight = 20.dp
    val keyframeDiamond = 12.dp
    val fontRowHeight = 48.dp
}

data class TypeToken(val size: TextUnit, val line: TextUnit, val weight: Int)

object TypeScale {
    val xs = TypeToken(12.sp, 16.sp, 500)
    val sm = TypeToken(14.sp, 20.sp, 400)
    val base = TypeToken(16.sp, 24.sp, 400)
    val lg = TypeToken(20.sp, 28.sp, 600)
    val xl = TypeToken(28.sp, 34.sp, 700)
    val display = TypeToken(40.sp, 44.sp, 700)
}

data class SwatchToken(val key: String, val label: String, val color: Color)

object TextSwatches {
    val all = listOf(
        SwatchToken("white", "Putih", Color(0xFFFFFFFF)),
        SwatchToken("black", "Hitam", Color(0xFF111318)),
        SwatchToken("red", "Merah", Color(0xFFFF5A5F)),
        SwatchToken("orange", "Oranye", Color(0xFFFF924C)),
        SwatchToken("yellow", "Kuning", Color(0xFFFFD166)),
        SwatchToken("green", "Hijau", Color(0xFF5FD38D)),
        SwatchToken("teal", "Toska", Color(0xFF2EC4B6)),
        SwatchToken("sky", "Biru muda", Color(0xFF64B5F6)),
        SwatchToken("blue", "Biru", Color(0xFF4D7CFE)),
        SwatchToken("purple", "Ungu", Color(0xFFA78BFA)),
        SwatchToken("pink", "Merah muda", Color(0xFFF472B6)),
        SwatchToken("cream", "Krem", Color(0xFFFDE68A)),
    )
}

object ChromaSwatches {
    val all = listOf(
        SwatchToken("green", "Hijau layar", Color(0xFF00B140)),
        SwatchToken("blue", "Biru layar", Color(0xFF0047BB)),
        SwatchToken("cyan", "Sian", Color(0xFF00A3E0)),
        SwatchToken("magenta", "Magenta", Color(0xFFD81B60)),
        SwatchToken("white", "Putih", Color(0xFFFFFFFF)),
        SwatchToken("black", "Hitam", Color(0xFF111318)),
    )
}
