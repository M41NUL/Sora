// File: DownloadsScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: In-app Downloads page - plain-text filters, file logo (APK icon / thumbnail), light text,
//              3-column stats (speed / elapsed / left, size / took / finished) and select-to-delete

package com.sora.browser.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sora.browser.util.DownloadEngine
import com.sora.browser.util.DownloadItem
import com.sora.browser.util.DownloadKind
import com.sora.browser.util.Downloads
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/* ── Screen ─────────────────────────────────────────────────────────── */

private enum class SortMode(val label: String) { NEWEST("Newest"), OLDEST("Oldest"), NAME("Name"), SIZE("Size") }

@Composable
fun DownloadsScreen(accent: Color, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val downloads by DownloadEngine.items.collectAsState()
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(SortMode.NEWEST) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmAll by remember { mutableStateOf(false) }
    var confirmSelected by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DownloadItem?>(null) }

    LaunchedEffect(Unit) { DownloadEngine.init(context) }

    val tabScroll = rememberScrollState()
    val tabScope = rememberCoroutineScope()
    val tabKinds = remember { listOf<DownloadKind?>(null) + DownloadKind.entries.filter { it != DownloadKind.OTHER } }
    // the lists sit in a pager: swipe left/right to change filter (snaps like iOS); the selected filter is the page
    val pagerState = rememberPagerState { tabKinds.size }
    val kind = tabKinds[pagerState.currentPage]
    var tabViewport by remember { mutableIntStateOf(0) }
    val tabLeft = remember { mutableStateMapOf<Int, Int>() }
    val tabWidth = remember { mutableStateMapOf<Int, Int>() }

    /** Slides the filter row so the given tab sits in the middle (it stops by itself at both ends). */
    suspend fun centerTab(index: Int) {
        val left = tabLeft[index] ?: return
        val w = tabWidth[index] ?: return
        tabScroll.animateScrollTo((left + w / 2 - tabViewport / 2).coerceIn(0, tabScroll.maxValue))
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { centerTab(it) }
    }

    fun visible(k: DownloadKind?): List<DownloadItem> {
        val list = downloads.filter { (k == null || it.kind == k) && (query.isBlank() || it.name.contains(query, true)) }
        return when (sort) {
            SortMode.NEWEST -> list
            SortMode.OLDEST -> list.reversed()
            SortMode.NAME -> list.sortedBy { it.name.lowercase() }
            SortMode.SIZE -> list.sortedByDescending { if (it.finished) it.size else it.done }
        }
    }

    fun rowsOf(list: List<DownloadItem>): List<Any> {
        // day headings only make sense when the list is in date order
        if (sort == SortMode.NAME || sort == SortMode.SIZE) return list
        return buildList<Any> {
            var last = ""
            list.forEach {
                val label = dayLabel(it.time)
                if (label != last) { add(label); last = label }
                add(it)
            }
        }
    }

    val shown = remember(downloads, query, kind, sort) { visible(kind) }
    // only ids that still exist
    val selectedIds = downloads.filter { it.id in selected }.map { it.id }
    val single = if (selectedIds.size == 1) downloads.firstOrNull { it.id == selectedIds[0] } else null
    val canAct = single?.finished == true

    fun toggle(id: Long) { selected = if (id in selected) selected - id else selected + id }
    fun stopSelecting() { selecting = false; selected = emptySet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .blockTouches()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(MenuIcons.Back, "Back", Modifier.size(26.dp), tint = colors.onBackground)
            }
            Text("Downloads", color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
        SearchField(query) { query = it }
        // plain-text filters: scroll left/right; tapping one switches the list at once and slides it to the middle
        Row(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { tabViewport = it.width }
                .horizontalScroll(tabScroll)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            tabKinds.forEachIndexed { index, k ->
                Box(
                    Modifier.onGloballyPositioned {
                        tabLeft[index] = it.positionInParent().x.roundToInt()
                        tabWidth[index] = it.size.width
                    }
                ) {
                    FilterTab(k?.label ?: "All", pagerState.targetPage == index, accent) {
                        // tapping the active filter goes back to All
                        val goal = if (index != 0 && pagerState.targetPage == index) 0 else index
                        tabScope.launch { pagerState.animateScrollToPage(goal) }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { pageIndex ->
                val k = tabKinds[pageIndex]
                val rows = remember(downloads, query, k, sort) { rowsOf(visible(k)) }
                if (rows.isEmpty()) {
                    if (downloads.isEmpty()) {
                        EmptyDownloads(MenuIcons.Download, "No downloads yet", "Files you download will show up here", accent)
                    } else {
                        EmptyDownloads(MenuIcons.Find, "No results", "Try another name or filter", accent)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(rows, key = { if (it is DownloadItem) it.id else it }) { row ->
                            if (row is DownloadItem) {
                                DownloadRow(
                                    item = row,
                                    selecting = selecting,
                                    selected = row.id in selected,
                                    accent = accent,
                                    onClick = {
                                        when {
                                            selecting -> toggle(row.id)
                                            row.finished -> if (!Downloads.open(context, row)) {
                                                Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
                                            }
                                            row.failed || row.paused -> DownloadEngine.resume(context, row.id)
                                            else -> Toast.makeText(context, "Still downloading", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onLongClick = {
                                        if (!selecting) { selecting = true; selected = setOf(row.id) } else toggle(row.id)
                                    },
                                    onPause = { DownloadEngine.pause(context, row.id) },
                                    onResume = { DownloadEngine.resume(context, row.id) },
                                    onDelete = { DownloadEngine.remove(context, row.id) }
                                )
                            } else {
                                Text(
                                    row as String,
                                    modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            if (selecting) {
                val allShown = shown.isNotEmpty() && shown.all { it.id in selected }
                BottomAction(if (allShown) "Clear" else "All", null, shown.isNotEmpty()) {
                    selected = if (allShown) emptySet() else shown.map { it.id }.toSet()
                }
                BottomAction("Share", null, canAct) {
                    single?.let { item ->
                        Downloads.shareIntent(context, item)?.let { runCatching { context.startActivity(it) } }
                    }
                }
                BottomAction("Rename", null, canAct) { renameTarget = single }
                BottomAction(
                    if (selectedIds.isEmpty()) "Delete" else "Delete (${selectedIds.size})",
                    null,
                    selectedIds.isNotEmpty(),
                    danger = true
                ) { confirmSelected = true }
                BottomAction("Done", null, true) { stopSelecting() }
            } else {
                BottomAction("Sort: ${sort.label}", null, downloads.size > 1) {
                    sort = SortMode.entries[(sort.ordinal + 1) % SortMode.entries.size]
                }
                BottomAction("Delete all", MenuIcons.Trash, downloads.isNotEmpty()) { confirmAll = true }
                BottomAction("Select", MenuIcons.Edit, downloads.isNotEmpty()) { selecting = true; selected = emptySet() }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        SoraDialog(
            title = "Rename",
            icon = MenuIcons.Edit,
            onDismiss = { renameTarget = null },
            confirmLabel = "Rename",
            confirmEnabled = text.isNotBlank() && text != target.name,
            onConfirm = {
                val newName = text
                renameTarget = null
                tabScope.launch(Dispatchers.IO) {
                    val ok = DownloadEngine.rename(context, target.id, newName)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, if (ok) "Renamed" else "Couldn't rename", Toast.LENGTH_SHORT).show()
                    }
                }
                stopSelecting()
            }
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
        }
    }

    if (confirmAll) {
        SoraDialog(
            title = "Delete all downloads",
            icon = MenuIcons.Trash,
            onDismiss = { confirmAll = false },
            confirmLabel = "Delete all",
            confirmIcon = MenuIcons.Trash,
            danger = true,
            onConfirm = {
                confirmAll = false
                stopSelecting()
                DownloadEngine.removeAll(context, downloads.map { it.id })
            }
        ) {
            Text(
                "The downloaded files will also be deleted from your device.",
                color = colors.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }

    if (confirmSelected) {
        val n = selectedIds.size
        SoraDialog(
            title = if (n == 1) "Delete 1 download" else "Delete $n downloads",
            icon = MenuIcons.Trash,
            onDismiss = { confirmSelected = false },
            confirmLabel = "Delete",
            confirmIcon = MenuIcons.Trash,
            danger = true,
            onConfirm = {
                confirmSelected = false
                DownloadEngine.removeAll(context, selectedIds)
                stopSelecting()
            }
        ) {
            Text(
                "The selected files will also be deleted from your device.",
                color = colors.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }
}

/* ── Plain-text filter + bottom actions ─────────────────────────────── */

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
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(16.dp).height(2.dp).clip(CircleShape).background(if (selected) accent else Color.Transparent))
    }
}

@Composable
private fun BottomAction(label: String, icon: ImageVector?, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (danger && enabled) colors.error else colors.onBackground
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(17.dp), tint = tint)
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = tint, fontSize = 13.sp, maxLines = 1)
    }
}

/* ── Download row ───────────────────────────────────────────────────── */

@Composable
private fun DownloadRow(
    item: DownloadItem,
    selecting: Boolean,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val muted = colors.onSurfaceVariant
    val tap by rememberUpdatedState(onClick)
    val longTap by rememberUpdatedState(onLongClick)
    Column(
        Modifier
            .padding(horizontal = 14.dp, vertical = 3.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.06f) else colors.surface)
            .border(if (selected) 1.dp else 0.5.dp, if (selected) accent else colors.outline, shape)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { longTap() }, onTap = { tap() }) }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                SelectDot(selected, accent)
                Spacer(Modifier.width(12.dp))
            }
            FileLogo(item, accent)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(1.dp))
                when {
                    item.failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(MenuIcons.Warning, null, Modifier.size(13.dp), tint = colors.error)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            item.error.ifBlank { "Connection lost" } + if (item.done > 0 && item.size > 0) "  -  ${item.percent}%" else "",
                            color = colors.error,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    item.active -> Text(
                        when {
                            item.paused && item.size > 0 -> "${item.error.ifBlank { "Paused" }}  -  ${item.percent}%  -  ${Downloads.sizeText(item.done)} of ${Downloads.sizeText(item.size)}"
                            item.paused -> item.error.ifBlank { "Paused" }
                            item.size > 0 -> "${item.percent}%  -  ${Downloads.sizeText(item.done)} of ${Downloads.sizeText(item.size)}"
                            else -> "Downloading...  " + Downloads.sizeText(item.done)
                        },
                        color = muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    else -> Text(kindText(item.kind), color = muted, fontSize = 12.sp, maxLines = 1)
                }
            }
            if (!selecting) {
                if (item.finished) {
                    Icon(MenuIcons.CheckCircle, null, Modifier.size(18.dp), tint = accent)
                } else {
                    when {
                        item.running -> RowAction(MenuIcons.Pause, "Pause", colors.onSurface, colors.surfaceVariant, onPause)
                        else -> RowAction(
                            if (item.failed) MenuIcons.Refresh else MenuIcons.Play,
                            if (item.failed) "Retry" else "Resume",
                            colors.onSurface, colors.surfaceVariant, onResume
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    RowAction(MenuIcons.Close, "Cancel", muted, Color.Transparent, onDelete)
                }
            }
        }

        if (item.active) {
            Spacer(Modifier.height(8.dp))
            val barColor = if (item.paused) accent.copy(alpha = 0.45f) else accent
            val barModifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
            if (item.size > 0) {
                LinearProgressIndicator(
                    progress = { (item.done.toFloat() / item.size).coerceIn(0f, 1f) },
                    modifier = barModifier, color = barColor, trackColor = colors.surfaceVariant
                )
            } else if (item.paused) {
                LinearProgressIndicator(progress = { 0f }, modifier = barModifier, color = barColor, trackColor = colors.surfaceVariant)
            } else {
                LinearProgressIndicator(modifier = barModifier, color = barColor, trackColor = colors.surfaceVariant)
            }
            StatsRow(
                Stat(MenuIcons.Speed, if (item.running && item.speed > 0) Downloads.speedText(item.speed) else "--", "Speed", false),
                Stat(MenuIcons.Clock, if (item.elapsedMs > 0) Downloads.durationText(item.elapsedMs) else "--", "Elapsed", false),
                Stat(MenuIcons.Hourglass, etaValue(item), "Left", true),
                accent
            )
        } else if (item.finished) {
            StatsRow(
                Stat(MenuIcons.Storage, Downloads.sizeText(item.size).ifEmpty { "--" }, "Size", false),
                Stat(MenuIcons.Clock, if (item.elapsedMs > 0) Downloads.durationText(item.elapsedMs) else "--", "Took", false),
                Stat(MenuIcons.Check, timeLabel(item.time), "Finished", false),
                accent
            )
        }
    }
}

private class Stat(val icon: ImageVector, val value: String, val label: String, val highlight: Boolean)

@Composable
private fun StatsRow(a: Stat, b: Stat, c: Stat, accent: Color) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(6.dp))
    HorizontalDivider(color = colors.outlineVariant)
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth()) {
        listOf(a, b, c).forEach { st ->
            val tint = if (st.highlight) accent else colors.onSurfaceVariant
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(st.icon, null, Modifier.size(12.dp), tint = tint)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        st.value,
                        color = if (st.highlight) accent else colors.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
                Text(st.label, color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

/** "6s", "Almost done", or "--". */
private fun etaValue(item: DownloadItem): String {
    val eta = item.etaMs
    return when {
        eta < 0 -> "--"
        eta < 1000 -> "Almost done"
        else -> Downloads.durationText(eta)
    }
}

/* ── File logo ──────────────────────────────────────────────────────── */

/** APK icon / video thumbnail / image preview when the file has one, otherwise a plain kind icon (no box). */
@Composable
private fun FileLogo(item: DownloadItem, accent: Color) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val logo by produceState<Bitmap?>(Downloads.cachedLogo(item.id), item.id, item.finished, item.location) {
        value = if (item.finished) withContext(Dispatchers.IO) { Downloads.logoFor(context, item) } else null
    }
    val clip = RoundedCornerShape(10.dp)
    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
        val bmp = logo
        when {
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize().clip(clip),
                contentScale = ContentScale.Crop
            )
            item.finished && item.kind == DownloadKind.IMAGES -> AsyncImage(
                model = remember(item.id, item.location) { Downloads.uriFor(context, item) },
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize().clip(clip),
                contentScale = ContentScale.Crop
            )
            else -> Icon(kindIcon(item.kind), null, Modifier.size(24.dp), tint = if (item.failed) colors.error else accent)
        }
    }
}

@Composable
private fun SelectDot(on: Boolean, accent: Color) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (on) accent else Color.Transparent)
            .border(1.5.dp, if (on) accent else colors.outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (on) Icon(MenuIcons.Check, null, Modifier.size(14.dp), tint = Color.White)
    }
}

@Composable
private fun RowAction(icon: ImageVector, description: String, tint: Color, background: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(30.dp).clip(CircleShape).background(background).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, Modifier.size(16.dp), tint = tint)
    }
}

/* ── Empty state ────────────────────────────────────────────────────── */

@Composable
private fun EmptyDownloads(icon: ImageVector, title: String, hint: String, accent: Color) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "emptyBob")
    val bob by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appear by animateFloatAsState(if (appeared) 1f else 0f, tween(450), label = "appear")
    Column(
        Modifier.fillMaxSize().graphicsLayer { alpha = appear },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, Modifier.size(44.dp).graphicsLayer { translationY = bob.dp.toPx() }, tint = accent)
        Spacer(Modifier.height(14.dp))
        Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(hint, color = colors.onSurfaceVariant, fontSize = 13.sp)
    }
}

/* ── Helpers ────────────────────────────────────────────────────────── */

private fun kindIcon(kind: DownloadKind): ImageVector = when (kind) {
    DownloadKind.APK -> MenuIcons.Android
    DownloadKind.ARCHIVES -> MenuIcons.Archive
    DownloadKind.DOCUMENTS -> MenuIcons.Document
    DownloadKind.IMAGES -> MenuIcons.Gallery
    DownloadKind.VIDEO -> MenuIcons.Movie
    DownloadKind.AUDIO -> MenuIcons.Audio
    DownloadKind.OTHER -> MenuIcons.Attach
}

private fun kindText(kind: DownloadKind): String = when (kind) {
    DownloadKind.APK -> "Android APK"
    DownloadKind.OTHER -> "File"
    else -> kind.label.removeSuffix("s")
}

private fun dayLabel(time: Long): String {
    fun same(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    val day = Calendar.getInstance().apply { timeInMillis = time }
    val now = Calendar.getInstance()
    if (same(now, day)) return "Today"
    now.add(Calendar.DAY_OF_YEAR, -1)
    if (same(now, day)) return "Yesterday"
    return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(time))
}

private fun timeLabel(time: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(time))
