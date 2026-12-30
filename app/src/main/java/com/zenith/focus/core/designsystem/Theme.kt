package com.zenith.focus.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val EtherealColorScheme = lightColorScheme(
    primary = OrbitalCoral,
    onPrimary = Color.White,
    primaryContainer = EtherealSurfaceVariant,
    secondary = OrbitalViolet,
    onSecondary = Color.White,
    secondaryContainer = OrbitalVioletSoft,
    background = EtherealCanvas,
    surface = EtherealSurface,
    surfaceVariant = EtherealSurfaceVariant,
    onBackground = EtherealTextPrimary,
    onSurface = EtherealTextPrimary,
    outline = EtherealBorder
)

private val DarkColorScheme = androidx.compose.material3.darkColorScheme(
    primary = DarkEarthColors.camelOchre,
    secondary = OrbitalMint,
    background = DarkEarthColors.canvas,
    surface = DarkEarthColors.surface,
    surfaceVariant = DarkEarthColors.surfaceVariant,
    onBackground = DarkEarthColors.textPrimary,
    onSurface = DarkEarthColors.textPrimary,
    outline = DarkEarthColors.border
)

@Composable
fun ZenithFocusTheme(
    darkTheme: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalEarthColors provides if (darkTheme) DarkEarthColors else LightEarthColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else EtherealColorScheme,
            content = content
        )
    }
}

