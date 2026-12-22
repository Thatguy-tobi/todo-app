package com.daily.todo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2F2F4),
    onPrimary = Color(0xFF0E0F11),
    secondaryContainer = Color(0xFF2A2C31),
    onSecondaryContainer = Color(0xFFE6E6E9),
    background = Color(0xFF0E0F11),
    onBackground = Color(0xFFF2F2F4),
    surface = Color(0xFF0E0F11),
    onSurface = Color(0xFFF2F2F4),
    surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1C1D21),
    surfaceContainerHigh = Color(0xFF26282C),
    surfaceContainerHighest = Color(0xFF303237),
    onSurfaceVariant = Color(0xFF9A9CA3),
    outline = Color(0xFF4A4C52),
    outlineVariant = Color(0xFF2E3035),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B1B1F),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFE6E6EA),
    onSecondaryContainer = Color(0xFF1B1B1F),
    background = Color(0xFFF4F4F6),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFF4F4F6),
    onSurface = Color(0xFF1B1B1F),
    surfaceContainerLow = Color(0xFFFAFAFB),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDEDF0),
    surfaceContainerHighest = Color(0xFFE4E4E8),
    onSurfaceVariant = Color(0xFF6E7078),
    outline = Color(0xFFB8B9BF),
    outlineVariant = Color(0xFFE4E4E8),
    error = Color(0xFFD93F3F),
)

private val DailyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
)

/** Light or dark, following the phone's setting. */
@Composable
fun DailyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = DailyShapes,
        content = content,
    )
}
