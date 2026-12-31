package com.example.ashguard.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * AshGuard design tokens for one theme.
 *
 * Management screens follow the system light/dark setting. The PIN lock screen stays a focused
 * dark navy surface in both themes, so its dedicated tokens keep the same values.
 */
@Immutable
data class AshColorPalette(
    // Brand & actions
    val primary: Color,
    val primaryPressed: Color,
    val primaryContainer: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val onPrimaryContainer: Color,

    // Dark, focused surfaces (PIN screens)
    val navy: Color,
    val navySurface: Color,
    val navyElevated: Color,
    val navyOutline: Color,
    val pinAccent: Color,
    val pinTextPrimary: Color,
    val pinTextSecondary: Color,
    val pinDotEmpty: Color,
    val pinError: Color,
    val pinErrorContainer: Color,
    val pinWarning: Color,
    val pinWarningContainer: Color,
    val pinSuccess: Color,
    val pinSuccessContainer: Color,

    // Surfaces & text
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val outline: Color,
    val outlineStrong: Color,

    // Feedback
    val success: Color,
    val successContainer: Color,
    val error: Color,
    val errorPressed: Color,
    val errorContainer: Color,
    val warning: Color,
    val warningContainer: Color,

    // Disabled & overlays
    val disabledContainer: Color,
    val disabledContent: Color,
    val scrim: Color,
)

internal val LightAshPalette = AshColorPalette(
    primary = Color(0xFF2457D6),
    primaryPressed = Color(0xFF1B43AA),
    primaryContainer = Color(0xFFE8EEFF),
    primarySoft = Color(0xFFF2F6FF),
    onPrimary = Color(0xFFFFFFFF),
    onPrimaryContainer = Color(0xFF17398F),

    navy = Color(0xFF101A2C),
    navySurface = Color(0xFF18253B),
    navyElevated = Color(0xFF21324D),
    navyOutline = Color(0xFF2A3B56),
    pinAccent = Color(0xFF8FB0FF),
    pinTextPrimary = Color(0xFFFFFFFF),
    pinTextSecondary = Color(0xFFAAB5C7),
    pinDotEmpty = Color(0xFF8794A8),
    pinError = Color(0xFFFF7581),
    pinErrorContainer = Color(0xFF3A202B),
    pinWarning = Color(0xFFF3B663),
    pinWarningContainer = Color(0xFF362B1D),
    pinSuccess = Color(0xFF6ED7AD),
    pinSuccessContainer = Color(0xFF173A33),

    background = Color(0xFFF6F8FC),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEEF2F8),
    textPrimary = Color(0xFF172033),
    textSecondary = Color(0xFF687386),
    outline = Color(0xFFDCE2EC),
    outlineStrong = Color(0xFFC3CEDD),

    success = Color(0xFF16845B),
    successContainer = Color(0xFFE6F4ED),
    error = Color(0xFFC83D4B),
    errorPressed = Color(0xFFA62D3B),
    errorContainer = Color(0xFFFCECEE),
    warning = Color(0xFFA96508),
    warningContainer = Color(0xFFFDF2DF),

    disabledContainer = Color(0xFFE4E9F2),
    disabledContent = Color(0xFF8E99AC),
    scrim = Color(0x660B1322),
)

internal val DarkAshPalette = LightAshPalette.copy(
    primary = Color(0xFF9DBBFF),
    primaryPressed = Color(0xFF7FA3F5),
    primaryContainer = Color(0xFF1F3157),
    primarySoft = Color(0xFF17233A),
    onPrimary = Color(0xFF0C1A35),
    onPrimaryContainer = Color(0xFFC9D9FF),

    // navy / pin* tokens intentionally stay the same so PIN surfaces remain focused and dark.

    background = Color(0xFF0E1522),
    surface = Color(0xFF151E30),
    surfaceMuted = Color(0xFF1E2A40),
    textPrimary = Color(0xFFEEF3FB),
    textSecondary = Color(0xFFA4B0C4),
    outline = Color(0xFF2A3850),
    outlineStrong = Color(0xFF41536F),

    success = Color(0xFF6ED7AD),
    successContainer = Color(0xFF173A33),
    error = Color(0xFFFF8A96),
    errorPressed = Color(0xFFE57380),
    errorContainer = Color(0xFF3B2027),
    warning = Color(0xFFF3B663),
    warningContainer = Color(0xFF382C1C),

    disabledContainer = Color(0xFF222D3F),
    disabledContent = Color(0xFF7F8CA1),
    scrim = Color(0x99060C16),
)

internal val LocalAshColors = staticCompositionLocalOf { LightAshPalette }

/** Access the active AshGuard palette from Compose content. */
object AshTheme {
    val colors: AshColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalAshColors.current
}
