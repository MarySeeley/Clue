package com.example.clue.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ForestGreen = Color(0xFF1B4332)
val MahoganyRed = Color(0xFF9E2A2B)
private val LightColors = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E8DC),
    onPrimaryContainer = Color(0xFF143728),
    inversePrimary = Color(0xFFA8D5B5),
    secondary = Color(0xFF386641),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4F0E6),
    onSecondaryContainer = Color(0xFF1B4332),
    tertiary = Color(0xFF588157),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBF2E9),
    onTertiaryContainer = Color(0xFF344E41),
    background = Color(0xFFFFFBF7),
    onBackground = Color(0xFF201A17),
    surface = Color.White,
    onSurface = Color(0xFF201A17),
    surfaceDim = Color(0xFFE1E8E2),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F9F6),
    surfaceContainer = Color(0xFFF1F6F2),
    surfaceContainerHigh = Color(0xFFEAF2EC),
    surfaceContainerHighest = Color(0xFFE4EEE6),
    surfaceVariant = Color(0xFFF0F3EF),
    onSurfaceVariant = Color(0xFF414A43),
    surfaceTint = ForestGreen,
    outline = Color(0xFF70796F),
    outlineVariant = Color(0xFFC8D0C9),
    error = MahoganyRed,
    onError = Color.White,
    errorContainer = Color(0xFFF8DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

@Composable
fun ClueTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
