// File: MenuDialogs.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Dialogs opened from the 3-dot menu - delete browsing data, add to home screen, recent tabs

package com.sora.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sora.browser.data.HistoryItem
import com.sora.browser.util.UrlUtils

private enum class Range(val label: String, val phrase: String, val millis: Long) {
    MIN15("Last 15 minutes", "last 15 minutes", 15 * 60_000L),
    HOUR("Last hour", "last hour", 60 * 60_000L),
    DAY("Last 24 hours", "last 24 hours", 24 * 60 * 60_000L),
    WEEK("Last 7 days", "last 7 days", 7 * 24 * 60 * 60_000L),
    MONTH("Last 4 weeks", "last 4 weeks", 28 * 24 * 60 * 60_000L),
    ALL("All time", "all time", 0L)
}

@Composable
fun DeleteDataDialog(
    history: List<HistoryItem>,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (since: Long, history: Boolean, cookies: Boolean, cache: Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var range by remember { mutableStateOf(Range.MIN15) }
    var rangeMenu by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var deleteHistory by remember { mutableStateOf(true) }
    var cookies by remember { mutableStateOf(true) }
    var cache by remember { mutableStateOf(true) }

    val since = if (range == Range.ALL) 0L else System.currentTimeMillis() - range.millis
    val hosts = remember(history, range) { history.filter { it.visitedAt >= since }.map { UrlUtils.host(it.url) }.distinct() }
    val historyTitle = when {
        hosts.isNotEmpty() -> "Browsing history"
        range == Range.ALL -> "No browsing history"
        else -> "No sites from the ${range.phrase}"
    }
    val historySub = hosts.firstOrNull()?.let { "${hosts.size} ${if (hosts.size == 1) "site" else "sites"}, including $it" }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .padding(24.dp)
        ) {
            Text("Delete browsing data", color = colors.onSurface, fontSize = 24.sp)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Time range", color = colors.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Box {
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { rangeMenu = true }.padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(range.label, color = colors.onSurface, fontSize = 16.sp)
                        Icon(MenuIcons.ChevronDown, null, Modifier.size(28.dp), tint = colors.onSurface)
                    }
                    DropdownMenu(expanded = rangeMenu, onDismissRequest = { rangeMenu = false }) {
                        Range.entries.forEach {
                            DropdownMenuItem(
                                text = { Text(it.label, fontSize = 16.sp) },
                                onClick = { range = it; rangeMenu = false }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            DataRow(MenuIcons.History, historyTitle, historySub, deleteHistory, accent) { deleteHistory = it }
            if (more) {
                DataRow(MenuIcons.Cookie, "Cookies and site data", null, cookies, accent) { cookies = it }
                DataRow(MenuIcons.Trash, "Cached images and files", null, cache, accent) { cache = it }
            } else {
                DataRow(MenuIcons.Cookie, "Cookies, cache, and other site data", null, cookies && cache, accent) {
                    cookies = it
                    cache = it
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceVariant)
                    .clickable { more = !more }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("More options", color = colors.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Icon(
                    if (more) MenuIcons.ChevronDown else MenuIcons.ChevronRight,
                    null,
                    Modifier.size(24.dp),
                    tint = colors.onSurface
                )
            }
            if (range != Range.ALL && (cookies || cache)) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Cookies and cache are cleared for all time.",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(20.dp))
            val enabled = deleteHistory || cookies || cache
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { onConfirm(since, deleteHistory, cookies, cache) }, enabled = enabled) {
                    Text(
                        "Delete data",
                        color = accent.copy(alpha = if (enabled) 1f else 0.35f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DataRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    accent: Color,
    onChecked: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChecked(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (checked) accent.copy(alpha = 0.16f) else colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(24.dp), tint = if (checked) accent else colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = colors.onSurfaceVariant, fontSize = 14.sp)
        }
    }
}

@Composable
fun AddShortcutDialog(title: String, url: String, accent: Color, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(TextFieldValue(title, TextRange(0, title.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)
        ) {
            Text("Add to Home screen", color = colors.onSurface, fontSize = 24.sp)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.Bottom) {
                FaviconTile(title, UrlUtils.host(url), size = 48.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = 20.sp),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onAdd(name.text) })
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(accent))
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { onAdd(name.text) }) {
                    Text("Add", color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun RecentTabsDialog(
    items: List<Pair<String, String>>,
    onOpen: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    SoraDialog(
        title = "Recent tabs",
        icon = MenuIcons.Recent,
        onDismiss = onDismiss,
        confirmLabel = "Clear all",
        confirmEnabled = items.isNotEmpty(),
        danger = true,
        dismissLabel = "Close",
        onConfirm = onClear
    ) {
        if (items.isEmpty()) {
            Text("No recently closed tabs", color = colors.onSurfaceVariant, fontSize = 14.sp)
        } else {
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                items.forEach { (title, url) ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpen(url) }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            title,
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            UrlUtils.host(url),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
