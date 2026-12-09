package com.area.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun AreaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorVisionMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseScheme = if (darkTheme) AreaDarkColorScheme else AreaLightColorScheme

    val colorScheme = if (colorVisionMode) {
        baseScheme.copy(
            error = if (darkTheme) DarkCvdDanger else LightCvdDanger
        )
    } else {
        baseScheme
    }

    val extraColors = AreaExtraColors(
        success = when {
            colorVisionMode && darkTheme -> DarkCvdSuccess
            colorVisionMode && !darkTheme -> LightCvdSuccess
            darkTheme -> DarkSuccess
            else -> LightSuccess
        },
        warning = when {
            colorVisionMode && darkTheme -> DarkCvdWarning
            colorVisionMode && !darkTheme -> LightCvdWarning
            darkTheme -> DarkWarning
            else -> LightWarning
        },
        accentHover = if (darkTheme) DarkAccentHover else LightAccentHover,
        focus = if (darkTheme) DarkFocus else LightFocus,
        logo = if (darkTheme) DarkText else LightText,
        surfaceOverlay = if (darkTheme) {
            DarkSurface.copy(alpha = 0.80f)
        } else {
            LightSurface.copy(alpha = 0.80f)
        }
    )

    CompositionLocalProvider(LocalAreaExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AreaTypography,
            shapes = AreaShapes,
            content = content
        )
    }
}
