// File: Repository.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Data access layer for bookmarks, history and suggestions

package com.sora.browser.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Suggestion(val title: String, val url: String)

class Repository(db: SoraDatabase) {
    private val bookmarkDao = db.bookmarks()
    private val historyDao = db.history()

    val bookmarks: Flow<List<Bookmark>> = bookmarkDao.all()
    val history: Flow<List<HistoryItem>> = historyDao.all()

    fun isBookmarked(url: String): Flow<Boolean> = bookmarkDao.observeCount(url).map { it > 0 }

    suspend fun toggleBookmark(title: String, url: String) {
        if (url.isEmpty()) return
        if (bookmarkDao.count(url) > 0) bookmarkDao.deleteByUrl(url)
        else bookmarkDao.insert(Bookmark(title = title.ifBlank { url }, url = url))
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.delete(id)

    suspend fun deleteBookmarks(ids: List<Long>) { if (ids.isNotEmpty()) bookmarkDao.deleteMany(ids) }

    suspend fun moveBookmarks(ids: List<Long>, folder: String) {
        if (ids.isNotEmpty()) bookmarkDao.moveTo(ids, folder.trim())
    }

    /** Adds a bookmark only if the url is not saved yet (never removes, never resets an existing folder). */
    suspend fun addBookmarkIfMissing(title: String, url: String) {
        if (url.isEmpty() || bookmarkDao.count(url) > 0) return
        bookmarkDao.insert(Bookmark(title = title.ifBlank { url }, url = url))
    }

    suspend fun clearBookmarks() = bookmarkDao.clear()

    suspend fun addHistory(title: String, url: String) {
        historyDao.insert(HistoryItem(title = title.ifBlank { url }, url = url))
    }

    suspend fun deleteHistory(id: Long) = historyDao.delete(id)

    suspend fun deleteHistoryMany(ids: List<Long>) { if (ids.isNotEmpty()) historyDao.deleteMany(ids) }

    suspend fun deleteHistoryUrl(url: String) = historyDao.deleteByUrl(url)

    suspend fun clearHistory() = historyDao.clear()

    suspend fun clearHistorySince(since: Long) = historyDao.clearSince(since)

    suspend fun suggest(query: String): List<Suggestion> {
        val fromBookmarks = bookmarkDao.search(query).map { Suggestion(it.title, it.url) }
        val fromHistory = historyDao.search(query).map { Suggestion(it.title, it.url) }
        return (fromBookmarks + fromHistory).distinctBy { it.url }.take(5)
    }
}
