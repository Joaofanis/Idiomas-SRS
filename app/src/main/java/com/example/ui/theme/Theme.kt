package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = VibrantGreenPrimaryDark,
    onPrimary = VibrantOnPrimaryDark,
    primaryContainer = VibrantGreenPrimaryContainerDark,
    onPrimaryContainer = VibrantGreenOnPrimaryContainerDark,
    secondary = VibrantGreenSecondaryDark,
    onSecondary = VibrantOnPrimaryDark,
    secondaryContainer = VibrantGreenSecondaryContainerDark,
    onSecondaryContainer = VibrantGreenOnSecondaryContainerDark,
    tertiary = VibrantGreenTertiaryDark,
    onTertiary = Color(0xFF690005),
    tertiaryContainer = VibrantGreenTertiaryContainerDark,
    onTertiaryContainer = VibrantGreenOnTertiaryContainerDark,
    background = VibrantBackgroundDark,
    onBackground = VibrantOnTextDark,
    surface = VibrantSurfaceDark,
    onSurface = VibrantOnSurfaceDark,
    surfaceVariant = VibrantSurfaceVariantDark,
    onSurfaceVariant = VibrantOutlineLight,
    outline = VibrantOutlineDark,
    outlineVariant = VibrantOutlineVariantDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = VibrantGreenPrimary,
    onPrimary = VibrantOnPrimaryLight,
    primaryContainer = VibrantGreenPrimaryContainer,
    onPrimaryContainer = VibrantGreenOnPrimaryContainer,
    secondary = VibrantGreenSecondary,
    onSecondary = VibrantOnPrimaryLight,
    secondaryContainer = VibrantGreenSecondaryContainer,
    onSecondaryContainer = VibrantGreenOnSecondaryContainer,
    tertiary = VibrantGreenTertiary,
    onTertiary = VibrantOnPrimaryLight,
    tertiaryContainer = VibrantGreenTertiaryContainer,
    onTertiaryContainer = VibrantGreenOnTertiaryContainer,
    background = VibrantBackgroundLight,
    onBackground = VibrantOnTextLight,
    surface = VibrantSurfaceLight,
    onSurface = VibrantOnSurfaceLight,
    surfaceVariant = VibrantSurfaceVariantLight,
    onSurfaceVariant = VibrantOnSurfaceVariantLight,
    outline = VibrantOutlineLight,
    outlineVariant = VibrantOutlineVariantLight,
    error = FailRed,
    onError = VibrantOnPrimaryLight,
    errorContainer = VibrantGreenTertiaryContainer,
    onErrorContainer = VibrantGreenOnTertiaryContainer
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
