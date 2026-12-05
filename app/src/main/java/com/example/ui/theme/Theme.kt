package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF08213F),
    primaryContainer = Color(0xFF1D3557),
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF10243D),
    secondaryContainer = Color(0xFF243B59),
    onSecondaryContainer = Color(0xFFDCEBFF),
    tertiary = IraqiGold,
    onTertiary = Color(0xFF241600),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    outline = DarkOutline,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F0FE),
    onPrimaryContainer = Color(0xFF173B78),
    secondary = Color(0xFF315A9B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF0FA),
    onSecondaryContainer = Color(0xFF1B355D),
    tertiary = Color(0xFF9A5B13),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    outline = LightOutline,
    error = Color(0xFFB42318),
    onError = Color.White
)

@Composable
fun IraqiAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
