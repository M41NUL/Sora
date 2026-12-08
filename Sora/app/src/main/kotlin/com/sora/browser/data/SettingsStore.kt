// File: SettingsStore.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: DataStore backed settings and open-tab persistence

package com.sora.browser.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "sora_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

enum class SearchEngine(val label: String, val template: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q=")
}

enum class AccentColor(val label: String, val argb: Long) {
    ORANGE("Orange", 0xFFFF7A1A),
    BLUE("Blue", 0xFF2F80ED),
    GREEN("Green", 0xFF27AE60),
    PINK("Pink", 0xFFEB4D8A),
    VIOLET("Violet", 0xFF8B5CF6)
}

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val engine: SearchEngine = SearchEngine.GOOGLE,
    val javascript: Boolean = true,
    val darkPages: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val accent: AccentColor = AccentColor.ORANGE,
    val showGreeting: Boolean = true,
    val showBookmarks: Boolean = true,
    val showPopular: Boolean = true,
    val showRecent: Boolean = true,
    val showMostVisited: Boolean = true,
    val userName: String = "",
    // true until the first-run name prompt has been answered or skipped (true by default so it never flashes before prefs load)
    val nameAsked: Boolean = true,
    // null = never edited -> home uses the built-in default shortcuts
    val shortcutsRaw: String? = null
)

class SettingsStore(private val context: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kEngine = stringPreferencesKey("engine")
    private val kJs = booleanPreferencesKey("javascript")
    private val kDarkPages = booleanPreferencesKey("dark_pages")
    private val kCookies = booleanPreferencesKey("block_third_party")
    private val kAccent = stringPreferencesKey("accent")
    private val kGreeting = booleanPreferencesKey("show_greeting")
    private val kBookmarks = booleanPreferencesKey("show_bookmarks")
    private val kPopular = booleanPreferencesKey("show_popular")
    private val kRecent = booleanPreferencesKey("show_recent")
    private val kMostVisited = booleanPreferencesKey("show_most_visited")
    private val kName = stringPreferencesKey("user_name")
    private val kNameAsked = booleanPreferencesKey("name_asked")
    private val kShortcuts = stringPreferencesKey("home_shortcuts")
    private val kTabs = stringPreferencesKey("tabs")
    private val kSelected = intPreferencesKey("selected_tab")

    val prefs: Flow<Prefs> = context.store.data.map { p ->
        Prefs(
            theme = p[kTheme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            engine = p[kEngine]?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() } ?: SearchEngine.GOOGLE,
            javascript = p[kJs] ?: true,
            darkPages = p[kDarkPages] ?: true,
            blockThirdPartyCookies = p[kCookies] ?: true,
            accent = p[kAccent]?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() } ?: AccentColor.ORANGE,
            showGreeting = p[kGreeting] ?: true,
            showBookmarks = p[kBookmarks] ?: true,
            showPopular = p[kPopular] ?: true,
            showRecent = p[kRecent] ?: true,
            showMostVisited = p[kMostVisited] ?: true,
            userName = p[kName].orEmpty(),
            nameAsked = p[kNameAsked] ?: !p[kName].isNullOrBlank(),
            shortcutsRaw = p[kShortcuts]
        )
    }

    suspend fun setTheme(value: ThemeMode) = context.store.edit { it[kTheme] = value.name }
    suspend fun setEngine(value: SearchEngine) = context.store.edit { it[kEngine] = value.name }
    suspend fun setJavascript(value: Boolean) = context.store.edit { it[kJs] = value }
    suspend fun setDarkPages(value: Boolean) = context.store.edit { it[kDarkPages] = value }
    suspend fun setBlockThirdParty(value: Boolean) = context.store.edit { it[kCookies] = value }
    suspend fun setAccent(value: AccentColor) = context.store.edit { it[kAccent] = value.name }
    suspend fun setShowGreeting(value: Boolean) = context.store.edit { it[kGreeting] = value }
    suspend fun setShowBookmarks(value: Boolean) = context.store.edit { it[kBookmarks] = value }
    suspend fun setShowPopular(value: Boolean) = context.store.edit { it[kPopular] = value }

    suspend fun setShowRecent(value: Boolean) = context.store.edit { it[kRecent] = value }
    suspend fun setShowMostVisited(value: Boolean) = context.store.edit { it[kMostVisited] = value }
    suspend fun setUserName(value: String) = context.store.edit {
        it[kName] = value.trim().take(24)
        it[kNameAsked] = true
    }

    suspend fun setNameAsked() = context.store.edit { it[kNameAsked] = true }
    suspend fun setShortcuts(raw: String) = context.store.edit { it[kShortcuts] = raw }

    suspend fun saveTabs(urls: List<String>, selected: Int) {
        context.store.edit {
            it[kTabs] = urls.joinToString("\n")
            it[kSelected] = selected
        }
    }

    suspend fun loadTabs(): Pair<List<String>, Int> {
        val p = context.store.data.first()
        val raw = p[kTabs].orEmpty()
        val urls = if (raw.isEmpty()) emptyList() else raw.split("\n")
        return urls to (p[kSelected] ?: 0)
    }
}
