package com.example.ashguard.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * AshGuard uses a brand-owned palette rather than dynamic system colors so selection, feedback
 * and security states stay visually consistent. Management screens follow the system light/dark
 * setting, while the PIN lock surface stays intentionally dark in both themes.
 */
private fun AshColorPalette.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = textSecondary,
        onSecondary = onPrimary,
        secondaryContainer = surfaceMuted,
        onSecondaryContainer = textPrimary,
        tertiary = success,
        onTertiary = onPrimary,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceMuted,
        onSurfaceVariant = textSecondary,
        outline = outline,
        outlineVariant = outline,
        error = error,
        onError = onPrimary,
        errorContainer = errorContainer,
        onErrorContainer = error,
        scrim = scrim,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        surfaceContainerLow = surface,
        surfaceContainerLowest = surface,
    )
}

private val LightAshColorScheme = LightAshPalette.toColorScheme(dark = false)
private val DarkAshColorScheme = DarkAshPalette.toColorScheme(dark = true)

@Composable
fun AshGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkAshPalette else LightAshPalette
    val colorScheme = if (darkTheme) DarkAshColorScheme else LightAshColorScheme

    CompositionLocalProvider(LocalAshColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AshTypography,
            shapes = AshMaterialShapes,
            content = content,
        )
    }
}
