package com.spidy.ai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = NeonBlue,
    secondary = NeonPurple,
    background = NavyBackground,
    surface = NavySurface,
    surfaceVariant = NavySurfaceVariant,
    onPrimary = NavyBackground,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0077B6),
    secondary = Color(0xFF7B2CBF),
    background = Color(0xFFF4F7FF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE3EAFB),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF0A0E1F),
    onSurface = Color(0xFF0A0E1F),
    onSurfaceVariant = Color(0xFF4A5878)
)

@Composable
fun SpidyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
