package com.example.appblocker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Deliberately NOT using Material You / dynamic color — it pulls the wallpaper's
// hue (often purple). We want a strict black-on-white (and white-on-black) look.

private val LightColors = lightColorScheme(
    primary = Zinc900,
    onPrimary = Zinc50,
    primaryContainer = Zinc900,
    onPrimaryContainer = Zinc50,
    secondary = Zinc600,
    onSecondary = White,
    secondaryContainer = Zinc100,
    onSecondaryContainer = Black,
    background = White,
    onBackground = Black,
    surface = White,
    onSurface = Black,
    surfaceVariant = Zinc100,
    onSurfaceVariant = Zinc600,
    surfaceContainer = Zinc50,
    surfaceContainerHigh = Zinc100,
    outline = Zinc300,
    outlineVariant = Zinc200,
    error = DestructiveLight,
    onError = White,
    errorContainer = Zinc100,
    onErrorContainer = Black,
)

private val DarkColors = darkColorScheme(
    primary = Zinc50,
    onPrimary = Zinc950,
    primaryContainer = Zinc50,
    onPrimaryContainer = Zinc950,
    secondary = Zinc400,
    onSecondary = Black,
    secondaryContainer = Zinc800,
    onSecondaryContainer = Zinc50,
    background = Black,
    onBackground = Zinc50,
    surface = Black,
    onSurface = Zinc50,
    surfaceVariant = Zinc800,
    onSurfaceVariant = Zinc400,
    surfaceContainer = Zinc900,
    surfaceContainerHigh = Zinc800,
    outline = Zinc700,
    outlineVariant = Zinc800,
    error = DestructiveDark,
    onError = Black,
    errorContainer = Zinc800,
    onErrorContainer = Zinc50,
)

@Composable
fun AppBlockerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
