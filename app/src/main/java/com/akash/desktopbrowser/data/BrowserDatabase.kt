package com.akash.desktopbrowser.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmark_folders")
data class BookmarkFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val folderId: String,
    val createdAt: Long
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val visitedAt: Long
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val downloadManagerId: Long,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val timestamp: Long
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val iconType: String,
    val sortOrder: Int
)

@Entity(tableName = "tab_sessions")
data class TabSessionEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val isDesktopMode: Boolean,
    val zoomPercent: Int,
    val sortOrder: Int,
    val isActive: Boolean
)

@Dao
interface BrowserDao {
    @Query("SELECT * FROM bookmark_folders ORDER BY createdAt ASC")
    fun observeFolders(): Flow<List<BookmarkFolderEntity>>

    @Query("SELECT COUNT(*) FROM bookmark_folders")
    suspend fun folderCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: BookmarkFolderEntity)

    @Query("DELETE FROM bookmark_folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun bookmarkCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(item: BookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmarks(items: List<BookmarkEntity>)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: String)

    @Query("DELETE FROM bookmarks WHERE LOWER(url) = LOWER(:url)")
    suspend fun deleteBookmarkByUrl(url: String)

    @Query("UPDATE bookmarks SET folderId = :targetFolderId WHERE folderId = :oldFolderId")
    suspend fun moveBookmarksToFolder(oldFolderId: String, targetFolderId: String)

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 500")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 1")
    suspend fun latestHistoryItem(): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistoryById(id: String)

    @Query("DELETE FROM history WHERE visitedAt >= :sinceTimestamp")
    suspend fun deleteHistorySince(sinceTimestamp: Long)

    @Query("DELETE FROM history")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM downloads ORDER BY timestamp DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAllDownloads()

    @Query("SELECT * FROM shortcuts ORDER BY sortOrder ASC")
    fun observeShortcuts(): Flow<List<ShortcutEntity>>

    @Query("SELECT COUNT(*) FROM shortcuts")
    suspend fun shortcutCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortcut(item: ShortcutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortcuts(items: List<ShortcutEntity>)

    @Query("DELETE FROM shortcuts WHERE id = :id")
    suspend fun deleteShortcutById(id: String)

    @Query("SELECT * FROM tab_sessions ORDER BY sortOrder ASC")
    suspend fun getSavedTabs(): List<TabSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedTabs(tabs: List<TabSessionEntity>)

    @Query("DELETE FROM tab_sessions")
    suspend fun clearSavedTabs()
}

@Database(
    entities = [
        BookmarkFolderEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        ShortcutEntity::class,
        TabSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun browserDao(): BrowserDao

    companion object {
        @Volatile
        private var INSTANCE: BrowserDatabase? = null

        fun getInstance(context: Context): BrowserDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "akash_desktop_browser.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
