package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Signature minimalist brand mark for Quiesce — Contemplative Timer.
 *
 * Echoes the adaptive launcher icon: an architectural monogram "Q" formed by a calm
 * circular ring with a subtle breathing gap, a centered still-point, and a resting
 * 45-degree striker tail.
 */
@Composable
fun QuiesceBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    showHalo: Boolean = false,
) {
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier.size(size)) {
        val dim = this.size.minDimension
        val markScale = if (showHalo) 0.76f else 1f
        val cx = this.size.width * 0.475f
        val cy = this.size.height * 0.475f
        val center = Offset(cx, cy)

        if (showHalo) {
            val haloRadius = dim * 0.49f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.14f),
                        tint.copy(alpha = 0.03f),
                        Color.Transparent,
                    ),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(this.size.width / 2f, this.size.height / 2f),
            )
            drawCircle(
                color = outline.copy(alpha = 0.45f),
                radius = dim * 0.47f,
                center = Offset(this.size.width / 2f, this.size.height / 2f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        val ringRadius = dim * 0.34f * markScale
        val strokeWidth = (dim * 0.092f * markScale).coerceAtLeast(1.8.dp.toPx())

        // Open architectural ring leaving a crisp breathing gap beneath the diagonal tail
        drawArc(
            color = tint,
            startAngle = 68f,
            sweepAngle = 337f,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )

        // Resting 45-degree striker / Q tail emerging cleanly from the lower-right quadrant
        val tailStartOffset = ringRadius * 0.42f
        val tailEndOffset = ringRadius * 1.12f
        drawLine(
            color = tint,
            start = Offset(cx + tailStartOffset, cy + tailStartOffset),
            end = Offset(cx + tailEndOffset, cy + tailEndOffset),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )

        // Centered still-point dot
        drawCircle(
            color = tint,
            radius = ringRadius * 0.24f,
            center = center,
        )
    }
}
