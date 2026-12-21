package com.localgem.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Authentic Google Gemini Dark & Light Palette
object GeminiColors {
    val DarkBackground      = Color(0xFF131314)
    val DarkSurface         = Color(0xFF1E1F20)
    val DarkSurfaceElevated = Color(0xFF282A2C)
    val DarkOutline         = Color(0xFF333537)
    val DarkTextPrimary     = Color(0xFFE3E3E3)
    val DarkTextSecondary   = Color(0xFF9AA0A6)

    val LightBackground     = Color(0xFFFFFFFF)
    val LightSurface        = Color(0xFFF0F4F9)
    val LightSurfaceHigh    = Color(0xFFE9EEF6)
    val LightOutline        = Color(0xFFDDE3EA)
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
    tertiary = GeminiColors.SparklePink,
    background = GeminiColors.DarkBackground,
    onBackground = GeminiColors.DarkTextPrimary,
    surface = GeminiColors.DarkSurface,
    onSurface = GeminiColors.DarkTextPrimary,
    surfaceVariant = GeminiColors.DarkSurfaceElevated,
    onSurfaceVariant = GeminiColors.DarkTextSecondary,
    outline = GeminiColors.DarkOutline,
    error = GeminiColors.DangerRed
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1A73E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E3FC),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF7B4EC2),
    onSecondary = Color.White,
    tertiary = Color(0xFFC5221F),
    background = GeminiColors.LightBackground,
    onBackground = GeminiColors.LightTextPrimary,
    surface = GeminiColors.LightSurface,
    onSurface = GeminiColors.LightTextPrimary,
    surfaceVariant = GeminiColors.LightSurfaceHigh,
    onSurfaceVariant = GeminiColors.LightTextSecondary,
    outline = GeminiColors.LightOutline,
    error = GeminiColors.DangerRed
)

@Composable
fun LocalGemTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
