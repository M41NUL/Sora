// File: BrowserTab.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Observable state for a single browser tab

package com.sora.browser.browser

import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

class BrowserTab(val id: Long, initialUrl: String, val incognito: Boolean = false) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var desktop by mutableStateOf(false)
    var groupId by mutableStateOf<Long?>(null)
    var thumbnail by mutableStateOf<ImageBitmap?>(null)

    var webView: WebView? = null
    var lastSaved: String = ""

    val isHome: Boolean get() = url.isEmpty()

    fun destroy() {
        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        webView = null
    }
}
