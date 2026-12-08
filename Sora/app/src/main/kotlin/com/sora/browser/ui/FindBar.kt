// File: FindBar.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Find in page bar - replaces the bottom bar while searching the open page

package com.sora.browser.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FindBar(
    query: String,
    onQuery: (String) -> Unit,
    index: Int,
    total: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .border(0.5.dp, colors.outline, CircleShape)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(MenuIcons.Find, null, Modifier.size(19.dp), tint = colors.onSurfaceVariant)
            Box(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Find in page", color = colors.onSurfaceVariant, fontSize = 15.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onNext() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = if (total > 0) "${index + 1}/$total" else "0/0",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            Box(Modifier.width(6.dp))
            IconButton(onClick = onPrev, enabled = total > 0, modifier = Modifier.size(42.dp)) {
                Icon(MenuIcons.ChevronUp, "Previous", Modifier.size(22.dp), tint = colors.onSurface.copy(alpha = if (total > 0) 1f else 0.35f))
            }
            IconButton(onClick = onNext, enabled = total > 0, modifier = Modifier.size(42.dp)) {
                Icon(MenuIcons.ChevronDown, "Next", Modifier.size(22.dp), tint = colors.onSurface.copy(alpha = if (total > 0) 1f else 0.35f))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(42.dp)) {
                Icon(MenuIcons.Close, "Close", Modifier.size(20.dp), tint = colors.onSurface)
            }
        }
    }
}
