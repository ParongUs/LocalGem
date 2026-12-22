package com.localgem.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localgem.app.ui.theme.GeminiColors

/**
 * Signature 4-point Gemini sparkle icon with optional smooth rotation + pulse while streaming.
 */
@Composable
fun GeminiSparkle(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    animated: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "gemini_sparkle")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_rot"
    )
    val scale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_scale"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = (minOf(w, h) * 0.46f) * if (animated) scale else 1f

        val path = Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx, cy - r * 0.35f, cx - r * 0.35f, cy, cx - r, cy)
            cubicTo(cx - r * 0.35f, cy, cx, cy + r * 0.35f, cx, cy + r)
            cubicTo(cx, cy + r * 0.35f, cx + r * 0.35f, cy, cx + r, cy)
            cubicTo(cx + r * 0.35f, cy, cx, cy - r * 0.35f, cx, cy - r)
            close()
        }

        val brush = Brush.linearGradient(
            colors = listOf(
                GeminiColors.SparkleBlue,
                GeminiColors.SparklePurple,
                GeminiColors.SparklePink
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        if (animated) {
            rotate(degrees = rotation, pivot = Offset(cx, cy)) {
                drawPath(path = path, brush = brush)
            }
        } else {
            drawPath(path = path, brush = brush)
        }
    }
}

/**
 * Smooth Gemini-style 3-dot wave typing indicator while waiting for tokens.
 */
@Composable
fun PulsingTypingDots(
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dots_phase"
    )
    val colors = listOf(GeminiColors.SparkleBlue, GeminiColors.SparklePurple, GeminiColors.SparklePink)

    Canvas(modifier = modifier.size(width = dotSize * 5.2f, height = dotSize * 2.2f)) {
        val r = dotSize.toPx() / 2f
        val gap = dotSize.toPx() * 1.6f
        val baseY = size.height * 0.6f
        for (i in 0 until 3) {
            val dist = kotlin.math.abs(phase - i).let { d -> minOf(d, 3f - d) }
            val lift = (1f - (dist / 0.85f).coerceIn(0f, 1f))
            val y = baseY - lift * (dotSize.toPx() * 0.55f)
            val alpha = 0.38f + 0.62f * lift
            drawCircle(
                color = colors[i].copy(alpha = alpha),
                radius = r * (0.85f + 0.25f * lift),
                center = Offset(r + i * gap, y)
            )
        }
    }
}

