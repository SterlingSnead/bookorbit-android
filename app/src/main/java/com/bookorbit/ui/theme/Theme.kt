package com.bookorbit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Every role the components read is set explicitly: anything left out falls back to Material's
// baseline purple, which showed up as lavender chips and navigation pills.
private val DarkColors = darkColorScheme(
    primary = Color(0xFFDDB765),
    onPrimary = Color(0xFF2B1F02),
    primaryContainer = Color(0xFF4A3A16),
    onPrimaryContainer = Color(0xFFFBE7B8),
    secondary = Color(0xFFC9BDA2),
    onSecondary = Color(0xFF2A2415),
    secondaryContainer = Color(0xFF3D3727),
    onSecondaryContainer = Color(0xFFEFE5CC),
    tertiary = Color(0xFFE7A072),
    onTertiary = Color(0xFF3A1A00),
    tertiaryContainer = Color(0xFF5A2E0B),
    onTertiaryContainer = Color(0xFFFFDCC2),
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF2E2A20),
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Background,
    surfaceContainerLow = Color(0xFF1A1712),
    surfaceContainer = Color(0xFF211E17),
    surfaceContainerHigh = Color(0xFF29251C),
    surfaceContainerHighest = Color(0xFF322D22),
    outline = Color(0xFF8C8371),
    outlineVariant = Border,
    error = ErrorRed,
)

private val LightColors = lightColorScheme(
    // Brass. White on it is about 5.9:1, and it is as readable on the cream background.
    primary = Color(0xFF795A17),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DDBF),
    onPrimaryContainer = Color(0xFF362807),
    secondary = Color(0xFF5F5743),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E0CB),
    onSecondaryContainer = Color(0xFF2A2415),
    tertiary = Color(0xFFA4481A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE3D3),
    onTertiaryContainer = Color(0xFF4A1D05),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFECE5D6),
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF7EE),
    surfaceContainer = Color(0xFFF8F3E9),
    surfaceContainerHigh = Color(0xFFF1EADC),
    surfaceContainerHighest = Color(0xFFEAE2D1),
    outline = Color(0xFF857C69),
    outlineVariant = LightBorder,
    error = Color(0xFFB3261E),
)

@Composable
fun BookOrbitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Use the wallpaper-derived Material You palette instead of BookOrbit's (Android 12+ only). */
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BookOrbitTypography,
    ) {
        // Surface establishes the app background and the default LocalContentColor (onBackground),
        // so bare Text() renders in the foreground color instead of the Material default black.
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}
