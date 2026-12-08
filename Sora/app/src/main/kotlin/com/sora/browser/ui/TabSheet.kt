// File: TabSheet.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Bottom sheet tab list - search filter, list/grid toggle with small thumbnails, tap to switch, X to close, + for a new tab

package com.sora.browser.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.browser.BrowserTab
import com.sora.browser.browser.TabManager
import com.sora.browser.util.UrlUtils

/** NavBar height (44dp + 2dp padding on each side); the sheet sits right on top of it. */
private val NAV_BAR_HEIGHT = 48.dp

@Composable
fun TabSheet(
    visible: Boolean,
    tabs: TabManager,
    accent: Color,
    onDismiss: () -> Unit,
    splitTop: Long? = null,
    splitBottom: Long? = null
) {
    val colors = MaterialTheme.colorScheme
    var grid by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(visible) { if (!visible) query = "" }
    val shown = tabs.tabs.filter {
        query.isBlank() || tabLabel(it).contains(query, true) || it.url.contains(query, true)
    }
    fun badgeOf(tab: BrowserTab): String? = when (tab.id) {
        splitTop -> "Top"
        splitBottom -> "Bottom"
        else -> null
    }

    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = NAV_BAR_HEIGHT)) {
        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(onClick = onDismiss)
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(colors.surface.copy(alpha = 0.97f))
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                // tab search (acts as a filter) + list / grid switch
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceVariant)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(MenuIcons.Find, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Search tabs", color = colors.onSurfaceVariant, fontSize = 14.sp)
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = TextStyle(color = colors.onSurface, fontSize = 14.sp),
                                cursorBrush = SolidColor(colors.onSurface)
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).clickable { query = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(MenuIcons.Close, "Clear", Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                            }
                        }
                    }
                    IconButton(onClick = { grid = !grid }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            if (grid) MenuIcons.ListView else MenuIcons.Grid,
                            if (grid) "List view" else "Grid view",
                            Modifier.size(22.dp),
                            tint = colors.onSurface
                        )
                    }
                }

                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        Text("No matching tabs", color = colors.onSurfaceVariant, fontSize = 14.sp)
                    }
                } else if (grid) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.heightIn(max = 340.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        gridItems(shown, key = { it.id }) { tab ->
                            TabCard(
                                tab = tab,
                                current = tab.id == tabs.currentId,
                                accent = accent,
                                badge = badgeOf(tab),
                                onOpen = { tabs.select(tab.id); onDismiss() },
                                onClose = { tabs.closeTab(tab.id) }
                            )
                        }
                    }
                } else {
                    LazyColumn(Modifier.heightIn(max = 340.dp).padding(top = 4.dp)) {
                        items(shown, key = { it.id }) { tab ->
                            TabRow(
                                tab = tab,
                                current = tab.id == tabs.currentId,
                                accent = accent,
                                badge = badgeOf(tab),
                                onOpen = { tabs.select(tab.id); onDismiss() },
                                onClose = { tabs.closeTab(tab.id) }
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clickable { tabs.closeAll(); onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Close all", color = colors.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clickable {
                                tabs.newTab(incognito = tabs.current?.incognito == true)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(MenuIcons.Plus, "New tab", Modifier.size(26.dp), tint = colors.onSurface)
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun tabLabel(tab: BrowserTab): String {
    val host = UrlUtils.host(tab.url)
    return when {
        tab.isHome && tab.incognito -> "Incognito tab"
        tab.isHome -> "Homepage"
        else -> tab.title.ifBlank { host }
    }
}

/** Small preview of the page: the saved thumbnail when there is one, otherwise the tab's icon. */
@Composable
private fun TabThumb(tab: BrowserTab, modifier: Modifier, iconSize: Int) {
    val colors = MaterialTheme.colorScheme
    val host = UrlUtils.host(tab.url)
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(0.5.dp, colors.outline, shape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = tab.thumbnail
        when {
            bmp != null -> Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
            tab.isHome && tab.incognito -> Icon(MenuIcons.Incognito, null, Modifier.size(iconSize.dp), tint = colors.onSurface)
            tab.isHome -> Icon(MenuIcons.Globe, null, Modifier.size(iconSize.dp), tint = colors.onSurface)
            else -> FaviconTile(tab.title, host, size = iconSize.dp)
        }
    }
}

@Composable
private fun TabCard(tab: BrowserTab, current: Boolean, accent: Color, badge: String?, onOpen: () -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .clip(shape)
            .background(colors.surface)
            .background(if (current) accent.copy(alpha = 0.08f) else Color.Transparent)
            .border(if (current) 1.5.dp else 0.5.dp, if (current) accent else colors.outline, shape)
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tabLabel(tab),
                modifier = Modifier.weight(1f),
                color = if (current) accent else colors.onSurface,
                fontSize = 13.sp,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(MenuIcons.Close, "Close tab", Modifier.size(16.dp), tint = colors.onSurface)
            }
        }
        Box(Modifier.padding(end = 8.dp)) {
            TabThumb(tab, Modifier.fillMaxWidth().aspectRatio(1.3f), iconSize = 32)
            if (badge != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(MenuIcons.Split, null, Modifier.size(11.dp), tint = accent)
                    Spacer(Modifier.width(3.dp))
                    Text(badge, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TabRow(tab: BrowserTab, current: Boolean, accent: Color, badge: String?, onOpen: () -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onOpen)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TabThumb(tab, Modifier.size(width = 44.dp, height = 34.dp), iconSize = 22)
        Spacer(Modifier.width(14.dp))
        Text(
            tabLabel(tab),
            modifier = Modifier.weight(1f),
            color = if (current) accent else colors.onSurface,
            fontSize = 16.sp,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge != null) {
            Row(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(MenuIcons.Split, null, Modifier.size(12.dp), tint = accent)
                Spacer(Modifier.width(4.dp))
                Text(badge, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
            Icon(MenuIcons.Close, "Close tab", Modifier.size(22.dp), tint = colors.onSurface)
        }
    }
}
