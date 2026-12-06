package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = DarkRedPrimary,
    onPrimary = Color.White,
    primaryContainer = DarkRedContainer,
    onPrimaryContainer = DarkOnRedContainer,
    secondary = Color(0xFFD4D4D4),
    onSecondary = Color(0xFF121212),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = TostmatikAmber,
    onTertiary = Color.White,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnAmberContainer,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = DarkRedContainer,
    onErrorContainer = DarkOnRedContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = TostmatikRed,
    onPrimary = Color.White,
    primaryContainer = TostmatikRedContainer,
    onPrimaryContainer = TostmatikOnRedContainer,
    secondary = TostmatikBlack,
    onSecondary = Color.White,
    secondaryContainer = TostmatikBlackContainer,
    onSecondaryContainer = TostmatikOnBlackContainer,
    tertiary = TostmatikAmber,
    onTertiary = Color.White,
    tertiaryContainer = TostmatikAmberContainer,
    onTertiaryContainer = TostmatikOnAmberContainer,
    error = TostmatikRed,
    onError = Color.White,
    errorContainer = TostmatikRedContainer,
    onErrorContainer = TostmatikOnRedContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

@Composable
fun GurmeDepoTheme(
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
