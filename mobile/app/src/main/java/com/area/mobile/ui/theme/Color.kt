package com.area.mobile.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light palette
val LightBg = Color(0xFFF2F5F6)
val LightSurface = Color(0xFFFFFFFF)
val LightSurface2 = Color(0xFFE8EEF0)
val LightBorder = Color(0xFFCBD5D8)
val LightBorderStrong = Color(0xFF66767C)
val LightText = Color(0xFF0B1214)
val LightTextMuted = Color(0xFF44545A)
val LightAccent = Color(0xFF006879)
val LightAccentHover = Color(0xFF004E5B)
val LightOnAccent = Color(0xFFFFFFFF)
val LightSuccess = Color(0xFF13683A)
val LightWarning = Color(0xFF7A5200)
val LightDanger = Color(0xFFB3261E)
val LightFocus = Color(0xFF0B1214)

// Light - Color vision mode
val LightCvdSuccess = Color(0xFF0050B0)
val LightCvdWarning = Color(0xFF6E5600)
val LightCvdDanger = Color(0xFFB0006E)

// Dark palette
val DarkBg = Color(0xFF0B0F10)
val DarkSurface = Color(0xFF12181A)
val DarkSurface2 = Color(0xFF1B2427)
val DarkBorder = Color(0xFF2C373B)
val DarkBorderStrong = Color(0xFF7E8F95)
val DarkText = Color(0xFFF2F7F8)
val DarkTextMuted = Color(0xFFAEBEC3)
val DarkAccent = Color(0xFF7FE3F0)
val DarkAccentHover = Color(0xFFA6EEF7)
val DarkOnAccent = Color(0xFF04171B)
val DarkSuccess = Color(0xFF7FDBA3)
val DarkWarning = Color(0xFFF2C46D)
val DarkDanger = Color(0xFFFF9EA7)
val DarkFocus = Color(0xFFFFFFFF)

// Dark - Color vision mode
val DarkCvdSuccess = Color(0xFF7AB8FF)
val DarkCvdWarning = Color(0xFFF0E442)
val DarkCvdDanger = Color(0xFFFF8FD0)

@Immutable
data class AreaExtraColors(
    val success: Color,
    val warning: Color,
    val accentHover: Color,
    val focus: Color,
    val logo: Color,
    val surfaceOverlay: Color
)

val LocalAreaExtraColors = staticCompositionLocalOf {
    AreaExtraColors(
        success = LightSuccess,
        warning = LightWarning,
        accentHover = LightAccentHover,
        focus = LightFocus,
        logo = LightText,
        surfaceOverlay = LightSurface.copy(alpha = 0.80f)
    )
}

val AreaLightColorScheme: ColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurface2,
    surfaceContainerHigh = LightSurface2,
    onSurfaceVariant = LightTextMuted,
    outline = LightBorderStrong,
    outlineVariant = LightBorder,
    error = LightDanger,
    onError = Color.White
)

val AreaDarkColorScheme: ColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurface2,
    surfaceContainerHigh = DarkSurface2,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorderStrong,
    outlineVariant = DarkBorder,
    error = DarkDanger,
    onError = DarkBg
)
