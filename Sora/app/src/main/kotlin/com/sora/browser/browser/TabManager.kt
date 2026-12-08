// File: TabManager.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Tab lifecycle, WebView creation, downloads, popups, fullscreen video

package com.sora.browser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.sora.browser.data.Prefs
import com.sora.browser.data.Repository
import com.sora.browser.util.DownloadEngine
import com.sora.browser.util.APP_SCHEME
import com.sora.browser.util.ERROR_TITLE
import com.sora.browser.util.isOfflineError
import com.sora.browser.util.UrlUtils
import com.sora.browser.util.errorPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A group that was closed; kept in memory so it can be reopened from the Groups page. */
class ClosedGroup(val id: Long, val name: String, val colorIdx: Int, val pages: List<Pair<String, String>>)

/** A download that just started - the UI shows a small toast for it. */
class DownloadNotice(
    val id: Long,
    val name: String,
    val complete: Boolean = false,
    /** Id of the download in DownloadEngine (for the Install button). */
    val downloadId: Long = -1L,
    val apk: Boolean = false
)

/** A link or image the user long-pressed on a page. */
class LinkTarget(val url: String, val image: Boolean)

private const val INCOGNITO_PROFILE = "sora_incognito"

class TabManager(
    private val context: Context,
    private val repo: Repository,
    private val scope: CoroutineScope
) {
    val tabs = mutableStateListOf<BrowserTab>()
    val groupNames = mutableStateMapOf<Long, String>()
    val groupColors = mutableStateMapOf<Long, Int>()
    val closedGroups = mutableStateListOf<ClosedGroup>()

    /** Recently closed pages (title to url), newest first. Shown in "Recent tabs". */
    val closedTabs = mutableStateListOf<Pair<String, String>>()

    var currentId by mutableLongStateOf(-1L)
        private set

    var customView by mutableStateOf<View?>(null)
        private set

    /** Latest started download; null once its toast is gone. */
    var downloadNotice by mutableStateOf<DownloadNotice?>(null)
        private set

    private var noticeCounter = 0L

    /** Long-pressed link / image; the UI shows the link menu while this is set. */
    var linkMenu by mutableStateOf<LinkTarget?>(null)

    /** Downloads [url] (used by "Download link" in the link menu). */
    fun downloadLink(url: String) {
        val name = URLUtil.guessFileName(url, null, null)
        val cookie = CookieManager.getInstance().getCookie(url).orEmpty()
        beginDownload(url, defaultUa, cookie, "", name)
    }

    private fun beginDownload(url: String, userAgent: String, cookie: String, mime: String, name: String) {
        val item = runCatching { DownloadEngine.start(context, url, userAgent, cookie, mime, name) }.getOrNull()
        if (item != null) {
            askNotifications?.invoke()
            downloadNotice = DownloadNotice(++noticeCounter, item.name, downloadId = item.id, apk = item.kind == com.sora.browser.util.DownloadKind.APK)
        } else {
            Toast.makeText(context, "Download failed", Toast.LENGTH_SHORT).show()
        }
    }

    /** Set by the activity: asks for the notification permission (Android 13+). */
    var askNotifications: (() -> Unit)? = null

    /** Bumped when a notification asks to open the Downloads page. */
    var downloadsRequest by mutableIntStateOf(0)
        private set

    fun showDownloads() {
        downloadsRequest++
    }

    /** Bumped when the offline page asks for Bookmarks (page 0) or History (page 1). */
    var libraryRequest by mutableIntStateOf(0)
        private set
    var libraryRequestPage by mutableIntStateOf(0)
        private set

    fun showLibrary(page: Int) {
        libraryRequestPage = page
        libraryRequest++
    }

    /** Hides the toast. Pass the [id] so an old toast can't hide a newer one. */
    fun dismissDownloadNotice(id: Long? = null) {
        if (id == null || downloadNotice?.id == id) downloadNotice = null
    }

    var prefs by mutableStateOf(Prefs())

    var fileChooser: ((ValueCallback<Array<Uri>>, Intent) -> Unit)? = null

    private var customCallback: WebChromeClient.CustomViewCallback? = null
    private var counter = 0L
    private var lastDark = false
    private val defaultUa: String by lazy { WebSettings.getDefaultUserAgent(context) }

    val current: BrowserTab? get() = tabs.firstOrNull { it.id == currentId }

    init {
        // in-app toast when a download finishes
        scope.launch {
            DownloadEngine.completed.collect { downloadNotice = DownloadNotice(++noticeCounter, it.name, complete = true, downloadId = it.id, apk = it.kind == com.sora.browser.util.DownloadKind.APK) }
        }
        // A killed process may have left an old Incognito profile behind - remove it.
        wipeIncognitoData()
    }

    fun newTab(url: String = "", select: Boolean = true, incognito: Boolean = false): BrowserTab {
        if (select) current?.let { capture(it) }
        val tab = BrowserTab(++counter, url, incognito)
        tabs.add(tab)
        if (select) currentId = tab.id
        return tab
    }

    private var lastGroupId = 0L

    /** Opens [url] in a new tab that shares a group with earlier "open in group" tabs. */
    fun openInGroup(url: String): BrowserTab {
        val gid = if (lastGroupId != 0L && tabs.any { it.groupId == lastGroupId }) lastGroupId else ++counter
        lastGroupId = gid
        val tab = newTab()
        tab.groupId = gid
        load(tab, url)
        return tab
    }

    // ---------- tab groups ----------

    fun groupName(gid: Long): String = groupNames[gid].orEmpty().ifBlank { "Group" }

    fun groupColor(gid: Long): Int = groupColors[gid] ?: (gid % 5L).toInt()

    fun tabsIn(gid: Long): List<BrowserTab> = tabs.filter { it.groupId == gid }

    fun createGroup(ids: List<Long>, name: String, colorIdx: Int): Long {
        val gid = ++counter
        groupNames[gid] = name.trim()
        groupColors[gid] = colorIdx
        tabs.filter { it.id in ids }.forEach { it.groupId = gid }
        gather(gid)
        return gid
    }

    /** Keeps every tab of [gid] next to the group's first tab. */
    private fun gather(gid: Long) {
        val members = tabs.filter { it.groupId == gid }
        if (members.size < 2) return
        val rest = members.drop(1)
        tabs.removeAll(rest)
        tabs.addAll(tabs.indexOf(members.first()) + 1, rest)
    }

    fun addToGroup(tabId: Long, gid: Long) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        tabs.remove(tab)
        tab.groupId = gid
        val last = tabs.indexOfLast { it.groupId == gid }
        tabs.add(if (last < 0) tabs.size else last + 1, tab)
    }

    fun removeFromGroup(tabId: Long) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        val gid = tab.groupId ?: return
        tabs.remove(tab)
        tab.groupId = null
        val last = tabs.indexOfLast { it.groupId == gid }
        tabs.add(if (last < 0) tabs.size else last + 1, tab)
    }

    fun renameGroup(gid: Long, name: String, colorIdx: Int) {
        groupNames[gid] = name.trim()
        groupColors[gid] = colorIdx
    }

    fun ungroup(gid: Long) {
        tabs.filter { it.groupId == gid }.forEach { it.groupId = null }
        groupNames.remove(gid)
        groupColors.remove(gid)
    }

    /** Closes the group's tabs for good. */
    fun deleteGroup(gid: Long) {
        tabsIn(gid).map { it.id }.forEach { closeTab(it) }
        groupNames.remove(gid)
        groupColors.remove(gid)
    }

    /** Closes the group's tabs but remembers the pages so the group can be reopened. */
    fun closeGroup(gid: Long) {
        val pages = tabsIn(gid)
            .filter { it.url.isNotEmpty() && !it.incognito }
            .map { it.title.ifBlank { UrlUtils.host(it.url) } to it.url }
        if (pages.isNotEmpty()) closedGroups.add(0, ClosedGroup(gid, groupName(gid), groupColor(gid), pages))
        deleteGroup(gid)
    }

    fun reopenGroup(group: ClosedGroup) {
        val ids = group.pages.map { newTab(it.second, select = false).id }
        createGroup(ids, group.name, group.colorIdx)
        closedGroups.remove(group)
    }

    fun deleteClosedGroup(group: ClosedGroup) {
        closedGroups.remove(group)
    }

    private fun blockOf(key: Long): List<BrowserTab> {
        val group = tabs.filter { it.groupId == key }
        return if (group.isNotEmpty()) group else tabs.filter { it.id == key }
    }

    /** Moves a tab (or a whole group) to the slot of [targetKey]. Keys are tab ids or group ids. */
    fun moveEntry(key: Long, targetKey: Long) {
        if (key == targetKey) return
        val moving = blockOf(key)
        val target = blockOf(targetKey)
        if (moving.isEmpty() || target.isEmpty()) return
        val forward = tabs.indexOf(moving.first()) < tabs.indexOf(target.first())
        tabs.removeAll(moving)
        val at = if (forward) tabs.indexOf(target.last()) + 1 else tabs.indexOf(target.first())
        tabs.addAll(at, moving)
    }

    fun closeAll() {
        tabs.forEach { it.destroy() }
        tabs.clear()
        groupNames.clear()
        groupColors.clear()
        wipeIncognitoData()
        newTab()
    }

    fun restore(urls: List<String>, selected: Int) {
        urls.forEach { newTab(it, select = false) }
        currentId = (tabs.getOrNull(selected) ?: tabs.first()).id
    }

    fun select(id: Long) {
        current?.let { capture(it) }
        currentId = id
    }

    fun closeTab(id: Long) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val removed = tabs.removeAt(index)
        if (!removed.incognito && removed.url.isNotEmpty()) {
            closedTabs.removeAll { it.second == removed.url }
            closedTabs.add(0, removed.title.ifBlank { UrlUtils.host(removed.url) } to removed.url)
            while (closedTabs.size > 15) closedTabs.removeAt(closedTabs.lastIndex)
        }
        if (removed.incognito) {
            removed.webView?.apply { clearCache(true); clearFormData(); clearHistory() }
        }
        removed.destroy()
        // Last Incognito tab closed: everything it stored is wiped (like Chrome).
        if (removed.incognito && tabs.none { it.incognito }) wipeIncognitoData()
        when {
            tabs.isEmpty() -> newTab()
            currentId == id -> currentId = tabs[minOf(index, tabs.lastIndex)].id
        }
    }

    val hasIncognito: Boolean get() = tabs.any { it.incognito }

    /**
     * Deletes cookies, storage and cache that Incognito tabs created.
     * Incognito tabs run in their own WebView profile, so normal tabs keep their logins.
     */
    private fun wipeIncognitoData() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
        scope.launch {
            repeat(3) {
                delay(250)
                if (hasIncognito) return@launch
                val done = runCatching {
                    ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE)
                }.isSuccess
                if (done) return@launch
            }
        }
    }

    fun load(tab: BrowserTab, url: String) {
        if (tab.isHome) tab.thumbnail = null
        tab.url = url
        val existing = tab.webView
        if (existing == null) ensureWebView(tab) else existing.loadUrl(url)
    }

    fun goHome(tab: BrowserTab) {
        tab.webView?.stopLoading()
        tab.url = ""
        tab.title = ""
        tab.thumbnail = null
        tab.progress = 0
        tab.canGoBack = false
        tab.canGoForward = false
    }

    fun toggleDesktop(tab: BrowserTab) {
        tab.desktop = !tab.desktop
        tab.webView?.let {
            applyUserAgent(it, tab.desktop)
            it.reload()
        }
    }

    fun ensureWebView(tab: BrowserTab): WebView =
        tab.webView ?: create(tab).also {
            tab.webView = it
            if (tab.url.isNotEmpty()) it.loadUrl(tab.url)
        }

    fun applyPrefs(dark: Boolean) {
        lastDark = dark
        tabs.forEach { tab -> tab.webView?.let { applyTo(it, dark) } }
    }

    fun clearCache() {
        tabs.forEach { it.webView?.clearCache(true) }
    }

    fun clearSiteData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    /** Removes cookies and storage of one site, then reloads its open tabs. */
    fun clearSiteDataFor(url: String) {
        val uri = Uri.parse(url)
        val host = uri.host ?: return
        val cookies = CookieManager.getInstance()
        cookies.getCookie(url)?.split(";")?.forEach { pair ->
            val name = pair.substringBefore("=").trim()
            if (name.isNotEmpty()) {
                cookies.setCookie(url, "$name=; Max-Age=0; Path=/")
                cookies.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=$host")
                cookies.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=.$host")
            }
        }
        cookies.flush()
        WebStorage.getInstance().deleteOrigin("${uri.scheme}://${uri.authority}")
        tabs.filter { runCatching { Uri.parse(it.url).host == host }.getOrDefault(false) }
            .forEach { it.webView?.reload() }
    }

    fun capture(tab: BrowserTab) {
        val web = tab.webView ?: return
        if (tab.isHome || web.width <= 0 || web.height <= 0) return
        runCatching {
            val bitmap = Bitmap.createBitmap(web.width / 2, web.height / 2, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(0.5f, 0.5f)
            web.draw(canvas)
            tab.thumbnail = bitmap.asImageBitmap()
        }
    }

    fun hideCustomView() {
        customView = null
        customCallback?.onCustomViewHidden()
        customCallback = null
    }

    fun pause() {
        current?.webView?.onPause()
    }

    fun resume() {
        current?.webView?.onResume()
    }

    fun destroyAll() {
        tabs.forEach { it.destroy() }
        tabs.clear()
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE)
            }
        }
    }

    private fun applyTo(web: WebView, dark: Boolean) {
        web.settings.javaScriptEnabled = prefs.javascript
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, !prefs.blockThirdPartyCookies)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(web.settings, prefs.darkPages && dark)
        }
    }

    private fun applyUserAgent(web: WebView, desktop: Boolean) {
        web.settings.userAgentString = if (desktop) {
            defaultUa
                .replace(Regex("\\(Linux; Android[^)]*\\)"), "(X11; Linux x86_64)")
                .replace(" Mobile", "")
        } else defaultUa
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(tab: BrowserTab): WebView {
        val web = WebView(context)
        if (tab.incognito && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            // Must be the first call on the WebView: separate cookies, storage and cache.
            runCatching { WebViewCompat.setProfile(web, INCOGNITO_PROFILE) }
        }
        web.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            setSupportMultipleWindows(true)
            if (tab.incognito) cacheMode = WebSettings.LOAD_NO_CACHE
        }
        CookieManager.getInstance().setAcceptCookie(true)
        applyUserAgent(web, tab.desktop)
        applyTo(web, lastDark)
        web.webViewClient = client(tab)
        web.webChromeClient = chrome(tab)
        web.setDownloadListener { url, userAgent, disposition, mime, _ ->
            val name = URLUtil.guessFileName(url, disposition, mime)
            val cookie = CookieManager.getInstance().getCookie(url).orEmpty()
            beginDownload(url, userAgent.orEmpty(), cookie, mime.orEmpty(), name)
        }
        web.setOnLongClickListener {
            val hit = web.hitTestResult
            val target = hit.extra.orEmpty()
            val isLink = hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            val isImage = hit.type == WebView.HitTestResult.IMAGE_TYPE
            if ((isLink || isImage) && (target.startsWith("http://", true) || target.startsWith("https://", true))) {
                linkMenu = LinkTarget(target, isImage)
                true
            } else {
                false
            }
        }
        return web
    }

    private fun client(tab: BrowserTab) = object : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            tab.progress = 5
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            if (url != null && url != "about:blank") tab.url = url
            tab.canGoBack = view.canGoBack()
            tab.canGoForward = view.canGoForward()
        }

        override fun onPageFinished(view: WebView, url: String?) {
            tab.progress = 100
            tab.title = view.title.orEmpty()
            tab.canGoBack = view.canGoBack()
            tab.canGoForward = view.canGoForward()
            val finished = url.orEmpty()
            val saveable = finished.startsWith("http") && view.title != ERROR_TITLE
            if (saveable && !tab.incognito && finished != tab.lastSaved) {
                tab.lastSaved = finished
                scope.launch { repo.addHistory(tab.title, finished) }
            }
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val scheme = uri.scheme?.lowercase()
            if (scheme == APP_SCHEME) {
                when (uri.host) {
                    "downloads" -> showDownloads()
                    "bookmarks" -> showLibrary(0)
                    "history" -> showLibrary(1)
                }
                return true
            }
            val web = scheme == "http" || scheme == "https" || scheme == "about" ||
                scheme == "data" || scheme == "blob"
            if (web) return false
            if (!request.hasGesture()) return true
            runCatching {
                val intent = if (scheme == "intent") {
                    Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                        addCategory(Intent.CATEGORY_BROWSABLE)
                        component = null
                        selector = null
                    }
                } else Intent(Intent.ACTION_VIEW, uri)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            return true
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            val failing = request.url.toString()
            view.loadDataWithBaseURL(
                failing,
                errorPage(failing, error.description.toString(), isOfflineError(error.errorCode)),
                "text/html",
                "utf-8",
                failing
            )
        }
    }

    private fun chrome(tab: BrowserTab) = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            tab.title = title.orEmpty()
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            customView = view
            customCallback = callback
        }

        override fun onHideCustomView() {
            hideCustomView()
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams
        ): Boolean {
            val handler = fileChooser ?: return false
            handler(filePathCallback, fileChooserParams.createIntent())
            return true
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message
        ): Boolean {
            if (!isUserGesture) return false
            val popup = newTab(incognito = tab.incognito)
            val transport = resultMsg.obj as WebView.WebViewTransport
            transport.webView = ensureWebView(popup)
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            tabs.firstOrNull { it.webView == window }?.let { closeTab(it.id) }
        }
    }
}
