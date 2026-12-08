// File: DownloadToast.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: In-app "download started" toast - floating card at the top, Details opens Downloads,
//              disappears by itself after ~4s or when swiped away

package com.sora.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.browser.DownloadNotice
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val TOAST_MS = 4000

/** Place it at the top of the screen (Alignment.TopCenter). [notice] == null hides it. */
@Composable
fun DownloadToast(
    notice: DownloadNotice?,
    accent: Color,
    onDetails: () -> Unit,
    onInstall: (Long) -> Unit,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // keep the last notice around so the exit animation still has something to draw
    var last by remember { mutableStateOf(notice) }
    if (notice != null) last = notice

    AnimatedVisibility(
        visible = notice != null,
        modifier = modifier,
        enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 380f)) { -it } +
            fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = 400f), initialScale = 0.92f),
        exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180))
    ) {
        last?.let { n ->
            key(n.id) { ToastCard(n, accent, onDetails, onInstall, onDismiss) }
        }
    }
}

@Composable
private fun ToastCard(n: DownloadNotice, accent: Color, onDetails: () -> Unit, onInstall: (Long) -> Unit, dismiss: (Long) -> Unit) {
    val onDismiss = { dismiss(n.id) }
    val colors = MaterialTheme.colorScheme
    // clean card: white on the light theme, dark grey on the black theme (never inverted)
    val light = colors.background.luminance() > 0.5f
    val card = if (light) colors.surface else colors.surfaceVariant
    val ink = colors.onSurface
    val shape = RoundedCornerShape(18.dp)

    val scope = rememberCoroutineScope()
    val offX = remember { Animatable(0f) }
    val offY = remember { Animatable(0f) }
    val left = remember { Animatable(1f) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val far = with(density) { 400.dp.toPx() }
    val threshold = with(density) { 80.dp.toPx() }

    // Auto-hide after ~4s. Holding / dragging the card pauses the timer.
    LaunchedEffect(dragging) {
        if (dragging) return@LaunchedEffect
        left.animateTo(0f, tween((TOAST_MS * left.value).toInt().coerceAtLeast(1), easing = LinearEasing))
        onDismiss()
    }

    fun settle() {
        scope.launch {
            val x = offX.value
            val y = offY.value
            when {
                abs(x) > threshold -> {
                    offX.animateTo(if (x > 0) far else -far, tween(180))
                    onDismiss()
                }
                y < -threshold * 0.6f -> {
                    offY.animateTo(-far, tween(180))
                    onDismiss()
                }
                else -> {
                    launch { offX.animateTo(0f, spring(dampingRatio = 0.7f)) }
                    offY.animateTo(0f, spring(dampingRatio = 0.7f))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .graphicsLayer {
                translationX = offX.value
                translationY = offY.value
                alpha = (1f - abs(offX.value) / far * 1.8f).coerceIn(0f, 1f)
            }
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = if (light) 0.10f else 0.35f), spotColor = Color.Black.copy(alpha = if (light) 0.10f else 0.35f))
            .background(card, shape)
            .border(1.dp, colors.outline, shape)
            .clip(shape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false; settle() },
                    onDragCancel = { dragging = false; settle() },
                    onDrag = { change, amount ->
                        change.consume()
                        scope.launch {
                            offX.snapTo(offX.value + amount.x)
                            offY.snapTo((offY.value + amount.y).coerceAtMost(0f))
                        }
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (n.complete) {
                Icon(MenuIcons.CheckCircle, null, Modifier.size(26.dp), tint = accent)
            } else {
                DownloadBadge(accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (n.complete) "Download complete" else "Download started",
                    color = ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    n.name,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            if (n.complete && n.apk) {
                DetailsPill("Install", accent) { onInstall(n.downloadId) }
            }
            DetailsPill("Details", accent, onDetails)
        }
        // time-left line: shrinks from full width to nothing, then the toast leaves
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(3.dp)
                .graphicsLayer {
                    scaleX = left.value
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(accent)
        )
    }
}

/** Plain download arrow (no box around it) that bobs gently. */
@Composable
private fun DownloadBadge(accent: Color) {
    val transition = rememberInfiniteTransition(label = "downloadBadge")
    val bob by transition.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "bob"
    )
    Icon(
        MenuIcons.Download,
        contentDescription = null,
        tint = accent,
        modifier = Modifier
            .size(26.dp)
            .graphicsLayer { translationY = bob.dp.toPx() }
    )
}

/** Just text - no button box. */
@Composable
private fun DetailsPill(label: String, accent: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "detailsScale"
    )
    Text(
        label,
        color = accent,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
    )
}
