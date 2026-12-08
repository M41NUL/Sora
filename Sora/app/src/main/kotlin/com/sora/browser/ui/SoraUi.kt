// File: SoraUi.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Shared 3-dot menu card + dialog card (same look as the home shortcut card)

package com.sora.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sora.browser.ui.theme.Accent

/**
 * 3-dot menu card, centered on screen, same look as the home shortcut menu.
 * Put it at the root of a screen (it fills the screen). Show it by passing a non-null [target].
 */
@Composable
fun <T : Any> SoraMenuHost(
    target: T?,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(T) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var last by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(target) { if (target != null) last = target }
    val visible = target != null
    val progress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "soraMenuIn"
    )
    val shown = target ?: last
    BackHandler(enabled = visible) { onDismiss() }
    if (shown == null || (!visible && progress.value <= 0.001f)) return

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(visible) { detectTapGestures { if (visible) onDismiss() } }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Color.Black.copy(alpha = 0.38f))
        )
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .width(300.dp)
                .graphicsLayer {
                    val scale = 0.92f + 0.08f * progress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = progress.value
                }
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = BorderStroke(0.5.dp, colors.outline),
            shadowElevation = 16.dp
        ) {
            Column(Modifier.padding(8.dp)) { content(this, shown) }
        }
    }
}

/** Icon with a fixed footprint (no background box). */
@Composable
fun SoraIconChip(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Int = 36,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    background: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
) {
    Box(
        modifier = modifier
            .size(size.dp),
        contentAlignment = Alignment.Center
    ) {
        // plain icon, no box behind it
        Icon(icon, null, Modifier.size((size * 0.6f).dp), tint = tint)
    }
}

@Composable
fun SoraMenuHeader(leading: @Composable () -> Unit, title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SoraMenuDivider() {
    Box(
        Modifier
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outline)
    )
}

@Composable
fun SoraMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fg = if (danger) colors.error else colors.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed && enabled) colors.onSurface.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoraIconChip(
            icon = icon,
            tint = fg,
            background = if (danger) colors.error.copy(alpha = 0.10f) else colors.onSurface.copy(alpha = 0.06f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = fg,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

/** Little check mark used at the end of a menu row that is switched on. */
@Composable
fun SoraMenuCheck() {
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Accent),
        contentAlignment = Alignment.Center
    ) {
        Icon(MenuIcons.Check, null, Modifier.size(14.dp), tint = Color.White)
    }
}

@Composable
fun soraFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.onSurface,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Dialog card (same shape as the "Add shortcut" dialog) with an icon, title, body and two buttons. */
@Composable
fun SoraDialog(
    title: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmIcon: ImageVector? = null,
    confirmEnabled: Boolean = true,
    danger: Boolean = false,
    dismissLabel: String = "Cancel",
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val tone = if (danger) colors.error else Accent
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant, cardShape)
                .padding(20.dp)
        ) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            content()
            Spacer(Modifier.height(14.dp))
            // plain-text actions (no boxes, no icons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(dismissLabel, color = colors.onSurfaceVariant, fontSize = 15.sp)
                }
                TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                    Text(
                        confirmLabel,
                        color = (if (danger) colors.error else tone).copy(alpha = if (confirmEnabled) 1f else 0.35f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
