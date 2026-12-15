package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = VibrantGreenPrimaryDark,
    secondary = VibrantGreenSecondaryDark,
    tertiary = VibrantGreenTertiaryDark,
    background = VibrantBackgroundDark,
    surface = VibrantSurfaceDark,
    surfaceVariant = VibrantSurfaceVariantDark,
    onPrimary = VibrantOnPrimaryDark,
    onSecondary = VibrantOnTextDark,
    onTertiary = VibrantOnTextDark,
    onBackground = VibrantOnTextDark,
    onSurface = VibrantOnSurfaceDark,
    onSurfaceVariant = VibrantOnTextDark,
    outline = VibrantOutlineLight
)

private val LightColorScheme = lightColorScheme(
    primary = VibrantGreenPrimary,
    secondary = VibrantGreenSecondary,
    tertiary = VibrantGreenTertiary,
    background = VibrantBackgroundLight,
    surface = VibrantSurfaceLight,
    surfaceVariant = VibrantSurfaceVariantLight,
    onPrimary = VibrantOnPrimaryLight,
    onSecondary = VibrantOnTextLight,
    onTertiary = VibrantOnTextLight,
    onBackground = VibrantOnTextLight,
    onSurface = VibrantOnSurfaceLight,
    onSurfaceVariant = VibrantOnSurfaceVariantLight,
    outline = VibrantOutlineLight
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Escolhemos nossa paleta customizada e característica em vez de tons genéricos automáticos
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
