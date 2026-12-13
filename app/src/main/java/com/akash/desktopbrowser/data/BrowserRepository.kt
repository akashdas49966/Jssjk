package com.akash.desktopbrowser.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.akash.desktopbrowser.model.BookmarkFolder
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.HistoryItem
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SuggestionItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class BrowserRepository(context: Context) {

    private val dao = BrowserDatabase.getInstance(context).browserDao()
    private val settingsStore = BrowserSettingsDataStore(context)

    val settingsFlow: Flow<BrowserSettings> = settingsStore.settingsFlow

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

    suspend fun saveShortcut(item: ShortcutItem) = withContext(Dispatchers.IO) {
        dao.upsertShortcut(
            ShortcutEntity(item.id, item.title, item.url, item.iconType, item.sortOrder)
        )
    }

    suspend fun deleteShortcut(id: String) = withContext(Dispatchers.IO) {
        dao.deleteShortcutById(id)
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

    suspend fun fetchSearchSuggestions(
        query: String,
        engine: SearchEngine,
        bookmarks: List<BookmarkItem>,
        history: List<HistoryItem>
    ): List<SuggestionItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val localMatches = buildList {
            bookmarks.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.url.contains(trimmed, ignoreCase = true)
            }.take(3).forEach {
                add(SuggestionItem(text = it.title, url = it.url, subtitle = "Bookmark · ${it.url}"))
            }

            history.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.url.contains(trimmed, ignoreCase = true)
            }.distinctBy { it.url }.take(3).forEach { h ->
                if (none { it.url == h.url }) {
                    add(
                        SuggestionItem(
                            text = h.title.ifBlank { h.url },
                            url = h.url,
                            subtitle = "History · ${h.url}"
                        )
                    )
                }
            }
        }

        val remoteMatches = mutableListOf<SuggestionItem>()
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val endpoint = engine.suggestUrlTemplate.replace("%s", encoded)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 2000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONArray(body)
                if (root.length() >= 2) {
                    val suggestionsArr = root.getJSONArray(1)
                    for (i in 0 until minOf(suggestionsArr.length(), 6)) {
                        val s = suggestionsArr.optString(i)
                        if (s.isNotBlank()) {
                            remoteMatches.add(SuggestionItem(text = s))
                        }
                    }
                }
            }
            conn.disconnect()
        } catch (_: Exception) {
        }

        (localMatches + remoteMatches).distinctBy { it.url ?: it.text }.take(8)
    }

    suspend fun loadBitmapFromUrl(imageUrl: String): ImageBitmap? = withContext(Dispatchers.IO) {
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
}
