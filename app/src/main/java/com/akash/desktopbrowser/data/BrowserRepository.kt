package com.akash.desktopbrowser.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.akash.desktopbrowser.model.BookmarkFolder
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.HistoryItem
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SavedWebPageItem
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.model.UserscriptItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class BrowserRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = BrowserDatabase.getInstance(appContext).browserDao()
    private val settingsStore = BrowserSettingsDataStore(appContext)
    val searchEngineRepository = SearchEngineRepository(settingsStore)

    val settingsFlow: Flow<BrowserSettings> = settingsStore.settingsFlow
    val selectedSearchEngineFlow = searchEngineRepository.selectedEngineFlow

    val foldersFlow: Flow<List<BookmarkFolder>> = dao.observeFolders().map { list ->
        list.map { BookmarkFolder(id = it.id, name = it.name, createdAt = it.createdAt) }
    }

    val bookmarksFlow: Flow<List<BookmarkItem>> = dao.observeBookmarks().map { list ->
        list.map {
            BookmarkItem(
                id = it.id,
                title = it.title,
                url = it.url,
                folderId = it.folderId,
                createdAt = it.createdAt
            )
        }
    }

    val historyFlow: Flow<List<HistoryItem>> = dao.observeHistory().map { list ->
        list.map { HistoryItem(id = it.id, title = it.title, url = it.url, visitedAt = it.visitedAt) }
    }

    val downloadsFlow: Flow<List<DownloadItem>> = dao.observeDownloads().map { list ->
        list.map {
            DownloadItem(
                id = it.id,
                downloadManagerId = it.downloadManagerId,
                fileName = it.fileName,
                url = it.url,
                mimeType = it.mimeType,
                timestamp = it.timestamp
            )
        }
    }

    val shortcutsFlow: Flow<List<ShortcutItem>> = dao.observeShortcuts().map { list ->
        list.map {
            ShortcutItem(
                id = it.id,
                title = it.title,
                url = it.url,
                iconType = it.iconType,
                sortOrder = it.sortOrder
            )
        }
    }

    val readLaterFlow: Flow<List<ReadLaterItem>> = dao.observeReadLater().map { list ->
        list.map {
            ReadLaterItem(
                id = it.id,
                title = it.title,
                url = it.url,
                isRead = it.isRead,
                savedAt = it.savedAt
            )
        }
    }

    val userscriptsFlow: Flow<List<UserscriptItem>> = dao.observeUserscripts().map { list ->
        list.map {
            UserscriptItem(
                id = it.id,
                name = it.name,
                version = it.version,
                description = it.description,
                matchPatterns = it.matchPatterns,
                excludePatterns = it.excludePatterns,
                runAt = it.runAt,
                source = it.source,
                enabled = it.enabled,
                createdAt = it.createdAt
            )
        }
    }

    val siteControlsFlow: Flow<List<SiteControlEntity>> = dao.observeSiteControls()
    val sitePermissionsFlow: Flow<List<SitePermissionEntity>> = dao.observeSitePermissions()
    val filterListsFlow: Flow<List<FilterListEntity>> = dao.observeFilterLists()

    suspend fun seedDefaultsIfNeeded() = withContext(Dispatchers.IO) {
        if (dao.folderCount() == 0) {
            dao.upsertFolder(
                BookmarkFolderEntity(
                    id = BookmarkItem.DEFAULT_FOLDER_ID,
                    name = "Bookmarks Bar",
                    createdAt = 1L
                )
            )
            dao.upsertFolder(
                BookmarkFolderEntity(
                    id = "productivity",
                    name = "Work & Productivity",
                    createdAt = 2L
                )
            )
        }

        if (dao.bookmarkCount() == 0) {
            val now = System.currentTimeMillis()
            dao.upsertBookmarks(
                listOf(
                    BookmarkEntity("bm_google", "Google", "https://www.google.com", BookmarkItem.DEFAULT_FOLDER_ID, now - 6),
                    BookmarkEntity("bm_gmail", "Gmail", "https://mail.google.com", BookmarkItem.DEFAULT_FOLDER_ID, now - 5),
                    BookmarkEntity("bm_docs", "Google Docs", "https://docs.google.com", BookmarkItem.DEFAULT_FOLDER_ID, now - 4),
                    BookmarkEntity("bm_drive", "Google Drive", "https://drive.google.com", BookmarkItem.DEFAULT_FOLDER_ID, now - 3),
                    BookmarkEntity("bm_cal", "Google Calendar", "https://calendar.google.com", BookmarkItem.DEFAULT_FOLDER_ID, now - 2),
                    BookmarkEntity("bm_wiki", "Wikipedia", "https://en.wikipedia.org", "productivity", now - 1)
                )
            )
        }

        if (dao.shortcutCount() == 0) {
            dao.upsertShortcuts(
                listOf(
                    ShortcutEntity("sc_gmail", "Gmail", "https://mail.google.com", "gmail", 0),
                    ShortcutEntity("sc_youtube", "YouTube", "https://www.youtube.com", "youtube", 1),
                    ShortcutEntity("sc_drive", "Drive", "https://drive.google.com", "drive", 2),
                    ShortcutEntity("sc_maps", "Maps", "https://maps.google.com", "maps", 3),
                    ShortcutEntity("sc_calendar", "Calendar", "https://calendar.google.com", "calendar", 4)
                )
            )
        }
    }

    suspend fun updateSettings(settings: BrowserSettings) {
        settingsStore.updateSettings(settings)
    }

    suspend fun saveFolder(folder: BookmarkFolder) = withContext(Dispatchers.IO) {
        dao.upsertFolder(BookmarkFolderEntity(folder.id, folder.name, folder.createdAt))
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        if (folderId == BookmarkItem.DEFAULT_FOLDER_ID) return@withContext
        dao.moveBookmarksToFolder(folderId, BookmarkItem.DEFAULT_FOLDER_ID)
        dao.deleteFolder(folderId)
    }

    suspend fun saveBookmark(item: BookmarkItem) = withContext(Dispatchers.IO) {
        dao.upsertBookmark(BookmarkEntity(item.id, item.title, item.url, item.folderId, item.createdAt))
    }

    suspend fun saveBookmarks(items: List<BookmarkItem>) = withContext(Dispatchers.IO) {
        dao.upsertBookmarks(items.map { BookmarkEntity(it.id, it.title, it.url, it.folderId, it.createdAt) })
    }

    suspend fun deleteBookmarkById(id: String) = withContext(Dispatchers.IO) {
        dao.deleteBookmarkById(id)
    }

    suspend fun recordHistoryVisit(title: String, url: String) = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext
        val latest = dao.latestHistoryItem()
        if (latest != null && latest.url == url && System.currentTimeMillis() - latest.visitedAt < 4000L) {
            return@withContext
        }
        dao.insertHistory(
            HistoryEntity(
                id = java.util.UUID.randomUUID().toString(),
                title = title.ifBlank { url },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryItem(id: String) = withContext(Dispatchers.IO) {
        dao.deleteHistoryById(id)
    }

    suspend fun deleteHistorySince(sinceTimestamp: Long?) = withContext(Dispatchers.IO) {
        if (sinceTimestamp == null) dao.clearAllHistory()
        else dao.deleteHistorySince(sinceTimestamp)
    }

    suspend fun saveDownload(item: DownloadItem) = withContext(Dispatchers.IO) {
        dao.upsertDownload(
            DownloadEntity(
                id = item.id,
                downloadManagerId = item.downloadManagerId,
                fileName = item.fileName,
                url = item.url,
                mimeType = item.mimeType,
                timestamp = item.timestamp
            )
        )
    }

    suspend fun deleteDownload(id: String) = withContext(Dispatchers.IO) {
        dao.deleteDownloadById(id)
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        dao.clearAllDownloads()
    }

    suspend fun deleteDownloadsSince(sinceTimestamp: Long?) = withContext(Dispatchers.IO) {
        if (sinceTimestamp == null) dao.clearAllDownloads()
        else dao.deleteDownloadsSince(sinceTimestamp)
    }

    suspend fun saveShortcut(item: ShortcutItem) = withContext(Dispatchers.IO) {
        dao.upsertShortcut(
            ShortcutEntity(item.id, item.title, item.url, item.iconType, item.sortOrder)
        )
    }

    suspend fun saveShortcuts(items: List<ShortcutItem>) = withContext(Dispatchers.IO) {
        dao.upsertShortcuts(items.map { ShortcutEntity(it.id, it.title, it.url, it.iconType, it.sortOrder) })
    }

    suspend fun deleteShortcut(id: String) = withContext(Dispatchers.IO) {
        dao.deleteShortcutById(id)
    }

    // --- Read Later ---
    suspend fun saveReadLater(item: ReadLaterItem) = withContext(Dispatchers.IO) {
        dao.upsertReadLater(ReadLaterEntity(item.id, item.title, item.url, item.isRead, item.savedAt))
    }

    suspend fun saveReadLaterAll(items: List<ReadLaterItem>) = withContext(Dispatchers.IO) {
        dao.upsertReadLaterAll(items.map { ReadLaterEntity(it.id, it.title, it.url, it.isRead, it.savedAt) })
    }

    suspend fun deleteReadLater(id: String) = withContext(Dispatchers.IO) {
        dao.deleteReadLater(id)
    }

    // --- Userscripts ---
    suspend fun saveUserscript(item: UserscriptItem) = withContext(Dispatchers.IO) {
        dao.upsertUserscript(
            UserscriptEntity(
                id = item.id,
                name = item.name,
                version = item.version,
                description = item.description,
                matchPatterns = item.matchPatterns,
                excludePatterns = item.excludePatterns,
                runAt = item.runAt,
                source = item.source,
                enabled = item.enabled,
                createdAt = item.createdAt
            )
        )
    }

    suspend fun saveUserscripts(items: List<UserscriptItem>) = withContext(Dispatchers.IO) {
        dao.upsertUserscripts(
            items.map {
                UserscriptEntity(
                    id = it.id,
                    name = it.name,
                    version = it.version,
                    description = it.description,
                    matchPatterns = it.matchPatterns,
                    excludePatterns = it.excludePatterns,
                    runAt = it.runAt,
                    source = it.source,
                    enabled = it.enabled,
                    createdAt = it.createdAt
                )
            }
        )
    }

    suspend fun deleteUserscript(id: String) = withContext(Dispatchers.IO) {
        dao.deleteUserscript(id)
    }

    // --- Saved Offline Webpages (.mht) ---
    fun getSavedPagesDir(): File {
        val dir = File(appContext.filesDir, "saved_pages")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun listSavedWebPages(): List<SavedWebPageItem> = withContext(Dispatchers.IO) {
        val dir = getSavedPagesDir()
        dir.listFiles()
            ?.filter {
                it.isFile && (
                    it.name.endsWith(".html", ignoreCase = true) ||
                        it.name.endsWith(".htm", ignoreCase = true) ||
                        it.name.endsWith(".mht", ignoreCase = true) ||
                        it.name.endsWith(".mhtml", ignoreCase = true)
                    )
            }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                val rawTitle = f.nameWithoutExtension
                    .replace('_', ' ')
                    .ifBlank { f.name }
                SavedWebPageItem(
                    fileName = f.name,
                    filePath = f.absolutePath,
                    title = rawTitle,
                    sizeBytes = f.length(),
                    savedAtMs = f.lastModified()
                )
            }
            ?: emptyList()
    }

    suspend fun deleteSavedWebPage(filePath: String) = withContext(Dispatchers.IO) {
        runCatching { File(filePath).delete() }
    }

    suspend fun loadSavedTabs(): Pair<List<BrowserTab>, String?> = withContext(Dispatchers.IO) {
        val rows = dao.getSavedTabs()
        if (rows.isEmpty()) return@withContext emptyList<BrowserTab>() to null
        val tabs = rows.map {
            BrowserTab(
                id = it.id,
                url = it.url,
                title = it.title,
                isIncognito = false,
                isDesktopMode = it.isDesktopMode,
                zoomPercent = it.zoomPercent,
                sortOrder = it.sortOrder
            )
        }
        val activeId = rows.firstOrNull { it.isActive }?.id ?: tabs.firstOrNull()?.id
        tabs to activeId
    }

    suspend fun saveTabSession(tabs: List<BrowserTab>, activeTabId: String) = withContext(Dispatchers.IO) {
        val standardTabs = tabs.filter { !it.isIncognito }
        dao.clearSavedTabs()
        if (standardTabs.isNotEmpty()) {
            dao.insertSavedTabs(
                standardTabs.mapIndexed { index, tab ->
                    TabSessionEntity(
                        id = tab.id,
                        url = tab.url,
                        title = tab.title,
                        isDesktopMode = tab.isDesktopMode,
                        zoomPercent = tab.zoomPercent,
                        sortOrder = index,
                        isActive = tab.id == activeTabId
                    )
                }
            )
        }
    }

    private suspend fun updateSiteControl(host: String, transform: (SiteControlEntity?) -> SiteControlEntity) =
        withContext(Dispatchers.IO) {
            val clean = host.lowercase()
            if (clean.isBlank()) return@withContext
            val existing = dao.getSiteControl(clean)
            dao.upsertSiteControl(transform(existing).copy(host = clean, updatedAt = System.currentTimeMillis()))
        }

    suspend fun getSiteControl(host: String): SiteControlEntity? = withContext(Dispatchers.IO) {
        dao.getSiteControl(host.lowercase())
    }

    suspend fun setSiteAdBlockEnabled(host: String, enabled: Boolean) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(adBlockEnabled = enabled)
        }
    }

    suspend fun setSiteDarkModeOverride(host: String, overrideMode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(darkModeOverride = overrideMode)
        }
    }

    suspend fun setSiteAllowInsecureContent(host: String, allow: Boolean) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(allowInsecureContent = allow)
        }
    }

    suspend fun setSiteDesktopModeOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(desktopModeOverride = mode)
        }
    }

    suspend fun setSiteJavaScriptOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(javaScriptOverride = mode)
        }
    }

    suspend fun setSiteLoadImagesOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(loadImagesOverride = mode)
        }
    }

    suspend fun getSitePermission(host: String, permission: String): SitePermissionEntity? =
        withContext(Dispatchers.IO) {
            dao.getSitePermission(host.lowercase(), permission)
        }

    suspend fun setSitePermission(host: String, permission: String, granted: Boolean) =
        withContext(Dispatchers.IO) {
            dao.upsertSitePermission(
                SitePermissionEntity(
                    host = host.lowercase(),
                    permission = permission,
                    granted = granted,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun revokeSitePermission(host: String, permission: String) =
        withContext(Dispatchers.IO) {
            dao.deleteSitePermission(host.lowercase(), permission)
        }

    suspend fun clearSitePermissionsSince(sinceTimestamp: Long?) =
        withContext(Dispatchers.IO) {
            if (sinceTimestamp == null) dao.clearAllSitePermissions()
            else dao.deleteSitePermissionsSince(sinceTimestamp)
        }

    suspend fun updateFilterLastUpdated(timestampMs: Long) {
        settingsStore.updateFilterLastUpdatedTimestamp(timestampMs)
    }

    suspend fun fetchSearchSuggestions(
        query: String,
        engine: SearchEngine,
        isIncognito: Boolean,
        bookmarks: List<BookmarkItem>,
        history: List<HistoryItem>
    ): List<SuggestionItem> = searchEngineRepository.fetchSuggestions(
        query = query,
        engine = engine,
        isIncognito = isIncognito,
        bookmarks = bookmarks,
        history = history
    )

    suspend fun saveLocalWallpaperFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(appContext.filesDir, "custom_wallpaper.jpg")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            LOCAL_WALLPAPER_URI
        }.getOrNull()
    }

    suspend fun clearLocalWallpaper() = withContext(Dispatchers.IO) {
        runCatching { File(appContext.filesDir, "custom_wallpaper.jpg").delete() }
    }

    suspend fun loadBitmapFromUrl(imageUrl: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (imageUrl == LOCAL_WALLPAPER_URI) {
            val localFile = File(appContext.filesDir, "custom_wallpaper.jpg")
            if (!localFile.exists()) return@withContext null
            return@withContext runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(localFile.absolutePath, options)?.asImageBitmap()
            }.getOrNull()
        }
        if (!imageUrl.startsWith("https://") && !imageUrl.startsWith("http://")) return@withContext null
        try {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = true
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { stream ->
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = 2
                    }
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun restoreBackupBundle(bundle: SettingsBackupBundle) {
        settingsStore.updateSettings(bundle.settings)
        bundle.folders.forEach { saveFolder(it) }
        saveBookmarks(bundle.bookmarks)
        saveShortcuts(bundle.shortcuts)
        saveReadLaterAll(bundle.readLater)
        saveUserscripts(bundle.userscripts)
    }

    companion object {
        const val LOCAL_WALLPAPER_URI = "local://custom_wallpaper"
    }
}
