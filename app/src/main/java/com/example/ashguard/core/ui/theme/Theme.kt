package com.example.ashguard.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * AshGuard uses a fixed, brand-owned palette rather than dynamic system colors so that
 * selection, feedback and security states always stay visually consistent.
 */
private val AshColorScheme = lightColorScheme(
    primary = AshColors.Primary,
    onPrimary = AshColors.OnPrimary,
    primaryContainer = AshColors.PrimaryContainer,
    onPrimaryContainer = AshColors.OnPrimaryContainer,
    secondary = AshColors.TextSecondary,
    onSecondary = AshColors.OnPrimary,
    secondaryContainer = AshColors.SurfaceMuted,
    onSecondaryContainer = AshColors.TextPrimary,
    tertiary = AshColors.Success,
    onTertiary = AshColors.OnPrimary,
    background = AshColors.Background,
    onBackground = AshColors.TextPrimary,
    surface = AshColors.Surface,
    onSurface = AshColors.TextPrimary,
    surfaceVariant = AshColors.SurfaceMuted,
    onSurfaceVariant = AshColors.TextSecondary,
    outline = AshColors.Outline,
    outlineVariant = AshColors.Outline,
    error = AshColors.Error,
    onError = AshColors.OnPrimary,
    errorContainer = AshColors.ErrorContainer,
    onErrorContainer = AshColors.Error,
    scrim = AshColors.Scrim,
    surfaceContainer = AshColors.Surface,
    surfaceContainerHigh = AshColors.Surface,
    surfaceContainerHighest = AshColors.Surface,
    surfaceContainerLow = AshColors.Surface,
    surfaceContainerLowest = AshColors.Surface,
)

@Composable
fun AshGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AshColorScheme,
        typography = AshTypography,
        shapes = AshMaterialShapes,
        content = content,
    )
}
