package com.cricketlivescore.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OledDarkColorScheme = darkColorScheme(
    primary = LiveEmerald,
    onPrimary = OledBackground,
    primaryContainer = LiveEmeraldContainer,
    onPrimaryContainer = LiveEmerald,
    secondary = FormatBlue,
    onSecondary = OledBackground,
    secondaryContainer = SurfaceElevatedHigh,
    onSecondaryContainer = TextPrimary,
    background = OledBackground,
    onBackground = TextPrimary,
    surface = SurfaceElevated,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedHigh,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderStrong,
    error = ErrorCoral,
    onError = OledBackground,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = ErrorCoral
)

@Composable
fun CricketLiveScoreTheme(
    cardTheme: OledCardTheme = OledCardTheme.OBSIDIAN_EMERALD,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = cardTheme.accent,
        onPrimary = OledBackground,
        primaryContainer = cardTheme.accentContainer,
        onPrimaryContainer = cardTheme.accent,
        secondary = FormatBlue,
        onSecondary = OledBackground,
        secondaryContainer = cardTheme.surfaceHigh,
        onSecondaryContainer = cardTheme.primaryText,
        background = OledBackground,
        onBackground = cardTheme.primaryText,
        surface = cardTheme.background,
        onSurface = cardTheme.primaryText,
        surfaceVariant = cardTheme.surfaceHigh,
        onSurfaceVariant = cardTheme.secondaryText,
        outline = cardTheme.subtleBorder,
        outlineVariant = cardTheme.accent.copy(alpha = 0.45f),
        error = ErrorCoral,
        onError = OledBackground,
        errorContainer = ErrorCoralContainer,
        onErrorContainer = ErrorCoral
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = CricketTypography,
        content = content
    )
}
