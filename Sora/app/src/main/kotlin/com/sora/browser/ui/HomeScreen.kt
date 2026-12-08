// File: HomeScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Start page - animated logo, greeting, search, bookmarks, shortcuts and recent sites

package com.sora.browser.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sora.browser.data.Bookmark
import com.sora.browser.data.HistoryItem
import com.sora.browser.data.Prefs
import com.sora.browser.util.UrlUtils
import com.sora.browser.util.WeatherApi
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class Shortcut(val title: String, val url: String, val domain: String = UrlUtils.host(url))

private const val MAX_SHORTCUTS = 10

val PopularSites = listOf(
    Shortcut("Google", "https://www.google.com", "google.com"),
    Shortcut("YouTube", "https://m.youtube.com", "youtube.com"),
    Shortcut("Facebook", "https://m.facebook.com", "facebook.com"),
    Shortcut("Instagram", "https://www.instagram.com", "instagram.com"),
    Shortcut("WhatsApp", "https://web.whatsapp.com", "whatsapp.com"),
    Shortcut("Telegram", "https://web.telegram.org", "telegram.org"),
    Shortcut("GitHub", "https://github.com", "github.com"),
    Shortcut("ChatGPT", "https://chatgpt.com", "chatgpt.com"),
    Shortcut("Daraz", "https://www.daraz.com.bd", "daraz.com.bd"),
    Shortcut("Prothom Alo", "https://www.prothomalo.com", "prothomalo.com")
)

// Stored as "title<TAB>url<TAB>domain" per line. null means "never edited" -> defaults.
fun decodeShortcuts(raw: String?): List<Shortcut> {
    if (raw == null) return PopularSites
    return raw.lines().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size >= 2 && parts[1].isNotBlank()) {
            Shortcut(parts[0], parts[1], parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: UrlUtils.host(parts[1]))
        } else null
    }.distinctBy { it.url }.take(MAX_SHORTCUTS)
}

private fun siteKey(url: String): String = UrlUtils.host(url).removePrefix("m.").removePrefix("mobile.")

fun encodeShortcuts(items: List<Shortcut>): String =
    items.take(MAX_SHORTCUTS).joinToString("\n") {
        "${it.title.replace('\t', ' ').replace('\n', ' ')}\t${it.url}\t${it.domain}"
    }

@Composable
fun HomeScreen(
    prefs: Prefs,
    bookmarks: List<Bookmark>,
    history: List<HistoryItem>,
    onSearch: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenIncognito: (String) -> Unit,
    onOpenNewWindow: (String) -> Unit,
    onScan: () -> Unit,
    onSaveShortcuts: (List<Shortcut>) -> Unit,
    snapshotLayer: GraphicsLayer? = null,
    compact: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val accent = Color(prefs.accent.argb)
    val context = LocalContext.current

    val shortcuts = remember(prefs.shortcutsRaw) { decodeShortcuts(prefs.shortcutsRaw) }
    // -2 = closed, -1 = adding, >= 0 = editing that index
    var dialogIndex by remember { mutableIntStateOf(-2) }
    // index of the shortcut whose long-press menu is open (-1 = none)
    var menuIndex by remember { mutableIntStateOf(-1) }

    // Sites that already have a shortcut or bookmark tile are not repeated under "Continue browsing".
    val recent = remember(history, shortcuts, bookmarks, prefs.showPopular, prefs.showBookmarks) {
        val shown = buildSet {
            if (prefs.showPopular) shortcuts.forEach { add(siteKey(it.url)) }
            if (prefs.showBookmarks) bookmarks.take(8).forEach { add(siteKey(it.url)) }
        }
        history
            .filter { it.url.startsWith("http") }
            .distinctBy { siteKey(it.url) }
            .filter { siteKey(it.url) !in shown }
            .take(5)
    }

    // Sites opened most often (needs at least 2 visits). Sites that already have a shortcut tile are not repeated.
    val mostVisited = remember(history, shortcuts, prefs.showPopular) {
        val shortcutSites = if (prefs.showPopular) shortcuts.map { siteKey(it.url) }.toSet() else emptySet()
        history
            .filter { it.url.startsWith("http") }
            .groupBy { siteKey(it.url) }
            .filter { (site, visits) -> visits.size >= 2 && site !in shortcutSites }
            .entries
            .sortedByDescending { it.value.size }
            .take(8)
            .map { (site, visits) ->
                val latest = visits.first() // history is newest first
                val root = runCatching {
                    val u = android.net.Uri.parse(latest.url)
                    "${u.scheme}://${u.authority}"
                }.getOrDefault(latest.url)
                val parts = site.split('.')
                val label = (if (parts.size >= 2) parts[parts.size - 2] else site).replaceFirstChar { it.uppercase() }
                MostVisitedSite(label = label, domain = site, url = root)
            }
    }

    var weather by remember { mutableStateOf(WeatherApi.cached()) }
    LaunchedEffect(prefs.showGreeting) {
        if (prefs.showGreeting) weather = WeatherApi.fetch()
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) {
            onOpen(UrlUtils.resolve(text, prefs.engine))
        }
    }
    val startVoice = {
        runCatching {
            voiceLauncher.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search")
            )
        }.onFailure {
            Toast.makeText(context, "Voice search isn't available on this device", Toast.LENGTH_SHORT).show()
        }
        Unit
    }
    Box(Modifier.fillMaxSize()) {
    val pageBackground = colors.background
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (snapshotLayer == null) Modifier
                else Modifier.drawWithContent {
                    // the tab list shows this picture as the home tab's preview
                    snapshotLayer.record {
                        drawRect(pageBackground)
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(snapshotLayer)
                }
            )
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ----- header, search, bookmarks (padded) -----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(if (compact) 10.dp else 24.dp))
            SoraBrand(accent = accent, logoSize = if (compact) 34.dp else 52.dp)
            if (prefs.showGreeting) {
                Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
                val name = prefs.userName
                Text(
                    text = if (name.isBlank()) greeting() else "${greeting()}, $name",
                    color = colors.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
                InfoLine(date = dateLabel(), temp = weather, accent = accent)
            }
            Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
            SearchPill(accent = accent, onClick = onSearch, onVoice = startVoice, onScan = onScan)

            if (prefs.showBookmarks && bookmarks.isNotEmpty()) {
                Spacer(Modifier.height(if (compact) 16.dp else 32.dp))
                SectionTitle("Bookmarks")
                StaticShortcutGrid(
                    items = bookmarks.take(8).map { Shortcut(it.title.ifBlank { UrlUtils.host(it.url) }, it.url) },
                    onOpen = onOpen
                )
            }
            if (prefs.showPopular) {
                Spacer(Modifier.height(if (compact) 16.dp else 32.dp))
                SectionTitle("Shortcuts")
            }
        }

        // ----- shortcuts: one row, swipe left/right (full width) -----
        if (prefs.showPopular) {
            ShortcutRow(
                items = shortcuts,
                onOpen = onOpen,
                onMenu = { menuIndex = it },
                onAdd = {
                    if (shortcuts.size >= MAX_SHORTCUTS) {
                        Toast.makeText(context, "You can add up to $MAX_SHORTCUTS shortcuts", Toast.LENGTH_SHORT).show()
                    } else dialogIndex = -1
                },
                onReorder = { list -> onSaveShortcuts(list) }
            )
        }

        // ----- continue browsing -----
        if (prefs.showRecent && recent.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
                SectionTitle("Continue browsing")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                recent.forEach { item -> RecentCard(item) { onOpen(item.url) } }
            }
        }

        // ----- most visited -----
        if (prefs.showMostVisited && mostVisited.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
                SectionTitle("Most visited")
                mostVisited.chunked(4).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        rowItems.forEach { site ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                MostVisitedTile(site) { onOpen(site.url) }
                            }
                        }
                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }

    ShortcutMenuOverlay(
        shortcut = shortcuts.getOrNull(menuIndex),
        onDismiss = { menuIndex = -1 },
        onNewTab = { shortcuts.getOrNull(menuIndex)?.let { onOpenNewTab(it.url) }; menuIndex = -1 },
        onIncognito = { shortcuts.getOrNull(menuIndex)?.let { onOpenIncognito(it.url) }; menuIndex = -1 },
        onWindow = { shortcuts.getOrNull(menuIndex)?.let { onOpenNewWindow(it.url) }; menuIndex = -1 },
        onEdit = { val i = menuIndex; menuIndex = -1; dialogIndex = i },
        onRemove = {
            val i = menuIndex
            menuIndex = -1
            if (i in shortcuts.indices) onSaveShortcuts(shortcuts.filterIndexed { index, _ -> index != i })
        }
    )
    }

    if (dialogIndex != -2) {
        ShortcutDialog(
            initial = shortcuts.getOrNull(dialogIndex),
            count = if (dialogIndex in shortcuts.indices) dialogIndex + 1 else shortcuts.size + 1,
            others = shortcuts.filterIndexed { i, _ -> i != dialogIndex },
            onDismiss = { dialogIndex = -2 },
            onSave = { saved ->
                val list = shortcuts.toMutableList()
                if (dialogIndex in list.indices) list[dialogIndex] = saved else list.add(saved)
                onSaveShortcuts(list)
                dialogIndex = -2
            }
        )
    }
}

// ---------- header pieces ----------

@Composable
private fun InfoLine(date: String, temp: String?, accent: Color) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = date, color = muted, fontSize = 13.sp)
        if (temp != null) {
            Box(
                modifier = Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Icon(
                imageVector = MenuIcons.Sun,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(text = temp, color = muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SearchPill(accent: Color, onClick: () -> Unit, onVoice: () -> Unit, onScan: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Search or type URL",
            modifier = Modifier.weight(1f),
            color = colors.onSurfaceVariant,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        PillButton(onVoice) { MicIcon(colors.onSurface, Modifier.size(18.dp)) }
        PillButton(onScan) { ScanIcon(colors.onSurface, accent, Modifier.size(18.dp)) }
        // search button: no filled circle, just the icon (same colour as mic)
        PillButton(onClick) {
            Icon(MenuIcons.Find, "Search", Modifier.size(19.dp), tint = colors.onSurface)
        }
    }
}

@Composable
private fun PillButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )
}

// ---------- shortcuts ----------

@Composable
private fun StaticShortcutGrid(items: List<Shortcut>, onOpen: (String) -> Unit) {
    items.chunked(4).forEach { row ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { item ->
                ShortcutTile(item, Modifier.weight(1f), onClick = { onOpen(item.url) })
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private data class ShortcutSlot(val id: Long, val item: Shortcut)

/** Stable ids (same shortcut keeps the same id after a save) so tiles are never recreated mid-drag. */
private fun buildSlots(items: List<Shortcut>): List<ShortcutSlot> {
    val seen = HashMap<Shortcut, Int>()
    return items.map { shortcut ->
        val n = (seen[shortcut] ?: 0) + 1
        seen[shortcut] = n
        ShortcutSlot(shortcut.hashCode().toLong() * 31L + n, shortcut)
    }
}

@Composable
private fun ShortcutRow(
    items: List<Shortcut>,
    onOpen: (String) -> Unit,
    onMenu: (Int) -> Unit,
    onAdd: () -> Unit,
    onReorder: (List<Shortcut>) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val slotPx = with(density) { 72.dp.toPx() }       // 60dp tile + 12dp gap
    val padPx = with(density) { 24.dp.toPx() }
    val halfTilePx = with(density) { 30.dp.toPx() }
    val edgePx = with(density) { 48.dp.toPx() }
    val currentItems by rememberUpdatedState(items)

    // stable working copy: reordered live while dragging, saved once on drop
    val slots = remember { mutableStateListOf<ShortcutSlot>().apply { addAll(buildSlots(items)) } }
    var dragId by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var dragGen by remember { mutableIntStateOf(0) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var viewportPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(items) {
        if (dragId == Long.MIN_VALUE && slots.map { it.item } != items) {
            slots.clear()
            slots.addAll(buildSlots(items))
        }
    }

    fun settle() {
        var idx = slots.indexOfFirst { it.id == dragId }
        if (idx < 0) return
        while (dragOffset > slotPx / 2 && idx < slots.lastIndex) {
            slots.add(idx + 1, slots.removeAt(idx)); idx++; dragOffset -= slotPx
        }
        while (dragOffset < -slotPx / 2 && idx > 0) {
            slots.add(idx - 1, slots.removeAt(idx)); idx--; dragOffset += slotPx
        }
    }

    // auto-scroll the row when the dragged tile reaches the left / right edge
    LaunchedEffect(dragId) {
        if (dragId == Long.MIN_VALUE) return@LaunchedEffect
        while (true) {
            val idx = slots.indexOfFirst { it.id == dragId }
            if (idx < 0) break
            val center = padPx + idx * slotPx + halfTilePx + dragOffset - scroll.value
            val step = when {
                center < edgePx -> -14f
                center > viewportPx - edgePx -> 14f
                else -> 0f
            }
            if (step != 0f && viewportPx > 0) {
                val consumed = scroll.scrollBy(step)
                dragOffset += consumed
                settle()
            }
            delay(16)
        }
    }

    val contentWidth = 72.dp * (slots.size + 1) + 36.dp
    val moveSpec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { viewportPx = it.width }
            .horizontalScroll(scroll)
    ) {
        Box(Modifier.width(contentWidth)) {
            slots.forEachIndexed { index, slot ->
                key(slot.id) {
                    val current by rememberUpdatedState(slot)
                    val isDragging = dragId == slot.id
                    val target = padPx + index * slotPx
                    val animX by animateFloatAsState(target, moveSpec, label = "tileX")
                    var pressed by remember { mutableStateOf(false) }
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                        label = "shortcutPress"
                    )
                    Box(
                        Modifier
                            .width(60.dp)
                            .zIndex(if (isDragging) 1f else 0f)
                            .offset { IntOffset((if (isDragging) target + dragOffset else animX).roundToInt(), 0) }
                            .graphicsLayer {
                                val scale = if (isDragging) 1.1f else pressScale
                                scaleX = scale
                                scaleY = scale
                                alpha = if (isDragging) 0.94f else 1f
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        pressed = true
                                        tryAwaitRelease()
                                        pressed = false
                                    },
                                    onLongPress = { /* handled by the drag detector below */ },
                                    onTap = { onOpen(current.item.url) }
                                )
                            }
                            .pointerInput(Unit) {
                                var moved = false
                                var travelled = 0f
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        moved = false
                                        travelled = 0f
                                        dragGen++
                                        dragId = current.id
                                        dragOffset = 0f
                                        onMenu(slots.indexOfFirst { it.id == current.id })   // menu shows on plain long-press
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        travelled += kotlin.math.abs(amount.x) + kotlin.math.abs(amount.y)
                                        if (!moved && travelled > viewConfiguration.touchSlop) {
                                            moved = true
                                            onMenu(-1)               // finger is dragging: hide the menu
                                        }
                                        if (moved) {
                                            dragOffset += amount.x
                                            settle()
                                        }
                                    },
                                    onDragEnd = {
                                        val didMove = moved
                                        moved = false
                                        val gen = dragGen
                                        if (didMove) {
                                            val reordered = slots.map { it.item }
                                            if (reordered != currentItems) onReorder(reordered)
                                        }
                                        scope.launch {
                                            Animatable(dragOffset).animateTo(0f, moveSpec) { dragOffset = value }
                                            if (dragGen == gen) dragId = Long.MIN_VALUE
                                        }
                                    },
                                    onDragCancel = {
                                        moved = false
                                        val gen = dragGen
                                        scope.launch {
                                            Animatable(dragOffset).animateTo(0f, moveSpec) { dragOffset = value }
                                            if (dragGen == gen) dragId = Long.MIN_VALUE
                                        }
                                    }
                                )
                            }
                    ) {
                        ShortcutTileBody(slot.item)
                    }
                }
            }
            val addX by animateFloatAsState(padPx + slots.size * slotPx, moveSpec, label = "addX")
            Box(Modifier.offset { IntOffset(addX.roundToInt(), 0) }) {
                AddTile(Modifier.width(60.dp), onAdd)
            }
        }
    }
}

/**
 * Long-press menu (design A) as an in-window overlay, centered on screen.
 * No Popup window = no popup-creation lag; opens with a light fade + scale.
 */
@Composable
private fun ShortcutMenuOverlay(
    shortcut: Shortcut?,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onIncognito: () -> Unit,
    onWindow: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var last by remember { mutableStateOf<Shortcut?>(null) }
    LaunchedEffect(shortcut) { if (shortcut != null) last = shortcut }
    val visible = shortcut != null
    val progress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "menuIn"
    )
    val shown = shortcut ?: last
    if (shown == null || (!visible && progress.value <= 0.001f)) return

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(visible) {
                detectTapGestures { if (visible) onDismiss() }
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Color.Black.copy(alpha = 0.35f))
        )
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .width(288.dp)
                .graphicsLayer {
                    val scale = 0.92f + 0.08f * progress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = progress.value
                }
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(0.5.dp, colors.outline),
            shadowElevation = 12.dp
        ) {
            Column(Modifier.padding(6.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FaviconTile(title = shown.title, domain = shown.domain, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(shown.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(shown.domain, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.outline)
                MenuItemRow(MenuIcons.Plus, "Open in new tab", colors.onSurface, colors.onSurface, onNewTab)
                MenuItemRow(MenuIcons.Incognito, "Open in Incognito tab", colors.onSurface, colors.onSurface, onIncognito)
                MenuItemRow(MenuIcons.Split, "Open in new window", colors.onSurface, colors.onSurface, onWindow)
                SoraMenuDivider()
                MenuItemRow(MenuIcons.Edit, "Edit shortcut", colors.onSurface, colors.onSurface, onEdit)
                MenuItemRow(MenuIcons.Trash, "Remove", colors.error, colors.error, onRemove)
            }
        }
    }
}

@Composable
private fun MenuItemRow(icon: ImageVector, label: String, iconTint: Color, textColor: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) textColor.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = iconTint)
        Spacer(Modifier.width(14.dp))
        Text(label, color = textColor, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ShortcutTile(item: Shortcut, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.tapScale(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ShortcutTileContent(item)
    }
}

@Composable
private fun ShortcutTileBody(item: Shortcut) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ShortcutTileContent(item)
    }
}

@Composable
private fun ShortcutTileContent(item: Shortcut) {
    FaviconTile(title = item.title, domain = item.domain, size = 52.dp)
    Spacer(Modifier.height(6.dp))
    Text(
        text = item.title,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun AddTile(modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.tapScale(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceVariant)
                .border(1.dp, colors.outline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(MenuIcons.Plus, "Add shortcut", Modifier.size(24.dp), tint = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Text("Add", color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
    }
}

/**
 * Add / Edit shortcut - one small card (24dp), fill-style fields, favicon preview
 * lives inside the Name field and follows the URL while typing.
 * [count] is shown beside the title as "count/MAX_SHORTCUTS".
 */
@Composable
private fun ShortcutDialog(
    initial: Shortcut?,
    count: Int,
    others: List<Shortcut>,
    onDismiss: () -> Unit,
    onSave: (Shortcut) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }

    val raw = url.trim()
    val full = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
    val host = if (raw.isBlank()) "" else UrlUtils.host(full)
    val domain = when {
        initial != null && full == initial.url -> initial.domain
        '.' in host -> host
        else -> ""
    }
    // the same site can't be added twice (scheme, www and a trailing slash don't count)
    val key = shortcutKey(full)
    val duplicate = raw.isNotBlank() && others.any { shortcutKey(it.url) == key }
    val canSave = raw.isNotBlank() && !duplicate

    // debounce so the favicon is not requested on every keystroke
    var shownDomain by remember { mutableStateOf(domain) }
    LaunchedEffect(domain) {
        if (domain != shownDomain) {
            if (domain.isNotEmpty()) delay(450)
            shownDomain = domain
        }
    }

    fun save() {
        if (!canSave) return
        onSave(Shortcut(title.trim().ifBlank { host }, full, domain.ifBlank { host }))
    }

    val fieldShape = RoundedCornerShape(16.dp)
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = colors.surfaceVariant,
        unfocusedContainerColor = colors.surfaceVariant,
        disabledContainerColor = colors.surfaceVariant,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        focusedTextColor = colors.onSurface,
        unfocusedTextColor = colors.onSurface,
        cursorColor = colors.onSurface,
        focusedPlaceholderColor = colors.onSurfaceVariant,
        unfocusedPlaceholderColor = colors.onSurfaceVariant
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant, cardShape)
                .padding(20.dp)
        ) {
            // title + count
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (initial == null) "Add shortcut" else "Edit shortcut",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$count/$MAX_SHORTCUTS",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(16.dp))

            // name - favicon preview sits on the left
            TextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Name") },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                leadingIcon = {
                    if (shownDomain.isNotEmpty()) {
                        FaviconTile(title = title.ifBlank { host }, domain = shownDomain, size = 28.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                MenuIcons.Globe,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            Spacer(Modifier.height(10.dp))

            // url - small Paste button inside the field
            TextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("URL") },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                trailingIcon = {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clickable {
                                clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { url = it }
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        Text("Paste", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() })
            )
            if (duplicate) {
                Text(
                    text = "This shortcut is already added",
                    color = colors.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp)
                )
            }
            Spacer(Modifier.height(20.dp))

            // actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = colors.onSurfaceVariant, fontSize = 15.sp)
                }
                TextButton(onClick = ::save, enabled = canSave) {
                    Text(
                        "Save",
                        color = colors.onSurface.copy(alpha = if (canSave) 1f else 0.35f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun shortcutKey(url: String): String {
    val host = UrlUtils.host(url).lowercase()
    val path = runCatching { android.net.Uri.parse(url).path.orEmpty() }.getOrDefault("").trimEnd('/').lowercase()
    return host + path
}

// ---------- recent ----------

@Composable
private fun RecentCard(item: HistoryItem, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val host = UrlUtils.host(item.url)
    val title = item.title.takeIf { it.isNotBlank() && it != item.url } ?: host
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .width(150.dp)
            .tapScale(onClick = onClick)
            .clip(shape)
            .background(colors.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, colors.outlineVariant, shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FaviconTile(title = title, domain = host, size = 30.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = host,
                color = colors.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------- most visited ----------

private class MostVisitedSite(val label: String, val domain: String, val url: String)

@Composable
private fun MostVisitedTile(site: MostVisitedSite, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(72.dp)
            .tapScale(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FaviconTile(title = site.label, domain = site.domain, size = 48.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = site.label,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

// ---------- shared ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.tapScale(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "tapScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
}

private fun greeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour in 5..11 -> "Good morning"
        hour in 12..16 -> "Good afternoon"
        hour in 17..20 -> "Good evening"
        else -> "Good night"
    }
}

private fun dateLabel(): String = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
