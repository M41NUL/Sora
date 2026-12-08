// File: BrowserScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Root browser screen - content, bottom bar, overlays

package com.sora.browser.ui

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.sora.browser.ui.theme.SoraTheme
import androidx.compose.ui.viewinterop.AndroidView
import com.sora.browser.browser.BrowserTab
import com.sora.browser.browser.TabManager
import com.sora.browser.data.Repository
import com.sora.browser.data.SettingsStore
import com.sora.browser.data.Suggestion
import com.sora.browser.util.DownloadEngine
import com.sora.browser.util.Downloads
import com.sora.browser.util.OnlineSuggestion
import com.sora.browser.util.PinShortcut
import com.sora.browser.util.SuggestApi
import com.sora.browser.util.UrlUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class Overlay { NONE, TABS, LIBRARY, DOWNLOADS, SETTINGS, SCAN }

private enum class MenuDialog { NONE, DELETE, SHORTCUT }

/** Split screen: two tabs share the screen, half and half. [focusTop] tells which one the bars control. */
private data class SplitState(val top: Long, val bottom: Long, val focusTop: Boolean)

/** Incognito tabs use a dark look (bars, status icons) like Chrome. */
@Composable
fun BrowserScreen(tabs: TabManager, repo: Repository, settings: SettingsStore) {
    val incognito = tabs.current?.incognito == true
    val systemDark = isSystemInDarkTheme()
    val activity = LocalContext.current as? Activity
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !(incognito || systemDark)
            isAppearanceLightNavigationBars = !(incognito || systemDark)
        }
    }
    SoraTheme(forceDark = incognito) {
        BrowserScreenBody(tabs, repo, settings)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserScreenBody(tabs: TabManager, repo: Repository, settings: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val prefs = tabs.prefs
    val accent = Color(prefs.accent.argb)
    val tab = tabs.current
    val bookmarks by repo.bookmarks.collectAsState(initial = emptyList())
    val history by repo.history.collectAsState(initial = emptyList())

    val homeLayer = rememberGraphicsLayer()
    val spareLayer = rememberGraphicsLayer()
    var split by remember { mutableStateOf<SplitState?>(null) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var siteInfo by remember { mutableStateOf(false) }
    var libraryPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(MenuDialog.NONE) }
    var finding by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findIndex by remember { mutableIntStateOf(0) }
    var findTotal by remember { mutableIntStateOf(0) }
    var field by remember { mutableStateOf(TextFieldValue("")) }
    var localSuggestions by remember { mutableStateOf(emptyList<Suggestion>()) }
    var onlineSuggestions by remember { mutableStateOf(emptyList<OnlineSuggestion>()) }

    val url = tab?.url.orEmpty()

    // Keyboard open for a web-page field (not the address bar / find bar): hide the bars.
    val imeVisible = WindowInsets.isImeVisible
    val hideBars = imeVisible && !editing && !finding
    val bookmarked by remember(url) { repo.isBookmarked(url) }.collectAsState(initial = false)

    LaunchedEffect(prefs, dark) { tabs.applyPrefs(dark) }

    LaunchedEffect(field.text, editing, prefs.engine) {
        val query = field.text.trim()
        if (!editing || query.isEmpty() || tab?.incognito == true) {
            localSuggestions = emptyList()
            onlineSuggestions = emptyList()
            return@LaunchedEffect
        }
        localSuggestions = repo.suggest(query)
        if (query.startsWith("http")) {
            onlineSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(150)
        onlineSuggestions = SuggestApi.fetch(query, prefs.engine)
    }

    /** Takes the preview picture of the current tab (the real home page for a home tab). */
    suspend fun snapshotCurrent() {
        val t = tabs.current ?: return
        if (t.isHome) runCatching { t.thumbnail = homeLayer.toImageBitmap() } else tabs.capture(t)
    }

    fun startEdit(target: BrowserTab? = tab) {
        val current = target?.url.orEmpty()
        field = TextFieldValue(current, TextRange(0, current.length))
        editing = true
    }

    fun submit(text: String) {
        val target = tab ?: return
        val resolved = UrlUtils.resolve(text, prefs.engine)
        editing = false
        if (resolved.isNotEmpty()) tabs.load(target, resolved)
    }

    fun openUrl(address: String) {
        overlay = Overlay.NONE
        val target = tab ?: return
        tabs.load(target, address)
    }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun closeFind() {
        tab?.webView?.clearMatches()
        finding = false
        findQuery = ""
        findIndex = 0
        findTotal = 0
    }

    // A different tab (or the home page) ends the search.
    LaunchedEffect(tab?.id, tab?.isHome) { if (finding) closeFind() }

    LaunchedEffect(findQuery, finding) {
        val web = tab?.webView ?: return@LaunchedEffect
        if (!finding) return@LaunchedEffect
        web.setFindListener { active, total, _ ->
            findIndex = active
            findTotal = total
        }
        if (findQuery.isEmpty()) {
            web.clearMatches()
            findIndex = 0
            findTotal = 0
        } else {
            web.findAllAsync(findQuery)
        }
    }

    // Split screen follows the selected tab: a tab picked from the tab list or opened in a new tab
    // replaces the focused half; closing one of the two ends the split.
    LaunchedEffect(tabs.currentId, tabs.tabs.size) {
        val s = split ?: return@LaunchedEffect
        val ids = tabs.tabs.map { it.id }
        if (s.top !in ids || s.bottom !in ids) {
            split = null
            return@LaunchedEffect
        }
        val cur = tabs.currentId
        split = when (cur) {
            s.top -> s.copy(focusTop = true)
            s.bottom -> s.copy(focusTop = false)
            else -> if (s.focusTop) s.copy(top = cur) else s.copy(bottom = cur)
        }
    }
    // Tapping the other half ends editing of the address bar.
    LaunchedEffect(tabs.currentId) { if (split != null) editing = false }

    // "Details" on the toast and taps on a download notification open the Downloads page
    LaunchedEffect(tabs.downloadsRequest) {
        if (tabs.downloadsRequest > 0) overlay = Overlay.DOWNLOADS
    }
    // shortcuts on the offline page open Bookmarks / History
    LaunchedEffect(tabs.libraryRequest) {
        if (tabs.libraryRequest > 0) {
            libraryPage = tabs.libraryRequestPage
            overlay = Overlay.LIBRARY
        }
    }

    BackHandler {
        when {
            tabs.customView != null -> tabs.hideCustomView()
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            finding -> closeFind()
            editing -> editing = false
            tab == null -> Unit
            !tab.isHome && tab.canGoBack -> tab.webView?.goBack()
            split != null && tab.isHome -> split = null
            tab.incognito -> tabs.closeTab(tab.id)
            !tab.isHome -> tabs.goHome(tab)
            tabs.tabs.size > 1 -> tabs.closeTab(tab.id)
            else -> (context as? Activity)?.finish()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            @Composable
            fun Pane(t: BrowserTab, focused: Boolean, layer: GraphicsLayer, inSplit: Boolean, modifier: Modifier) {
                Column(
                    modifier = modifier.then(
                        if (!inSplit) Modifier else Modifier.pointerInput(t.id) {
                            // a touch anywhere in this half makes it the active one (not consumed)
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.changes.any { it.pressed } && tabs.currentId != t.id) tabs.select(t.id)
                                }
                            }
                        }
                    )
                ) {
                    if (inSplit) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (focused) accent else Color.Transparent)
                        )
                    }
                    if ((focused && editing) || !t.isHome || t.incognito) {
                        AddressBar(
                            url = t.url,
                            isHome = t.isHome,
                            loading = t.progress in 1..99,
                            progress = t.progress,
                            accent = accent,
                            editing = focused && editing,
                            field = field,
                            onField = { field = it },
                            onStartEdit = {
                                if (!focused) tabs.select(t.id)
                                startEdit(t)
                            },
                            onSubmit = { submit(it) },
                            onSiteInfo = {
                                if (!focused) tabs.select(t.id)
                                siteInfo = true
                            },
                            onReloadOrStop = {
                                t.webView?.let { if (t.progress in 1..99) it.stopLoading() else it.reload() }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (t.isHome && t.incognito) {
                            IncognitoScreen()
                        } else if (t.isHome) {
                            HomeScreen(
                                prefs = prefs,
                                bookmarks = bookmarks,
                                history = history,
                                onSearch = {
                                    if (!focused) tabs.select(t.id)
                                    startEdit(t)
                                },
                                onOpen = { tabs.load(t, it) },
                                onOpenNewTab = { url -> scope.launch { snapshotCurrent(); tabs.load(tabs.newTab(), url) } },
                                onOpenIncognito = { url -> scope.launch { snapshotCurrent(); tabs.load(tabs.newTab(incognito = true), url) } },
                                onOpenNewWindow = { url ->
                                    // split screen: the site on top, this home page below
                                    scope.launch {
                                        snapshotCurrent()
                                        val top = tabs.newTab(select = false)
                                        tabs.load(top, url)
                                        tabs.select(t.id)
                                        split = SplitState(top = top.id, bottom = t.id, focusTop = false)
                                    }
                                },
                                onScan = {
                                    if (!focused) tabs.select(t.id)
                                    overlay = Overlay.SCAN
                                },
                                onSaveShortcuts = { list ->
                                    scope.launch { settings.setShortcuts(encodeShortcuts(list)) }
                                },
                                snapshotLayer = layer,
                                compact = inSplit
                            )
                        } else {
                            key(t.id) {
                                AndroidView(
                                    factory = {
                                        tabs.ensureWebView(t).also { web ->
                                            (web.parent as? ViewGroup)?.removeView(web)
                                            web.isFocusable = true
                                            web.isFocusableInTouchMode = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        if (focused && editing && t.incognito != true) {
                            SuggestionPanel(
                                query = field.text.trim(),
                                local = localSuggestions,
                                online = onlineSuggestions,
                                accent = accent,
                                repo = repo,
                                onPick = { submit(it) },
                                onFill = { text -> field = TextFieldValue(text, TextRange(text.length)) }
                            )
                        }
                    }
                }
            }

            val sp = split
            val topTab = sp?.let { s -> tabs.tabs.firstOrNull { it.id == s.top } }
            val bottomTab = sp?.let { s -> tabs.tabs.firstOrNull { it.id == s.bottom } }
            if (sp != null && topTab != null && bottomTab != null) {
                Pane(topTab, sp.focusTop, if (sp.focusTop) homeLayer else spareLayer, true, Modifier.weight(1f).fillMaxWidth())
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.outline)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 46.dp, height = 16.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface)
                                .clickable { split = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(MenuIcons.Close, "Close split screen", Modifier.size(11.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = colors.outline)
                }
                Pane(bottomTab, !sp.focusTop, if (sp.focusTop) spareLayer else homeLayer, true, Modifier.weight(1f).fillMaxWidth())
            } else if (tab != null) {
                Pane(tab, true, homeLayer, false, Modifier.weight(1f).fillMaxWidth())
            } else {
                Box(Modifier.weight(1f).fillMaxWidth())
            }

            if (!hideBars) Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding()
            ) {
                if (!editing && finding) {
                    FindBar(
                        query = findQuery,
                        onQuery = { findQuery = it },
                        index = findIndex,
                        total = findTotal,
                        onPrev = { tab?.webView?.findNext(false) },
                        onNext = { tab?.webView?.findNext(true) },
                        onClose = { closeFind() }
                    )
                } else if (!editing) {
                    NavBar(
                        canBack = tab?.isHome == false || tab?.incognito == true,
                        canForward = tab != null && !tab.isHome && tab.canGoForward,
                        tabCount = tabs.tabs.size,
                        accent = accent,
                        onBack = {
                            tab?.let {
                                when {
                                    !it.isHome && it.canGoBack -> it.webView?.goBack()
                                    it.incognito -> tabs.closeTab(it.id)
                                    else -> tabs.goHome(it)
                                }
                            }
                        },
                        onForward = { tab?.webView?.goForward() },
                        onHome = { tab?.let { if (!it.isHome) tabs.goHome(it) } },
                        onTabs = { overlay = if (overlay == Overlay.TABS) Overlay.NONE else Overlay.TABS },
                        onMenu = { menuOpen = true },
                        menu = {}
                    )
                }
            }
        }

        BrowserMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            isHome = tab?.isHome ?: true,
            bookmarked = bookmarked,
            desktop = tab?.desktop ?: false,
            incognito = tab?.incognito == true,
            onNewTab = { scope.launch { snapshotCurrent(); tabs.newTab() } },
            onNewIncognito = { scope.launch { snapshotCurrent(); tabs.newTab(incognito = true) } },
            onBookmark = {
                tab?.let { t -> scope.launch { repo.toggleBookmark(t.title, t.url) } }
            },
            onHistory = { libraryPage = 1; overlay = Overlay.LIBRARY },
            onDeleteData = { dialog = MenuDialog.DELETE },
            onSiteControls = { siteInfo = true },
            onDownloads = { overlay = Overlay.DOWNLOADS },
            onBookmarks = { libraryPage = 0; overlay = Overlay.LIBRARY },
            onShare = {
                tab?.let { t ->
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, t.url)
                        putExtra(Intent.EXTRA_SUBJECT, t.title)
                    }
                    context.startActivity(Intent.createChooser(send, null))
                }
            },
            onFind = { findQuery = ""; findIndex = 0; findTotal = 0; finding = true },
            onInstall = { dialog = MenuDialog.SHORTCUT },
            onDesktop = { tab?.let { tabs.toggleDesktop(it) } },
            onSettings = { overlay = Overlay.SETTINGS }
        )

        when (dialog) {
            MenuDialog.DELETE -> DeleteDataDialog(
                history = history,
                accent = accent,
                onDismiss = { dialog = MenuDialog.NONE },
                onConfirm = { since, deleteHistory, cookies, cache ->
                    dialog = MenuDialog.NONE
                    if (deleteHistory) scope.launch {
                        if (since == 0L) repo.clearHistory() else repo.clearHistorySince(since)
                    }
                    if (cookies) tabs.clearSiteData()
                    if (cache) tabs.clearCache()
                    toast("Browsing data deleted")
                }
            )
            MenuDialog.SHORTCUT -> tab?.let { t ->
                AddShortcutDialog(
                    title = t.title.ifBlank { UrlUtils.host(t.url) },
                    url = t.url,
                    accent = accent,
                    onAdd = { name ->
                        dialog = MenuDialog.NONE
                        scope.launch {
                            if (!PinShortcut.request(context, name, t.url, accent.toArgb())) {
                                toast("This launcher can't add shortcuts")
                            }
                        }
                    },
                    onDismiss = { dialog = MenuDialog.NONE }
                )
            }
            MenuDialog.NONE -> Unit
        }

        if (!prefs.nameAsked) {
            NameDialog(
                initial = "",
                hint = "Shown in the greeting on your home page. You can change it later in Settings.",
                dismissLabel = "Skip",
                onSave = { scope.launch { settings.setUserName(it) } },
                onDismiss = { scope.launch { settings.setNameAsked() } }
            )
        }

        LaunchedEffect(tab?.id, url) { siteInfo = false }
        SiteInfoSheet(
            visible = siteInfo && tab?.isHome == false,
            url = url,
            title = tab?.title.orEmpty(),
            incognito = tab?.incognito == true,
            history = history,
            certificate = tab?.webView?.certificate,
            accent = accent,
            onClearData = {
                siteInfo = false
                tabs.clearSiteDataFor(url)
                toast("Site data cleared")
            },
            onDeleteHistory = { id -> scope.launch { repo.deleteHistory(id) } },
            onOpen = { target ->
                siteInfo = false
                tab?.let { tabs.load(it, target) }
            },
            onDismiss = { siteInfo = false }
        )
        TabSheet(
            visible = overlay == Overlay.TABS,
            tabs = tabs,
            accent = accent,
            onDismiss = { overlay = Overlay.NONE },
            splitTop = split?.top,
            splitBottom = split?.bottom
        )
        OverlayHost(visible = overlay == Overlay.LIBRARY) {
            LibraryScreen(
                repo = repo,
                onOpen = { openUrl(it) },
                onClose = { overlay = Overlay.NONE },
                initialPage = libraryPage,
                accent = accent
            )
        }
        OverlayHost(visible = overlay == Overlay.DOWNLOADS) {
            DownloadsScreen(accent = accent, onClose = { overlay = Overlay.NONE })
        }
        OverlayHost(visible = overlay == Overlay.SCAN) {
            ScanScreen(
                accent = accent,
                onOpen = { text ->
                    overlay = Overlay.NONE
                    val target = UrlUtils.resolve(text, prefs.engine)
                    tab?.let { if (target.isNotEmpty()) tabs.load(it, target) }
                },
                onOpenInNewTab = { text ->
                    overlay = Overlay.NONE
                    val target = UrlUtils.resolve(text, prefs.engine)
                    if (target.isNotEmpty()) tabs.load(tabs.newTab(), target)
                },
                onClose = { overlay = Overlay.NONE }
            )
        }
        OverlayHost(visible = overlay == Overlay.SETTINGS) {
            SettingsScreen(
                prefs = prefs,
                settings = settings,
                repo = repo,
                tabs = tabs,
                onClose = { overlay = Overlay.NONE }
            )
        }

        tabs.linkMenu?.let { target ->
            LinkMenuDialog(
                target = target,
                onOpenTab = {
                    tabs.linkMenu = null
                    scope.launch { snapshotCurrent(); tabs.load(tabs.newTab(), target.url) }
                },
                onCopy = {
                    tabs.linkMenu = null
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("link", target.url))
                    android.widget.Toast.makeText(context, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
                },
                onDownload = {
                    tabs.linkMenu = null
                    tabs.downloadLink(target.url)
                },
                onDismiss = { tabs.linkMenu = null }
            )
        }

        DownloadToast(
            notice = tabs.downloadNotice,
            accent = accent,
            onDetails = {
                tabs.dismissDownloadNotice()
                menuOpen = false
                overlay = Overlay.DOWNLOADS
            },
            onInstall = { id ->
                tabs.dismissDownloadNotice()
                DownloadEngine.get(id)?.let {
                    if (!Downloads.open(context, it)) {
                        android.widget.Toast.makeText(context, "Can't open this file", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { id -> tabs.dismissDownloadNotice(id) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp)
        )

        tabs.customView?.let { video ->
            AndroidView(
                factory = {
                    (video.parent as? ViewGroup)?.removeView(video)
                    video
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }
    }
}

@Composable
private fun OverlayHost(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 14 },
        exit = fadeOut()
    ) {
        content()
    }
}
