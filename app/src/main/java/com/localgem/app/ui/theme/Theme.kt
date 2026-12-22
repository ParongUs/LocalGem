package com.localgem.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Authentic Google Gemini Dark & Light Palette with guaranteed high contrast
object GeminiColors {
    val DarkBackground      = Color(0xFF131314)
    val DarkSurface         = Color(0xFF1E1F20)
    val DarkSurfaceElevated = Color(0xFF282A2C)
    val DarkOutline         = Color(0xFF3C4043)
    val DarkTextPrimary     = Color(0xFFE8EAED)
    val DarkTextSecondary   = Color(0xFFAAB0B7)

    val LightBackground     = Color(0xFFFFFFFF)
    val LightSurface        = Color(0xFFF0F4F9)
    val LightSurfaceHigh    = Color(0xFFE3E9F2)
    val LightOutline        = Color(0xFFD0D7E2)
    val LightTextPrimary    = Color(0xFF1F1F1F)
    val LightTextSecondary  = Color(0xFF5E6368)

    val SparkleBlue         = Color(0xFF4285F4)
    val SparklePurple       = Color(0xFF9B72CB)
    val SparklePink         = Color(0xFFD96570)
    val AccentCyan          = Color(0xFF4FD1C5)

    val SafeGreen           = Color(0xFF34A853)
    val WarnAmber           = Color(0xFFFBBC04)
    val DangerRed           = Color(0xFFEA4335)

    val SparkleGradient = Brush.linearGradient(
        colors = listOf(SparkleBlue, SparklePurple, SparklePink)
    )
}

private val DarkScheme = darkColorScheme(
    primary = GeminiColors.SparkleBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1D3557),
    onPrimaryContainer = Color(0xFFD2E3FC),
    secondary = GeminiColors.SparklePurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E2640),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = GeminiColors.SparklePink,
    onTertiary = Color.White,
    background = GeminiColors.DarkBackground,
    onBackground = GeminiColors.DarkTextPrimary,
    surface = GeminiColors.DarkSurface,
    onSurface = GeminiColors.DarkTextPrimary,
    surfaceVariant = GeminiColors.DarkSurfaceElevated,
    onSurfaceVariant = GeminiColors.DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF0E0F10),
    surfaceContainerLow = Color(0xFF18191A),
    surfaceContainer = GeminiColors.DarkSurface,
    surfaceContainerHigh = GeminiColors.DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF303235),
    outline = GeminiColors.DarkOutline,
    outlineVariant = Color(0xFF2A2C2E),
    error = GeminiColors.DangerRed,
    onError = Color.White
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1A73E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E3FC),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF7B4EC2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE4FF),
    onSecondaryContainer = Color(0xFF2B1356),
    tertiary = Color(0xFFC5221F),
    onTertiary = Color.White,
    background = GeminiColors.LightBackground,
    onBackground = GeminiColors.LightTextPrimary,
    surface = GeminiColors.LightSurface,
    onSurface = GeminiColors.LightTextPrimary,
    surfaceVariant = GeminiColors.LightSurfaceHigh,
    onSurfaceVariant = GeminiColors.LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F8FC),
    surfaceContainer = GeminiColors.LightSurface,
    surfaceContainerHigh = GeminiColors.LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD9E1EE),
    outline = GeminiColors.LightOutline,
    error = GeminiColors.DangerRed,
    onError = Color.White
)

@Composable
fun LocalGemTheme(
    darkTheme: Boolean = true,
    appLanguage: com.localgem.app.ui.i18n.AppLanguage = com.localgem.app.ui.i18n.AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val strings = com.localgem.app.ui.i18n.stringsFor(appLanguage)
    MaterialTheme(colorScheme = scheme) {
        // Explicitly provide LocalContentColor so plain Text/Icon inside Box/Column
        // NEVER falls back to Color.Black on dark backgrounds.
        CompositionLocalProvider(
            LocalContentColor provides scheme.onBackground,
            com.localgem.app.ui.i18n.LocalStrings provides strings
        ) {
            content()
        }
    }
}
