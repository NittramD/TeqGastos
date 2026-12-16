package com.example.teqgastos.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = TeqLime,
    onPrimary = TeqPrimary,
    primaryContainer = TeqPrimary,
    onPrimaryContainer = TeqLime,
    secondary = TeqSand,
    onSecondary = TeqInk,
    secondaryContainer = TeqLimeSoft,
    onSecondaryContainer = TeqInk,
    tertiary = Color(0xFFE8C397),
    onTertiary = TeqInk,
    tertiaryContainer = TeqSand,
    onTertiaryContainer = TeqInk,
    background = TeqNight,
    onBackground = TeqPaper,
    surface = TeqNightSurface,
    onSurface = TeqPaper,
    surfaceVariant = Color(0xFF29483F),
    onSurfaceVariant = Color(0xFFAFC7BD),
    surfaceDim = TeqNight,
    surfaceBright = Color(0xFF345348),
    surfaceContainerLowest = TeqNight,
    surfaceContainerLow = Color(0xFF132C27),
    surfaceContainer = TeqNightSurface,
    surfaceContainerHigh = Color(0xFF203D35),
    surfaceContainerHighest = Color(0xFF29483F),
    outline = Color(0xFF9CB6AB),
    outlineVariant = Color(0xFF436158),
    inverseSurface = TeqLinen,
    inverseOnSurface = TeqInk,
    inversePrimary = TeqPrimary,
    error = Color(0xFFFFB4A9),
    onError = Color(0xFF531711),
    errorContainer = Color(0xFF662B25),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = TeqPrimary,
    onPrimary = TeqPaper,
    primaryContainer = TeqLime,
    onPrimaryContainer = TeqPrimary,
    secondary = TeqSecondary,
    onSecondary = TeqPaper,
    secondaryContainer = TeqLimeSoft,
    onSecondaryContainer = TeqInk,
    tertiary = TeqWarning,
    onTertiary = TeqPaper,
    tertiaryContainer = TeqSand,
    onTertiaryContainer = TeqInk,
    background = TeqLinen,
    onBackground = TeqInk,
    surface = TeqPaper,
    onSurface = TeqInk,
    surfaceVariant = Color(0xFFE1E4D9),
    onSurfaceVariant = Color(0xFF4B5E56),
    surfaceDim = TeqLinen,
    surfaceBright = TeqPaper,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F4EC),
    surfaceContainer = Color(0xFFF1EEE6),
    surfaceContainerHigh = Color(0xFFE6E5DC),
    surfaceContainerHighest = Color(0xFFDEDED4),
    outline = Color(0xFF596B60),
    outlineVariant = Color(0xFFBBC4B8),
    inverseSurface = TeqPrimary,
    inverseOnSurface = TeqPaper,
    inversePrimary = TeqLime,
    error = TeqError,
    onError = Color.White,
    errorContainer = TeqErrorContainer,
    onErrorContainer = Color(0xFF641E18)
)

@Composable
fun TeqGastosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
    }
}
