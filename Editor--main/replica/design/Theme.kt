package com.contoh.editor.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

// Warna di luar skema Material (timeline, Pro, status). Dibaca lewat AppTheme.colors.
@Immutable
data class AppColors(
    val success: Color,
    val warning: Color,
    val premium: Color,
    val onPremium: Color,
    val playhead: Color,
    val trackVideo: Color,
    val trackOverlay: Color,
    val trackText: Color,
    val trackAudio: Color,
)

private val LocalAppColors = staticCompositionLocalOf<AppColors> {
    error("Bungkus layar Anda dengan AppTheme { ... }")
}

object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current
}

private val appColors = AppColors(
    success = Tokens.success,
    warning = Tokens.warning,
    premium = Tokens.premium,
    onPremium = Tokens.onPremium,
    playhead = Tokens.playhead,
    trackVideo = Tokens.trackVideo,
    trackOverlay = Tokens.trackOverlay,
    trackText = Tokens.trackText,
    trackAudio = Tokens.trackAudio,
)

// Aplikasi ini gelap saja di v1 (lihat tokens.json: area video dikelilingi warna netral).
private val AppColorScheme = darkColorScheme(
    primary = Tokens.accent,
    onPrimary = Tokens.onAccent,
    background = Tokens.bg,
    onBackground = Tokens.text,
    surface = Tokens.surface,
    onSurface = Tokens.text,
    surfaceVariant = Tokens.surfaceRaised,
    onSurfaceVariant = Tokens.textMuted,
    surfaceContainer = Tokens.surface,
    surfaceContainerHigh = Tokens.surfaceRaised,
    surfaceContainerHighest = Tokens.surfaceRaised,
    outline = Tokens.borderInput,
    outlineVariant = Tokens.border,
    error = Tokens.danger,
    onError = Tokens.onDanger,
)

private fun TypeToken.style() = TextStyle(
    fontSize = size,
    lineHeight = line,
    fontWeight = FontWeight(weight),
)

private val AppTypography = Typography(
    displaySmall = TypeScale.display.style(),
    headlineMedium = TypeScale.xl.style(),
    titleLarge = TypeScale.lg.style(),
    bodyLarge = TypeScale.base.style(),
    bodyMedium = TypeScale.sm.style(),
    labelLarge = TypeScale.sm.style().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = TypeScale.xs.style(),
    labelSmall = TypeScale.xs.style(),
)

// Untuk timecode dan angka yang berubah cepat: angka rata supaya tidak "bergoyang".
val TimecodeStyle: TextStyle = TypeScale.sm.style().copy(fontFeatureSettings = "tnum")

private val AppShapes = Shapes(
    small = RoundedCornerShape(Corners.sm),
    medium = RoundedCornerShape(Corners.md),
    large = RoundedCornerShape(Corners.lg),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = AppColorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
