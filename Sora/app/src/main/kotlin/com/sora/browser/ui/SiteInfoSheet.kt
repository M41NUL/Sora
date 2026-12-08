// File: SiteInfoSheet.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Top drop-down site info sheet - connection, cookies and per-site history

package com.sora.browser.ui

import android.net.http.SslCertificate
import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.data.HistoryItem
import com.sora.browser.util.UrlUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class Page { MAIN, CONNECTION, COOKIES, HISTORY }

@Composable
fun SiteInfoSheet(
    visible: Boolean,
    url: String,
    title: String,
    incognito: Boolean,
    history: List<HistoryItem>,
    certificate: SslCertificate?,
    accent: Color,
    onClearData: () -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val host = UrlUtils.host(url)
    val secure = UrlUtils.isSecure(url)
    var page by remember { mutableStateOf(Page.MAIN) }
    val visits = remember(history, host, incognito) {
        if (incognito) emptyList() else history.filter { UrlUtils.host(it.url) == host }
    }
    val cookies = remember(url, visible) {
        CookieManager.getInstance().getCookie(url)?.split(";")?.count { it.isNotBlank() } ?: 0
    }

    LaunchedEffect(visible) { if (visible) page = Page.MAIN }
    LaunchedEffect(visits.isEmpty(), page) { if (page == Page.HISTORY && visits.isEmpty()) page = Page.MAIN }
    BackHandler(enabled = visible) { if (page != Page.MAIN) page = Page.MAIN else onDismiss() }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(onClick = onDismiss)
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it }
        ) {
            Column(
                Modifier
                    .animateContentSize()
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                    .background(colors.surface)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FaviconTile(title, host, size = 26.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        host,
                        modifier = Modifier.weight(1f, fill = false),
                        color = colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when (page) {
                    Page.MAIN -> {
                        InfoRow(
                            icon = if (secure) MenuIcons.Lock else MenuIcons.LockOpen,
                            title = if (secure) "Connection is secure" else "Connection is not secure",
                            tint = if (secure) null else colors.error,
                            onClick = { page = Page.CONNECTION },
                            subtitle = if (secure) "Encrypted with HTTPS" else "Others might see what you send",
                            trailing = { Chevron() }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        InfoRow(
                            MenuIcons.Cookie,
                            "Cookies and site data",
                            onClick = { page = Page.COOKIES },
                            subtitle = when (cookies) {
                                0 -> "No cookies"
                                1 -> "1 cookie"
                                else -> "$cookies cookies"
                            },
                            trailing = {
                                if (cookies > 0) {
                                    IconButton(onClick = onClearData) {
                                        Icon(MenuIcons.Trash, "Clear site data", Modifier.size(22.dp), tint = accent)
                                    }
                                } else Chevron()
                            }
                        )
                        if (visits.isNotEmpty()) {
                            HorizontalDivider(color = colors.outlineVariant)
                            InfoRow(
                                MenuIcons.History,
                                visitedText(visits.first().visitedAt),
                                onClick = { page = Page.HISTORY },
                                subtitle = "${visits.size} ${if (visits.size == 1) "visit" else "visits"}",
                                trailing = { Chevron() }
                            )
                        }
                    }

                    Page.CONNECTION -> {
                        SubHeader(if (secure) "Connection is secure" else "Connection is not secure") { page = Page.MAIN }
                        val issuer = certificate?.issuedBy?.let { it.oName?.takeIf(String::isNotBlank) ?: it.cName }
                        val text = if (secure) {
                            (if (issuer != null) "Sora verified that $issuer issued this website's certificate.\n\n"
                            else "") + "Your connection to $host is encrypted."
                        } else {
                            "Your connection to $host is not private. Others might be able to see or change what you send " +
                                "or receive, such as passwords or messages."
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp)) {
                            Icon(
                                if (secure) MenuIcons.Lock else MenuIcons.LockOpen,
                                null,
                                Modifier.size(20.dp),
                                tint = if (secure) colors.onSurface else colors.error
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(text, color = colors.onSurface, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }

                    Page.COOKIES -> {
                        SubHeader("Cookies and site data") { page = Page.MAIN }
                        Text(
                            "Cookies and other site data are used to remember you, for example to sign you in " +
                                "or to personalize ads.",
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            color = colors.onSurfaceVariant,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                        InfoRow(
                            icon = MenuIcons.Cookie,
                            title = when (cookies) {
                                0 -> "No cookies"
                                1 -> "1 cookie"
                                else -> "$cookies cookies"
                            },
                            onClick = {},
                            trailing = {
                                if (cookies > 0) {
                                    IconButton(onClick = onClearData) {
                                        Icon(MenuIcons.Trash, "Clear site data", Modifier.size(22.dp), tint = accent)
                                    }
                                }
                            }
                        )
                    }

                    Page.HISTORY -> {
                        SubHeader("History") { page = Page.MAIN }
                        val rows = remember(visits) {
                            buildList<Any> {
                                var last = ""
                                visits.take(100).forEach {
                                    val label = dayLabel(it.visitedAt)
                                    if (label != last) { add(label); last = label }
                                    add(it)
                                }
                            }
                        }
                        LazyColumn(Modifier.heightIn(max = 420.dp)) {
                            items(rows, key = { if (it is HistoryItem) it.id else it }) { row ->
                                if (row is HistoryItem) {
                                    HistoryRow(row, onClick = { onOpen(row.url) }, onDelete = { onDeleteHistory(row.id) })
                                } else {
                                    Text(
                                        row as String,
                                        modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    subtitle: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint ?: colors.onSurface)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = colors.onSurfaceVariant, fontSize = 13.sp)
        }
        trailing?.invoke()
    }
}

@Composable
private fun Chevron() {
    Icon(MenuIcons.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onBack).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(MenuIcons.Back, "Back", Modifier.size(22.dp), tint = colors.onSurface)
        Spacer(Modifier.width(16.dp))
        Text(title, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, onClick: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val host = UrlUtils.host(item.url)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FaviconTile(item.title, host, size = 36.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = colors.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(host, color = colors.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
            Icon(MenuIcons.Close, "Remove", Modifier.size(22.dp), tint = colors.onSurface.copy(alpha = 0.8f))
        }
    }
}

internal fun dayDiff(ts: Long): Long {
    val zone = TimeZone.getDefault()
    fun index(t: Long) = (t + zone.getOffset(t)) / 86_400_000L
    return index(System.currentTimeMillis()) - index(ts)
}

internal fun dateText(ts: Long): String = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ts))

private fun dayLabel(ts: Long): String = when (dayDiff(ts)) {
    0L -> "Today - ${dateText(ts)}"
    1L -> "Yesterday - ${dateText(ts)}"
    else -> dateText(ts)
}

private fun visitedText(ts: Long): String = when (dayDiff(ts)) {
    0L -> "Last visited today"
    1L -> "Last visited yesterday"
    else -> "Last visited ${dateText(ts)}"
}
