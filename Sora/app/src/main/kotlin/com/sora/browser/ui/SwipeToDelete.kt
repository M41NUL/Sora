// File: SwipeToDelete.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Swipe a row to delete it (red trash behind the row). A short quick flick also deletes; a slow short drag springs back.
//              [direction] limits the swipe to one way so a parent pager keeps the other way for page switching.

package com.sora.browser.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Which way a row may be swiped: LEFT = right-to-left only, RIGHT = left-to-right only. */
enum class SwipeSide { LEFT, RIGHT, BOTH }

/**
 * Wraps a row so it can be swiped away.
 * Delete happens when the row is dragged past 30% of its width, OR when it is flicked quickly
 * (after a short drag) in the delete direction, so a quick swipe always works.
 * While [enabled] is false the row is not swipeable (e.g. in selection mode).
 * [backgroundPadding] / [shape] should match the row's own outer padding and corners.
 *
 * The drag offset is only read in the layout / draw phase, so dragging never recomposes the row itself.
 */
@Composable
fun SwipeToDelete(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    side: SwipeSide = SwipeSide.BOTH,
    enabled: Boolean = true,
    backgroundPadding: PaddingValues = PaddingValues(0.dp),
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val errorColor = colors.error
    val scope = rememberCoroutineScope()
    var offsetX by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(1) }
    val deleteNow by rememberUpdatedState(onDelete)
    val run = remember { SwipeRun() }

    // an old row that was swiped half-way and then disabled must not stay shifted
    LaunchedEffect(enabled) { if (!enabled && !run.deleting) offsetX = 0f }

    Box(modifier.fillMaxWidth().onSizeChanged { width = maxOf(it.width, 1) }) {
        // red trash layer: drawn from the offset in the draw phase (no recomposition per frame)
        Box(
            Modifier
                .matchParentSize()
                .padding(backgroundPadding)
                .clip(shape)
                .drawBehind {
                    val o = offsetX
                    if (o != 0f) {
                        val p = (abs(o) / (width * 0.3f)).coerceIn(0f, 1f)
                        drawRect(errorColor.copy(alpha = 0.12f + 0.18f * p))
                    }
                }
                .padding(horizontal = 22.dp)
        ) {
            Icon(
                MenuIcons.Trash, "Delete",
                Modifier.align(Alignment.CenterStart).size(22.dp).graphicsLayer { alpha = if (offsetX > 0f) 1f else 0f },
                tint = errorColor
            )
            Icon(
                MenuIcons.Trash, "Delete",
                Modifier.align(Alignment.CenterEnd).size(22.dp).graphicsLayer { alpha = if (offsetX < 0f) 1f else 0f },
                tint = errorColor
            )
        }
        Box(
            Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .then(
                    if (!enabled) Modifier else Modifier.pointerInput(side) {
                        val flingPx = 350.dp.toPx() // px per second that counts as a flick
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (run.deleting) return@awaitEachGesture
                            // a new touch stops a spring-back that is still running
                            run.job?.cancel()
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            var first = 0f
                            // only claim the gesture when it starts in an allowed direction
                            val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                val ok = when (side) {
                                    SwipeSide.LEFT -> over < 0f
                                    SwipeSide.RIGHT -> over > 0f
                                    SwipeSide.BOTH -> true
                                }
                                if (ok) {
                                    first = over
                                    change.consume()
                                }
                            }
                            fun clamp(v: Float) = when (side) {
                                SwipeSide.LEFT -> v.coerceAtMost(0f)
                                SwipeSide.RIGHT -> v.coerceAtLeast(0f)
                                SwipeSide.BOTH -> v
                            }
                            if (slop != null) {
                                tracker.addPosition(slop.uptimeMillis, slop.position)
                                offsetX = clamp(offsetX + first)
                                horizontalDrag(slop.id) { change ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    offsetX = clamp(offsetX + change.positionChange().x)
                                    change.consume()
                                }
                                val vx = tracker.calculateVelocity().x
                                val dist = abs(offsetX)
                                val sameWay = (vx < 0f && offsetX < 0f) || (vx > 0f && offsetX > 0f)
                                val flick = sameWay && abs(vx) > flingPx && dist > width * 0.08f
                                val delete = dist > width * 0.3f || flick
                                val from = offsetX
                                if (delete) {
                                    run.deleting = true
                                    run.job = scope.launch {
                                        val target = if (from < 0f) -width.toFloat() else width.toFloat()
                                        animate(from, target, animationSpec = tween(160)) { v, _ -> offsetX = v }
                                        deleteNow()
                                    }
                                } else {
                                    run.job = scope.launch { settle(from) { offsetX = it } }
                                }
                            } else if (offsetX != 0f) {
                                // a tap or cancelled touch while the row is shifted: bring it back
                                val from = offsetX
                                run.job = scope.launch { settle(from) { offsetX = it } }
                            }
                        }
                    }
                )
        ) { content() }
    }
}

private class SwipeRun {
    var job: Job? = null
    var deleting = false
}

private suspend fun settle(from: Float, set: (Float) -> Unit) {
    animate(
        from, 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    ) { v, _ -> set(v) }
}
