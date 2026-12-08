// File: UrlUtils.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: URL and search input helpers

package com.sora.browser.util

import android.net.Uri
import android.util.Patterns
import com.sora.browser.data.SearchEngine

object UrlUtils {
    fun resolve(input: String, engine: SearchEngine): String {
        val text = input.trim()
        if (text.isEmpty()) return ""
        val hasScheme = text.startsWith("http://") || text.startsWith("https://") || text.startsWith("about:")
        if (hasScheme) return text
        val looksLikeUrl = !text.contains(' ') && Patterns.WEB_URL.matcher(text).matches()
        return if (looksLikeUrl) "https://$text" else engine.template + Uri.encode(text)
    }

    fun host(url: String): String =
        runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotEmpty() } ?: url

    fun isSecure(url: String): Boolean = url.startsWith("https://")
}
