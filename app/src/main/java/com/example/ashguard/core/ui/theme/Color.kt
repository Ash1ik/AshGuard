package com.example.ashguard.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Centralized AshGuard palette.
 *
 * The main management screens stay light and calm, while PIN entry uses a focused navy surface.
 */
object AshColors {
    // Brand & actions
    val Primary = Color(0xFF2457D6)
    val PrimaryPressed = Color(0xFF1B43AA)
    val PrimaryContainer = Color(0xFFE8EEFF)
    val PrimarySoft = Color(0xFFF2F6FF)
    val OnPrimary = Color(0xFFFFFFFF)
    val OnPrimaryContainer = Color(0xFF17398F)

    // Dark, focused surfaces (PIN screens)
    val Navy = Color(0xFF101A2C)
    val NavySurface = Color(0xFF18253B)
    val NavyElevated = Color(0xFF21324D)
    val NavyOutline = Color(0xFF2A3B56)
    val PinAccent = Color(0xFF8FB0FF)
    val PinTextPrimary = Color(0xFFFFFFFF)
    val PinTextSecondary = Color(0xFFAAB5C7)
    val PinDotEmpty = Color(0xFF8794A8)
    val PinError = Color(0xFFFF7581)
    val PinErrorContainer = Color(0xFF3A202B)
    val PinWarning = Color(0xFFF3B663)
    val PinWarningContainer = Color(0xFF362B1D)
    val PinSuccess = Color(0xFF6ED7AD)
    val PinSuccessContainer = Color(0xFF173A33)

    // Light surfaces & text
    val Background = Color(0xFFF6F8FC)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFEEF2F8)
    val TextPrimary = Color(0xFF172033)
    val TextSecondary = Color(0xFF687386)
    val Outline = Color(0xFFDCE2EC)
    val OutlineStrong = Color(0xFFC3CEDD)

    // Feedback
    val Success = Color(0xFF16845B)
    val SuccessContainer = Color(0xFFE6F4ED)
    val Error = Color(0xFFC83D4B)
    val ErrorPressed = Color(0xFFA62D3B)
    val ErrorContainer = Color(0xFFFCECEE)
    val Warning = Color(0xFFA96508)
    val WarningContainer = Color(0xFFFDF2DF)

    // Disabled & overlays
    val DisabledContainer = Color(0xFFE4E9F2)
    val DisabledContent = Color(0xFF8E99AC)
    val Scrim = Color(0x660B1322)
}
