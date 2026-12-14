package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val spanishLabel: String) {
    SYSTEM("Seguir al sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

private val LightColorScheme = lightColorScheme(
    primary = NexoOrange,
    onPrimary = Color.White,
    primaryContainer = NexoOrangeLight,
    onPrimaryContainer = NexoOrangeDark,
    secondary = WriterBlue,
    onSecondary = Color.White,
    secondaryContainer = WriterBlueContainer,
    onSecondaryContainer = WriterBlue,
    tertiary = CalcGreen,
    onTertiary = Color.White,
    tertiaryContainer = CalcGreenContainer,
    onTertiaryContainer = CalcGreen,
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceContainerLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF7A3D),
    onPrimary = Color(0xFF2B0E00),
    primaryContainer = NexoOrangeContainerDark,
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFF6BAEFF),
    onSecondary = Color(0xFF00244D),
    secondaryContainer = WriterBlueContainerDark,
    onSecondaryContainer = Color(0xFFD2E6FF),
    tertiary = Color(0xFF56C987),
    onTertiary = Color(0xFF002914),
    tertiaryContainer = CalcGreenContainerDark,
    onTertiaryContainer = Color(0xFFC4F5D8),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3D0000)
)

@Composable
fun NexoDeskTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexoDeskTypography,
        content = content
    )
}
