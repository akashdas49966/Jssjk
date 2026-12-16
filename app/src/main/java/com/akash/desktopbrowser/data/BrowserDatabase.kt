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
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val state: String = "PENDING",
    val localUri: String = "",
    val failureReason: String = "",
    val sourceHost: String = "",
    val supportsPauseResume: Boolean = true,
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

@Entity(tableName = "site_controls")
data class SiteControlEntity(
    @PrimaryKey val host: String,
    val adBlockEnabled: Boolean = true,
    val darkModeOverride: String = "AUTO", // AUTO, DARK, LIGHT
    val allowInsecureContent: Boolean = false,
    val desktopModeOverride: String = "AUTO", // AUTO, DESKTOP, MOBILE
    val javaScriptOverride: String = "AUTO", // AUTO, ALLOW, BLOCK
    val loadImagesOverride: String = "AUTO", // AUTO, ALLOW, BLOCK
    val popupsOverride: String = "AUTO", // AUTO, ALLOW, BLOCK
    val soundOverride: String = "AUTO", // AUTO, ALLOW, BLOCK
    val autoDownloadsOverride: String = "AUTO", // AUTO, ASK, ALLOW, BLOCK
    val thirdPartyCookiesOverride: String = "AUTO", // AUTO, ALLOW, BLOCK
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_permissions", primaryKeys = ["host", "permission"])
data class SitePermissionEntity(
    val host: String,
    val permission: String, // LOCATION, CAMERA, MICROPHONE, PROTECTED_CONTENT, etc.
    val granted: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "filter_lists")
data class FilterListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val ruleCount: Int = 0,
    val lastUpdatedMs: Long = 0L
)

@Entity(tableName = "read_later")
data class ReadLaterEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val isRead: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String = "1.0",
    val description: String = "",
    val matchPatterns: String = "*://*/*",
    val excludePatterns: String = "",
    val runAt: String = "document-end",
    val source: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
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

    @Transaction
    suspend fun replaceSavedTabs(tabs: List<TabSessionEntity>) {
        clearSavedTabs()
        if (tabs.isNotEmpty()) {
            insertSavedTabs(tabs)
        }
    }

    // --- Per-site Controls ---
    @Query("SELECT * FROM site_controls")
    fun observeSiteControls(): Flow<List<SiteControlEntity>>

    @Query("SELECT * FROM site_controls")
    suspend fun getAllSiteControls(): List<SiteControlEntity>

    @Query("SELECT * FROM site_controls WHERE host = :host LIMIT 1")
    suspend fun getSiteControl(host: String): SiteControlEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteControl(control: SiteControlEntity)

    @Query("DELETE FROM site_controls WHERE host = :host")
    suspend fun deleteSiteControl(host: String)

    // --- Per-site Runtime Permissions ---
    @Query("SELECT * FROM site_permissions ORDER BY updatedAt DESC")
    fun observeSitePermissions(): Flow<List<SitePermissionEntity>>

    @Query("SELECT * FROM site_permissions WHERE host = :host AND permission = :permission LIMIT 1")
    suspend fun getSitePermission(host: String, permission: String): SitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSitePermission(item: SitePermissionEntity)

    @Query("DELETE FROM site_permissions WHERE host = :host AND permission = :permission")
    suspend fun deleteSitePermission(host: String, permission: String)

    @Query("DELETE FROM site_permissions WHERE host = :host")
    suspend fun deleteSitePermissionsForHost(host: String)

    @Query("DELETE FROM site_permissions WHERE updatedAt >= :sinceTimestamp")
    suspend fun deleteSitePermissionsSince(sinceTimestamp: Long)

    @Query("DELETE FROM site_permissions")
    suspend fun clearAllSitePermissions()

    @Query("DELETE FROM downloads WHERE timestamp >= :sinceTimestamp")
    suspend fun deleteDownloadsSince(sinceTimestamp: Long)

    // --- Ad Blocker Filter Lists ---
    @Query("SELECT * FROM filter_lists ORDER BY name ASC")
    fun observeFilterLists(): Flow<List<FilterListEntity>>

    @Query("SELECT * FROM filter_lists")
    suspend fun getAllFilterLists(): List<FilterListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterList(list: FilterListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterLists(lists: List<FilterListEntity>)

    @Query("DELETE FROM filter_lists WHERE id = :id")
    suspend fun deleteFilterList(id: String)

    // --- Read Later ---
    @Query("SELECT * FROM read_later ORDER BY isRead ASC, savedAt DESC")
    fun observeReadLater(): Flow<List<ReadLaterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadLater(item: ReadLaterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadLaterAll(items: List<ReadLaterEntity>)

    @Query("DELETE FROM read_later WHERE id = :id")
    suspend fun deleteReadLater(id: String)

    // --- Lightweight Userscripts ---
    @Query("SELECT * FROM userscripts ORDER BY createdAt DESC")
    fun observeUserscripts(): Flow<List<UserscriptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserscript(script: UserscriptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserscripts(scripts: List<UserscriptEntity>)

    @Query("DELETE FROM userscripts WHERE id = :id")
    suspend fun deleteUserscript(id: String)
}

@Database(
    entities = [
        BookmarkFolderEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        ShortcutEntity::class,
        TabSessionEntity::class,
        SiteControlEntity::class,
        SitePermissionEntity::class,
        FilterListEntity::class,
        ReadLaterEntity::class,
        UserscriptEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun browserDao(): BrowserDao

    companion object {
        @Volatile
        private var INSTANCE: BrowserDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `site_controls` (
                        `host` TEXT NOT NULL,
                        `adBlockEnabled` INTEGER NOT NULL DEFAULT 1,
                        `darkModeOverride` TEXT NOT NULL DEFAULT 'AUTO',
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`host`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `filter_lists` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `ruleCount` INTEGER NOT NULL DEFAULT 0,
                        `lastUpdatedMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `site_controls` ADD COLUMN `allowInsecureContent` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `site_permissions` (
                        `host` TEXT NOT NULL,
                        `permission` TEXT NOT NULL,
                        `granted` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`host`, `permission`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `userscripts`")
                db.execSQL("DROP TABLE IF EXISTS `installed_addons`")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `site_controls` ADD COLUMN `desktopModeOverride` TEXT NOT NULL DEFAULT 'AUTO'"
                )
                db.execSQL(
                    "ALTER TABLE `site_controls` ADD COLUMN `javaScriptOverride` TEXT NOT NULL DEFAULT 'AUTO'"
                )
                db.execSQL(
                    "ALTER TABLE `site_controls` ADD COLUMN `loadImagesOverride` TEXT NOT NULL DEFAULT 'AUTO'"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `read_later` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL DEFAULT 0,
                        `savedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `userscripts` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `version` TEXT NOT NULL DEFAULT '1.0',
                        `description` TEXT NOT NULL DEFAULT '',
                        `matchPatterns` TEXT NOT NULL DEFAULT '*://*/*',
                        `excludePatterns` TEXT NOT NULL DEFAULT '',
                        `runAt` TEXT NOT NULL DEFAULT 'document-end',
                        `source` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `bytesDownloaded` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `totalBytes` INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `state` TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `localUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `failureReason` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `sourceHost` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `supportsPauseResume` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `site_controls` ADD COLUMN `popupsOverride` TEXT NOT NULL DEFAULT 'AUTO'")
                db.execSQL("ALTER TABLE `site_controls` ADD COLUMN `soundOverride` TEXT NOT NULL DEFAULT 'AUTO'")
                db.execSQL("ALTER TABLE `site_controls` ADD COLUMN `autoDownloadsOverride` TEXT NOT NULL DEFAULT 'AUTO'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `site_controls` ADD COLUMN `thirdPartyCookiesOverride` TEXT NOT NULL DEFAULT 'AUTO'")
            }
        }

        fun getInstance(context: Context): BrowserDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "akash_desktop_browser.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
