package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldGreenDarkPrimary,
    secondary = EmeraldGreenDarkSecondary,
    background = ForestDarkBackground,
    surface = ForestDarkSurface,
    onPrimary = ForestDarkBackground,
    onSecondary = ForestDarkBackground,
    onBackground = ForestDarkText,
    onSurface = ForestDarkText,
    error = ErrorRed
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldGreenPrimary,
    secondary = EmeraldGreenSecondary,
    background = LightSageBackground,
    surface = OffWhiteSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = SageText,
    onSurface = SageText,
    error = ErrorRed
)

@Composable
fun MyApplicationTheme(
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
