// File: NavBar.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Flat bottom bar (no card) - Back, Forward, Home, Tabs, Menu with thin outline icons

package com.sora.browser.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class NavGlyph { BACK, FORWARD, HOME, MENU }

@Composable
fun NavBar(
    canBack: Boolean,
    canForward: Boolean,
    tabCount: Int,
    accent: Color,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    menu: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val on = colors.onSurface
    val off = colors.onSurface.copy(alpha = 0.35f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .height(44.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavButton(onClick = onBack, enabled = canBack, description = "Back") {
            OutlineIcon(NavGlyph.BACK, if (canBack) on else off)
        }
        NavButton(onClick = onForward, enabled = canForward, description = "Forward") {
            OutlineIcon(NavGlyph.FORWARD, if (canForward) on else off)
        }
        NavButton(onClick = onHome, description = "Home") {
            OutlineIcon(NavGlyph.HOME, on)
        }
        NavButton(onClick = onTabs, description = "Tabs") {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .border(1.8.dp, on, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (tabCount > 99) "99+" else tabCount.toString(),
                    color = on,
                    fontSize = if (tabCount > 9) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Box {
            NavButton(onClick = onMenu, description = "Menu") {
                OutlineIcon(NavGlyph.MENU, on)
            }
            menu()
        }
    }
}

/** Thin outline icon drawn on a 24-unit grid, round caps and joins. */
@Composable
private fun OutlineIcon(glyph: NavGlyph, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val path = Path()
        when (glyph) {
            NavGlyph.BACK -> {
                path.moveTo(15 * u, 5 * u); path.lineTo(8 * u, 12 * u); path.lineTo(15 * u, 19 * u)
            }
            NavGlyph.FORWARD -> {
                path.moveTo(9 * u, 5 * u); path.lineTo(16 * u, 12 * u); path.lineTo(9 * u, 19 * u)
            }
            NavGlyph.HOME -> {
                path.moveTo(3 * u, 12.5f * u)
                path.quadraticTo(3 * u, 10.5f * u, 4.5f * u, 9.2f * u)
                path.lineTo(10.5f * u, 4.2f * u)
                path.quadraticTo(12 * u, 3 * u, 13.5f * u, 4.2f * u)
                path.lineTo(19.5f * u, 9.2f * u)
                path.quadraticTo(21 * u, 10.5f * u, 21 * u, 12.5f * u)
                path.lineTo(21 * u, 17.5f * u)
                path.quadraticTo(21 * u, 21 * u, 17.5f * u, 21 * u)
                path.lineTo(6.5f * u, 21 * u)
                path.quadraticTo(3 * u, 21 * u, 3 * u, 17.5f * u)
                path.close()
            }
            NavGlyph.MENU -> {
                for (y in listOf(6f, 12f, 18f)) {
                    path.moveTo(4 * u, y * u); path.lineTo(20 * u, y * u)
                }
            }
        }
        drawPath(path, tint, style = stroke)
    }
}

/** Round touch target with no ripple; it shrinks a little while pressed. */
@Composable
private fun NavButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "navPress"
    )
    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
