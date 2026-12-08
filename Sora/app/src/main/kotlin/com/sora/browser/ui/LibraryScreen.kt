// File: LibraryScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Bookmarks and history lists with favicons, search, day headers, swipe between pages (pager),
//              swipe-to-delete, multi-select (copy link, share, move to folder / bookmark, delete, select all),
//              bookmark folders + sorting, history date filter, delete all

package com.sora.browser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.data.Repository
import com.sora.browser.util.UrlUtils
import kotlinx.coroutines.launch

@Immutable
private class Entry(val id: Long, val title: String, val url: String, val time: Long, val folder: String)

private enum class BookmarkSort(val label: String, val short: String) {
    NEWEST("Newest first", "Newest"),
    OLDEST("Oldest first", "Oldest"),
    NAME("Name A to Z", "A-Z")
}

private enum class HistoryRange(val label: String) {
    ALL("All"), TODAY("Today"), YESTERDAY("Yesterday"), WEEK("Last 7 days")
}

private fun matches(query: String, title: String, url: String) =
    query.isBlank() || title.contains(query, true) || url.contains(query, true)

private fun inRange(range: HistoryRange, ts: Long): Boolean = when (range) {
    HistoryRange.ALL -> true
    HistoryRange.TODAY -> dayDiff(ts) == 0L
    HistoryRange.YESTERDAY -> dayDiff(ts) == 1L
    HistoryRange.WEEK -> dayDiff(ts) in 0L..6L
}

@Composable
fun LibraryScreen(repo: Repository, onOpen: (String) -> Unit, onClose: () -> Unit, initialPage: Int = 0, accent: Color = Color.Unspecified) {
    val colors = MaterialTheme.colorScheme
    val tabAccent = if (accent == Color.Unspecified) colors.onSurface else accent
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 1)) { 2 }
    val page = pagerState.currentPage
    var query by remember { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmAll by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var folder by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(BookmarkSort.NEWEST) }
    var range by remember { mutableStateOf(HistoryRange.ALL) }
    val bookmarks by repo.bookmarks.collectAsState(initial = emptyList())
    val history by repo.history.collectAsState(initial = emptyList())
    val total = if (page == 0) bookmarks.size else history.size

    val folders = remember(bookmarks) {
        bookmarks.map { it.folder }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    }
    // a folder that no longer holds anything falls back to "All"
    val activeFolder = folder?.takeIf { it in folders }

    val bmEntries = remember(bookmarks, query, activeFolder, sort) {
        val list = bookmarks.filter { (activeFolder == null || it.folder == activeFolder) && matches(query, it.title, it.url) }
        when (sort) {
            BookmarkSort.NEWEST -> list.sortedByDescending { it.createdAt }
            BookmarkSort.OLDEST -> list.sortedBy { it.createdAt }
            BookmarkSort.NAME -> list.sortedBy { it.title.lowercase() }
        }.map { Entry(it.id, it.title, it.url, it.createdAt, it.folder) }
    }
    val histEntries = remember(history, query, range) {
        history.filter { inRange(range, it.visitedAt) && matches(query, it.title, it.url) }
            .map { Entry(it.id, it.title, it.url, it.visitedAt, "") }
    }
    val entries = if (page == 0) bmEntries else histEntries
    // only what is still visible counts as selected (a filter or search may hide some)
    val picked = entries.filter { it.id in selected }

    fun exitSelect() {
        selecting = false
        selected = emptySet()
    }

    // a fresh page starts with an empty search and no selection
    LaunchedEffect(page) { query = ""; exitSelect() }
    BackHandler(enabled = selecting) { exitSelect() }

    fun copyLinks() {
        val text = picked.joinToString("\n") { it.url }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("link", text))
        Toast.makeText(context, if (picked.size == 1) "Link copied" else "${picked.size} links copied", Toast.LENGTH_SHORT).show()
        exitSelect()
    }

    fun shareLinks() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, picked.joinToString("\n") { it.url })
        }
        runCatching {
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        exitSelect()
    }

    fun deletePicked() {
        val ids = picked.map { it.id }
        scope.launch { if (page == 0) repo.deleteBookmarks(ids) else repo.deleteHistoryMany(ids) }
        Toast.makeText(context, if (ids.size == 1) "Deleted" else "${ids.size} deleted", Toast.LENGTH_SHORT).show()
        exitSelect()
    }

    fun bookmarkPicked() {
        val items = picked.toList()
        scope.launch { items.forEach { repo.addBookmarkIfMissing(it.title, it.url) } }
        Toast.makeText(context, if (items.size == 1) "Bookmarked" else "${items.size} bookmarked", Toast.LENGTH_SHORT).show()
        exitSelect()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .blockTouches()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (selecting) {
            val allPicked = entries.isNotEmpty() && picked.size == entries.size
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable { exitSelect() },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(MenuIcons.Close, "Cancel", Modifier.size(26.dp), tint = colors.onBackground)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${picked.size} selected",
                    modifier = Modifier.weight(1f),
                    color = colors.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (allPicked) "Deselect all" else "Select all",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { selected = if (allPicked) emptySet() else entries.map { it.id }.toSet() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = colors.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(MenuIcons.Back, "Back", Modifier.size(28.dp), tint = colors.onBackground)
                }
                Spacer(Modifier.width(8.dp))
                listOf("Bookmarks", "History").forEachIndexed { index, label ->
                    val isSel = pagerState.targetPage == index
                    Text(
                        label,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (isSel) colors.onBackground else colors.onSurfaceVariant,
                        fontSize = 18.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
        SearchField(query, flat = true) { query = it }

        // folder chips + sort (bookmarks) / date filter (history)
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (page == 0) {
                    FilterTab("All", activeFolder == null, tabAccent) { folder = null }
                    folders.forEach { f -> FilterTab(f, activeFolder == f, tabAccent) { folder = f } }
                } else {
                    HistoryRange.values().forEach { r -> FilterTab(r.label, range == r, tabAccent) { range = r } }
                }
            }
            if (page == 0) SortButton(sort) { sort = it } else Spacer(Modifier.width(16.dp))
        }

        // swipe left / right to flip between Bookmarks and History (snaps like iOS)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            userScrollEnabled = !selecting
        ) { p ->
            LibraryList(
                page = p,
                entries = if (p == 0) bmEntries else histEntries,
                hasAny = if (p == 0) bookmarks.isNotEmpty() else history.isNotEmpty(),
                selecting = selecting && p == page,
                selected = selected,
                onOpen = onOpen,
                onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
                onStartSelect = { id -> selecting = true; selected = setOf(id) },
                onDelete = { id -> scope.launch { if (p == 0) repo.deleteBookmark(id) else repo.deleteHistory(id) } }
            )
        }
        HorizontalDivider(color = colors.outlineVariant)
        if (selecting) {
            val has = picked.isNotEmpty()
            Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 4.dp)) {
                SelectAction("Copy link", MenuIcons.Copy, picked.size == 1) { copyLinks() }
                SelectAction("Share", MenuIcons.Share, has) { shareLinks() }
                if (page == 0) SelectAction("Move", MenuIcons.Folder, has) { showMove = true }
                else SelectAction("Bookmark", MenuIcons.Bookmark, has) { bookmarkPicked() }
                SelectAction("Delete", MenuIcons.Trash, has, danger = true) { deletePicked() }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                BarAction("Delete all", MenuIcons.Trash, enabled = total > 0) { confirmAll = true }
                BarAction("Select", MenuIcons.CheckCircle, enabled = entries.isNotEmpty()) { selecting = true }
            }
        }
    }

    if (showMove) {
        MoveToFolderDialog(
            folders = folders,
            onDismiss = { showMove = false },
            onMove = { name ->
                val ids = picked.map { it.id }
                showMove = false
                exitSelect()
                scope.launch { repo.moveBookmarks(ids, name) }
                folder = name.ifBlank { null }
            }
        )
    }

    if (confirmAll) {
        SoraDialog(
            title = if (page == 0) "Delete all bookmarks" else "Delete all history",
            icon = MenuIcons.Trash,
            onDismiss = { confirmAll = false },
            confirmLabel = "Delete all",
            confirmIcon = MenuIcons.Trash,
            danger = true,
            onConfirm = {
                confirmAll = false
                exitSelect()
                scope.launch { if (page == 0) repo.clearBookmarks() else repo.clearHistory() }
            }
        ) {
            Text(
                if (page == 0) "All your bookmarks will be removed." else "All your browsing history will be removed.",
                color = colors.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }
}

/** One page of the pager: the bookmarks list (page 0) or the history list (page 1). */
@Composable
private fun LibraryList(
    page: Int,
    entries: List<Entry>,
    hasAny: Boolean,
    selecting: Boolean,
    selected: Set<Long>,
    onOpen: (String) -> Unit,
    onToggle: (Long) -> Unit,
    onStartSelect: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val rows = remember(entries, page) {
        if (page == 0) entries else buildList<Any> {
            var last = ""
            entries.forEach {
                val label = dayHeader(it.time)
                if (label != last) { add(label); last = label }
                add(it)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (rows.isEmpty()) {
            EmptyState(
                when {
                    hasAny -> "No results"
                    page == 0 -> "No bookmarks yet"
                    else -> "No history yet"
                }
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(rows, key = { if (it is Entry) it.id else it }) { row ->
                    if (row is Entry) {
                        val line = @Composable {
                            LibraryRow(
                                entry = row,
                                selecting = selecting,
                                isSelected = row.id in selected,
                                onClick = { if (selecting) onToggle(row.id) else onOpen(row.url) },
                                onLongClick = { if (selecting) onToggle(row.id) else onStartSelect(row.id) }
                            )
                        }
                        // delete = swipe AWAY from the other page, so the pager keeps the other direction:
                        // Bookmarks rows swipe right, History rows swipe left. Off while selecting.
                        SwipeToDelete(
                            onDelete = { onDelete(row.id) },
                            modifier = Modifier.animateItem(),
                            side = if (page == 0) SwipeSide.RIGHT else SwipeSide.LEFT,
                            enabled = !selecting,
                            shape = RoundedCornerShape(0.dp),
                            content = line
                        )
                    } else {
                        Text(
                            row as String,
                            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/** Plain-text filter (same look as the Downloads page): coloured label with a short underline when selected. */
@Composable
private fun FilterTab(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            color = if (selected) accent else colors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(16.dp).height(2.dp).clip(CircleShape).background(if (selected) accent else Color.Transparent))
    }
}

@Composable
private fun SortButton(sort: BookmarkSort, onChange: (BookmarkSort) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(start = 4.dp, end = 10.dp)) {
        Text(
            "Sort: ${sort.short}",
            modifier = Modifier
                .clickable { open = true }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            color = colors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            BookmarkSort.values().forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            fontWeight = if (option == sort) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    onClick = { onChange(option); open = false }
                )
            }
        }
    }
}

/** One action of the selection bar: icon above a small label. */
@Composable
private fun RowScope.SelectAction(label: String, icon: ImageVector, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (danger) colors.error else colors.onBackground
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
        Spacer(Modifier.height(3.dp))
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Pick an existing folder, "No folder", or type a new folder name. */
@Composable
private fun MoveToFolderDialog(folders: List<String>, onDismiss: () -> Unit, onMove: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var choice by remember { mutableStateOf<String?>(null) } // "" = no folder
    var newName by remember { mutableStateOf("") }
    val typed = newName.trim()
    SoraDialog(
        title = "Move to folder",
        icon = MenuIcons.Folder,
        onDismiss = onDismiss,
        confirmLabel = "Move",
        confirmIcon = MenuIcons.Check,
        confirmEnabled = typed.isNotEmpty() || choice != null,
        onConfirm = { onMove(if (typed.isNotEmpty()) typed else choice.orEmpty()) }
    ) {
        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            (listOf("") + folders).forEach { f ->
                val on = typed.isEmpty() && choice == f
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { choice = f; newName = "" }
                        .padding(horizontal = 8.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(MenuIcons.Folder, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (f.isEmpty()) "No folder" else f,
                        modifier = Modifier.weight(1f),
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (on) Icon(MenuIcons.Check, null, Modifier.size(18.dp), tint = colors.onSurface)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TextField(
            value = newName,
            onValueChange = { newName = it.take(24) },
            singleLine = true,
            placeholder = { Text("New folder name") },
            shape = RoundedCornerShape(16.dp),
            colors = soraFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun BarAction(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = color)
        Spacer(Modifier.width(8.dp))
        Text(label, color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SearchField(value: String, flat: Boolean = false, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (flat) 24.dp else 28.dp)
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(if (flat) 48.dp else 56.dp)
            .clip(shape)
            .background(colors.surfaceVariant)
            .then(if (flat) Modifier else Modifier.border(1.dp, colors.outlineVariant, shape))
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(MenuIcons.Find, null, Modifier.size(19.dp), tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("Search", color = colors.onSurfaceVariant, fontSize = 15.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.onSurface)
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).clickable { onChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(MenuIcons.Close, "Clear", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryRow(
    entry: Entry,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.surfaceVariant else colors.background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selecting) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.onSurface else Color.Transparent)
                    .border(1.5.dp, if (isSelected) colors.onSurface else colors.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) Icon(MenuIcons.Check, null, Modifier.size(14.dp), tint = colors.background)
            }
            Spacer(Modifier.width(12.dp))
        }
        FaviconTile(entry.title, UrlUtils.host(entry.url), size = 40.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = colors.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.url.removePrefix("https://").removePrefix("http://"),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun dayHeader(ts: Long): String = when (dayDiff(ts)) {
    0L -> "Today"
    1L -> "Yesterday"
    else -> dateText(ts)
}
