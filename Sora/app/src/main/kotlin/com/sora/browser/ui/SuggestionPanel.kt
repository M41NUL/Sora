// File: SuggestionPanel.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Full-area search suggestions - recent (long press to delete), local, online links and entities

package com.sora.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sora.browser.data.Repository
import com.sora.browser.data.Suggestion
import com.sora.browser.util.OnlineSuggestion
import com.sora.browser.util.UrlUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuggestionPanel(
    query: String,
    local: List<Suggestion>,
    online: List<OnlineSuggestion>,
    accent: Color,
    repo: Repository,
    onPick: (String) -> Unit,
    onFill: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val linkColor = if (isSystemInDarkTheme()) Color(0xFF8AB4F8) else Color(0xFF1A5DD8)
    val history by repo.history.collectAsState(initial = emptyList())
    val recent = history.distinctBy { it.url }.take(8)
    val localTitles = local.map { it.title.lowercase() }.toSet()
    val onlineClean = online.filter { it.isNav || it.text.lowercase() !in localTitles }
    var menuUrl by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .blockTouches()
            .statusBarsPadding(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        if (query.isBlank()) {
            item { Label("Recent") }
            if (recent.isEmpty()) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Type to search the web", color = colors.onSurfaceVariant)
                    }
                }
            }
            items(recent, key = { it.id }) { item ->
                Box {
                    SuggestionRow(
                        leading = { RowIcon(MenuIcons.History) },
                        title = item.title,
                        subtitle = UrlUtils.host(item.url),
                        subtitleColor = colors.onSurfaceVariant,
                        onClick = { onPick(item.url) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuUrl = item.url
                        }
                    )
                }
            }
        } else {
            val looksLikeUrl = !query.contains(' ') && (query.contains('.') || query.startsWith("http"))
            val searchRows = buildList<@Composable () -> Unit> {
                if (looksLikeUrl) {
                    add {
                        SuggestionRow(
                            leading = { RowIcon(MenuIcons.Globe) },
                            title = query,
                            subtitle = null,
                            subtitleColor = linkColor,
                            onClick = { onPick(query) }
                        )
                    }
                }
                add {
                    SuggestionRow(
                        leading = { RowIcon(MenuIcons.Find) },
                        title = query,
                        subtitle = null,
                        subtitleColor = linkColor,
                        onClick = { onPick(query) }
                    )
                }
            }
            val savedRows = buildList<@Composable () -> Unit> {
                local.forEach { item ->
                    add {
                        SuggestionRow(
                            leading = { FaviconTile(title = item.title, domain = UrlUtils.host(item.url), size = 32.dp) },
                            title = item.title,
                            subtitle = UrlUtils.host(item.url),
                            subtitleColor = linkColor,
                            onClick = { onPick(item.url) }
                        )
                    }
                }
            }
            val webRows = buildList<@Composable () -> Unit> {
                onlineClean.forEach { s ->
                    add {
                        if (s.isNav) {
                            val link = if (s.text.startsWith("http")) s.text else "https://${s.text}"
                            val host = UrlUtils.host(link)
                            SuggestionRow(
                                leading = { FaviconTile(title = s.title ?: host, domain = host, size = 32.dp) },
                                title = s.title ?: host,
                                subtitle = s.text.removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/'),
                                subtitleColor = linkColor,
                                onClick = { onPick(link) },
                                onFill = { onFill(s.text) }
                            )
                        } else if (s.subtitle != null) {
                            SuggestionRow(
                                leading = {
                                    if (s.imageUrl != null) {
                                        AsyncImage(
                                            model = s.imageUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else RowIcon(MenuIcons.Find)
                                },
                                title = s.title ?: s.text,
                                subtitle = s.subtitle,
                                subtitleColor = colors.onSurfaceVariant,
                                onClick = { onPick(s.text) },
                                onFill = { onFill(s.text) }
                            )
                        } else {
                            SuggestionRow(
                                leading = { RowIcon(MenuIcons.Find) },
                                title = s.text,
                                subtitle = null,
                                subtitleColor = linkColor,
                                onClick = { onPick(s.text) },
                                onFill = { onFill(s.text) }
                            )
                        }
                    }
                }
            }
            listOf("" to searchRows, "Bookmarks and history" to savedRows, "Suggestions" to webRows)
                .filter { it.second.isNotEmpty() }
                .forEach { (heading, rows) ->
                    item {
                        Column {
                            if (heading.isNotEmpty()) Label(heading)
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colors.surfaceVariant)
                            ) {
                                rows.forEachIndexed { index, row ->
                                    if (index > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.outline)
                                    row()
                                }
                            }
                        }
                    }
                }
        }
    }

    SoraMenuHost(target = menuUrl, onDismiss = { menuUrl = null }) { url ->
        val item = recent.firstOrNull { it.url == url }
        SoraMenuHeader(
            leading = { SoraIconChip(MenuIcons.History, size = 40) },
            title = item?.title?.ifBlank { UrlUtils.host(url) } ?: UrlUtils.host(url),
            subtitle = UrlUtils.host(url)
        )
        SoraMenuDivider()
        SoraMenuItem(MenuIcons.ArrowUpLeft, "Use in search bar", { menuUrl = null; onFill(url) })
        SoraMenuItem(MenuIcons.Trash, "Remove from history", {
            menuUrl = null
            scope.launch { repo.deleteHistoryUrl(url) }
        }, danger = true)
    }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun RowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestionRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    subtitleColor: Color,
    onClick: () -> Unit,
    onFill: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, color = subtitleColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onFill != null) {
            IconButton(onClick = onFill) {
                Icon(MenuIcons.ArrowUpLeft, "Use suggestion", Modifier.size(20.dp), tint = colors.onSurface)
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}
