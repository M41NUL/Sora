// File: HomeFeed.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Start page data - approximate current temperature

package com.sora.browser.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object WeatherApi {
    private const val TTL = 30 * 60 * 1000L
    private var cache: String? = null
    private var cachedAt = 0L

    fun cached(): String? = cache

    /** Approximate temperature from the device IP, e.g. "28°C". Null on any failure. */
    suspend fun fetch(): String? = withContext(Dispatchers.IO) {
        if (cache != null && System.currentTimeMillis() - cachedAt < TTL) return@withContext cache
        runCatching {
            val connection = URL("https://wttr.in/?format=%t").openConnection() as HttpURLConnection
            connection.connectTimeout = 4000
            connection.readTimeout = 4000
            connection.setRequestProperty("User-Agent", "curl/8.0")
            val body = try {
                connection.inputStream.bufferedReader().use { it.readText() }.trim()
            } finally {
                connection.disconnect()
            }
            val value = body.removePrefix("+")
            if (value.length in 2..8 && value.contains("°")) {
                cache = value
                cachedAt = System.currentTimeMillis()
            }
        }
        cache
    }
}
