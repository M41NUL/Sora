// File: SoraDatabase.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Room database for Sora Browser

package com.sora.browser.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Bookmark::class, HistoryItem::class], version = 2, exportSchema = false)
abstract class SoraDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
    abstract fun history(): HistoryDao

    companion object {
        @Volatile
        private var instance: SoraDatabase? = null

        // v2: bookmark folders (a plain text column, "" = no folder)
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN folder TEXT NOT NULL DEFAULT ''")
            }
        }

        fun get(context: Context): SoraDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                SoraDatabase::class.java,
                "sora.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
