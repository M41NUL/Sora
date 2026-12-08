// File: Daos.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Room DAOs for bookmarks and history

package com.sora.browser.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun all(): Flow<List<Bookmark>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM bookmarks WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<Long>)

    @Query("UPDATE bookmarks SET folder = :folder WHERE id IN (:ids)")
    suspend fun moveTo(ids: List<Long>, folder: String)

    @Query("DELETE FROM bookmarks")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM bookmarks WHERE url = :url")
    suspend fun count(url: String): Int

    @Query("SELECT COUNT(*) FROM bookmarks WHERE url = :url")
    fun observeCount(url: String): Flow<Int>

    @Query("SELECT * FROM bookmarks WHERE title LIKE '%' || :q || '%' OR url LIKE '%' || :q || '%' LIMIT 4")
    suspend fun search(q: String): List<Bookmark>
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 500")
    fun all(): Flow<List<HistoryItem>>

    @Insert
    suspend fun insert(item: HistoryItem)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<Long>)

    @Query("DELETE FROM history WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM history WHERE visitedAt >= :since")
    suspend fun clearSince(since: Long)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("SELECT * FROM history WHERE title LIKE '%' || :q || '%' OR url LIKE '%' || :q || '%' GROUP BY url ORDER BY visitedAt DESC LIMIT 4")
    suspend fun search(q: String): List<HistoryItem>
}
