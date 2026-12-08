// File: AddressBar.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Compact rounded address pill with inline editing

package com.sora.browser.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.util.UrlUtils

@Composable
fun AddressBar(
    url: String,
    isHome: Boolean,
    loading: Boolean,
    editing: Boolean,
    field: TextFieldValue,
    onField: (TextFieldValue) -> Unit,
    onStartEdit: () -> Unit,
    onSubmit: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onSiteInfo: () -> Unit,
    progress: Int = 0,
    accent: Color = Color(0xFFFF8A1F),
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val showLoad = !editing && progress in 1..99
    val loadFraction by animateFloatAsState(
        targetValue = progress.coerceIn(0, 100) / 100f,
        animationSpec = tween(250),
        label = "addressLoad"
    )

    // Only touch focus when this bar was really editing; otherwise clearFocus()
    // can steal focus from a web-page input and close the keyboard.
    var wasEditing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (editing) {
            focus.requestFocus()
            wasEditing = true
        } else if (wasEditing) {
            focusManager.clearFocus()
            wasEditing = false
        }
    }

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(colors.surfaceVariant)
            .then(if (editing) Modifier.border(1.dp, accent, shape) else Modifier)
            .drawBehind {
                if (showLoad) {
                    val h = 2.dp.toPx()
                    drawRect(
                        color = accent,
                        topLeft = Offset(0f, size.height - h),
                        size = Size(size.width * loadFraction, h)
                    )
                }
            }
            .then(if (editing) Modifier else Modifier.clickable(onClick = onStartEdit))
            .padding(start = if (editing) 12.dp else 4.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editing) {
            Icon(MenuIcons.Find, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = field,
                onValueChange = onField,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                keyboardActions = KeyboardActions(onGo = { onSubmit(field.text) }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (field.text.isEmpty()) {
                            Text("Search or type URL", color = colors.onSurfaceVariant, fontSize = 15.sp)
                        }
                        inner()
                    }
                }
            )
            if (field.text.isNotEmpty()) {
                IconButton(onClick = { onField(TextFieldValue("")) }, modifier = Modifier.size(32.dp)) {
                    Icon(MenuIcons.Close, "Clear", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                }
            }
        } else {
            val icon = when {
                isHome -> MenuIcons.Find
                UrlUtils.isSecure(url) -> MenuIcons.Lock
                else -> MenuIcons.LockOpen
            }
            val secure = isHome || UrlUtils.isSecure(url)
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isHome, onClick = onSiteInfo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, if (isHome) null else "Site info", Modifier.size(14.dp),
                    tint = if (secure) colors.onSurfaceVariant else colors.error
                )
            }
            Text(
                text = if (isHome) "Search or type URL" else UrlUtils.host(url),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp),
                color = if (isHome) colors.onSurfaceVariant else colors.onSurface,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!isHome) {
                IconButton(onClick = onReloadOrStop, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (loading) MenuIcons.Close else MenuIcons.Refresh,
                        if (loading) "Stop" else "Reload",
                        Modifier.size(17.dp),
                        tint = colors.onSurface
                    )
                }
            }
        }
    }
}
