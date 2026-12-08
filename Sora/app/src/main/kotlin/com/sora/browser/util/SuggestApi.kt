// File: SuggestApi.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Online search suggestions per search engine (Google gives Chrome-style links and entities)

package com.sora.browser.util

import com.sora.browser.data.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * One row in the search suggestions list.
 * [isNav] = a website link (text is the URL), [subtitle]/[imageUrl] = rich entity result.
 */
data class OnlineSuggestion(
    val text: String,
    val title: String? = null,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val isNav: Boolean = false
)

object SuggestApi {
    suspend fun fetch(query: String, engine: SearchEngine): List<OnlineSuggestion> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val address = when (engine) {
                SearchEngine.GOOGLE -> "https://suggestqueries.google.com/complete/search?client=chrome&q=$q"
                SearchEngine.DUCKDUCKGO -> "https://duckduckgo.com/ac/?type=list&q=$q"
                SearchEngine.BING -> "https://api.bing.com/osjson.aspx?query=$q"
            }
            val connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            connection.disconnect()
            parse(JSONArray(body), query)
        }.getOrDefault(emptyList())
    }

    private fun parse(root: JSONArray, query: String): List<OnlineSuggestion> {
        val items = root.getJSONArray(1)
        val descriptions = root.optJSONArray(2)
        val meta: JSONObject? = root.optJSONObject(4)
        val types = meta?.optJSONArray("google:suggesttype")
        val details = meta?.optJSONArray("google:suggestdetail")

        val out = ArrayList<OnlineSuggestion>()
        for (i in 0 until items.length()) {
            val text = items.optString(i)
            if (text.isBlank()) continue
            val isNav = types?.optString(i) == "NAVIGATION"
            if (isNav) {
                out += OnlineSuggestion(
                    text = text,
                    title = descriptions?.optString(i)?.takeIf { it.isNotBlank() },
                    isNav = true
                )
                continue
            }
            if (text == query) continue
            val detail = details?.optJSONObject(i)
            val annotation = detail?.optString("a").orEmpty()
            if (annotation.isNotBlank()) {
                out += OnlineSuggestion(
                    text = text,
                    title = detail?.optString("t")?.takeIf { it.isNotBlank() } ?: text,
                    subtitle = annotation,
                    imageUrl = detail?.optString("i")?.takeIf { it.startsWith("http") }
                )
            } else {
                out += OnlineSuggestion(text = text)
            }
        }
        return out.take(8)
    }
}
