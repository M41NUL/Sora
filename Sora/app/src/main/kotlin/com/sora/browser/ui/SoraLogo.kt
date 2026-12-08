// File: SoraLogo.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Sora logo - black ring with an orange dot orbiting it, plus animated wordmark

package com.sora.browser.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SoraLogo(size: Dp, accent: Color, modifier: Modifier = Modifier, animated: Boolean = true) {
    val ring = MaterialTheme.colorScheme.onBackground
    val cut = MaterialTheme.colorScheme.background
    val transition = rememberInfiniteTransition(label = "logoOrbit")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "logoSpin"
    )
    Canvas(modifier.size(size)) {
        val head = -90f + if (animated) spin else 0f
        val s = this.size.minDimension
        val radius = s * 0.36f
        val center = Offset(s / 2f, s / 2f)
        val dotRadius = s * 0.075f

        fun pointAt(degrees: Float): Offset {
            val a = Math.toRadians(degrees.toDouble())
            return Offset(
                center.x + radius * cos(a).toFloat(),
                center.y + radius * sin(a).toFloat()
            )
        }

        drawCircle(color = ring, radius = radius, center = center, style = Stroke(width = s * 0.09f))

        // fading comet tail behind the dot
        if (animated) {
            for (k in 10 downTo 1) {
                drawCircle(
                    color = accent.copy(alpha = (1f - k / 11f) * 0.5f),
                    radius = dotRadius * (1f - k * 0.05f),
                    center = pointAt(head - k * 6f)
                )
            }
        }
        // small cut-out so the dot sits "inside" the ring
        drawCircle(color = cut, radius = dotRadius + s * 0.025f, center = pointAt(head))
        drawCircle(color = accent, radius = dotRadius, center = pointAt(head))
    }
}

/** Logo + "Sora" wordmark: pop-in intro, then a soft orange glint travels through the letters. */
@Composable
fun SoraBrand(accent: Color, modifier: Modifier = Modifier, logoSize: Dp = 52.dp) {
    val base = MaterialTheme.colorScheme.onBackground
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val logoIn by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "logoIn"
    )
    val glintTransition = rememberInfiniteTransition(label = "glint")
    val glint by glintTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "glintPhase"
    )
    val word = "Sora"

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SoraLogo(
            size = logoSize,
            accent = accent,
            modifier = Modifier.graphicsLayer {
                alpha = logoIn
                val scale = 0.6f + 0.4f * logoIn
                scaleX = scale
                scaleY = scale
            }
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            word.forEachIndexed { index, letter ->
                val reveal by animateFloatAsState(
                    targetValue = if (started) 1f else 0f,
                    animationSpec = tween(650, delayMillis = 250 + index * 110, easing = FastOutSlowInEasing),
                    label = "letter$index"
                )
                val position = glint * (word.length + 4) - 2f
                val bump = (1f - abs(position - index) / 1.3f).coerceIn(0f, 1f)
                Text(
                    text = letter.toString(),
                    color = lerp(base, accent, bump),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier.graphicsLayer {
                        alpha = reveal
                        translationY = (1f - reveal) * 14.dp.toPx()
                    }
                )
            }
        }
    }
}
