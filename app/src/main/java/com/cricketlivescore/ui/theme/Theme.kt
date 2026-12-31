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
fun CricketLiveScoreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledDarkColorScheme,
        typography = CricketTypography,
        content = content
    )
}
