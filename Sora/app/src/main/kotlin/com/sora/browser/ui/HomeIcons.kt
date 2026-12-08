// File: HomeIcons.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Custom drawn microphone and QR-scan icons for the home search bar

package com.sora.browser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

@androidx.compose.runtime.Composable
fun MicIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val line = s * 0.09f
        // capsule
        drawRoundRect(
            color = color,
            topLeft = Offset(s * 0.33f, s * 0.06f),
            size = Size(s * 0.34f, s * 0.50f),
            cornerRadius = CornerRadius(s * 0.17f)
        )
        // cradle
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(s * 0.20f, s * 0.16f),
            size = Size(s * 0.60f, s * 0.60f),
            style = Stroke(width = line, cap = StrokeCap.Round)
        )
        // stem + base
        drawLine(color, Offset(s * 0.5f, s * 0.76f), Offset(s * 0.5f, s * 0.92f), line, StrokeCap.Round)
        drawLine(color, Offset(s * 0.36f, s * 0.92f), Offset(s * 0.64f, s * 0.92f), line, StrokeCap.Round)
    }
}

@androidx.compose.runtime.Composable
fun ScanIcon(color: Color, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val line = s * 0.09f
        val inset = s * 0.08f
        val leg = s * 0.26f
        val style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for ((sx, sy) in listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) {
            val x = if (sx == 0) inset else s - inset
            val y = if (sy == 0) inset else s - inset
            val dx = if (sx == 0) leg else -leg
            val dy = if (sy == 0) leg else -leg
            val path = Path().apply {
                moveTo(x, y + dy)
                lineTo(x, y)
                lineTo(x + dx, y)
            }
            drawPath(path, color, style = style)
        }
        // scan line
        drawLine(accent, Offset(s * 0.27f, s * 0.5f), Offset(s * 0.73f, s * 0.5f), line, StrokeCap.Round)
    }
}
