package com.akash.desktopbrowser.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.akash.desktopbrowser.model.BookmarkFolder
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.model.HistoryItem
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SavedWebPageItem
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.hud.HudWorkspaceState
import com.akash.desktopbrowser.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

data class StorageUsageSummary(
    val cacheBytes: Long = 0L,
    val savedPagesBytes: Long = 0L,
    val downloadsTempBytes: Long = 0L,
    val savedPagesCount: Int = 0
)

class BrowserRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = BrowserDatabase.getInstance(appContext).browserDao()
    private val settingsStore = BrowserSettingsDataStore(appContext)
    val searchEngineRepository = SearchEngineRepository(settingsStore)

    val settingsFlow: Flow<BrowserSettings> = settingsStore.settingsFlow
    val hudWorkspaceFlow: Flow<HudWorkspaceState> = settingsStore.hudWorkspaceFlow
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
        list.map { entity ->
            val parsedState = runCatching { DownloadState.valueOf(entity.state) }
                .getOrDefault(DownloadState.PENDING)
            DownloadItem(
                id = entity.id,
                downloadManagerId = entity.downloadManagerId,
                fileName = entity.fileName,
                url = entity.url,
                mimeType = entity.mimeType,
                bytesDownloaded = entity.bytesDownloaded,
                totalBytes = entity.totalBytes,
                speedBytesPerSec = 0L,
                state = parsedState,
                localUri = entity.localUri,
                failureReason = entity.failureReason,
                sourceHost = entity.sourceHost,
                supportsPauseResume = entity.supportsPauseResume,
                timestamp = entity.timestamp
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

    val knownSiteHostsFlow: Flow<List<String>> = combine(
        historyFlow,
        siteControlsFlow,
        sitePermissionsFlow
    ) { history, controls, perms ->
        val hosts = LinkedHashSet<String>()
        controls.forEach { if (it.host.isNotBlank()) hosts.add(it.host.lowercase()) }
        perms.forEach { if (it.host.isNotBlank()) hosts.add(it.host.lowercase()) }
        history.forEach { item ->
            val h = SecurityUtils.extractHost(item.url)
            if (h.isNotBlank() && h != "appassets.androidplatform.net") {
                hosts.add(h.lowercase())
            }
        }
        hosts.sorted()
    }.flowOn(Dispatchers.Default)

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

    suspend fun updateHudWorkspace(workspace: HudWorkspaceState) {
        settingsStore.updateHudWorkspace(workspace)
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
                bytesDownloaded = item.bytesDownloaded,
                totalBytes = item.totalBytes,
                state = item.state.name,
                localUri = item.localUri,
                failureReason = item.failureReason,
                sourceHost = item.sourceHost,
                supportsPauseResume = item.supportsPauseResume,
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

    // --- Saved Offline Webpages (.html) ---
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
        val entities = standardTabs.mapIndexed { index, tab ->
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
        dao.replaceSavedTabs(entities)
    }

    private suspend fun updateSiteControl(host: String, transform: (SiteControlEntity?) -> SiteControlEntity) =
        withContext(Dispatchers.IO) {
            val clean = host.lowercase().trim()
            if (clean.isBlank()) return@withContext
            val existing = dao.getSiteControl(clean)
            dao.upsertSiteControl(transform(existing).copy(host = clean, updatedAt = System.currentTimeMillis()))
        }

    suspend fun getSiteControl(host: String): SiteControlEntity? = withContext(Dispatchers.IO) {
        dao.getSiteControl(host.lowercase().trim())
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

    suspend fun setSitePopupsOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(popupsOverride = mode)
        }
    }

    suspend fun setSiteSoundOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(soundOverride = mode)
        }
    }

    suspend fun setSiteAutoDownloadsOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(autoDownloadsOverride = mode)
        }
    }

    suspend fun setSiteThirdPartyCookiesOverride(host: String, mode: String) {
        updateSiteControl(host) { cur ->
            (cur ?: SiteControlEntity(host)).copy(thirdPartyCookiesOverride = mode)
        }
    }

    suspend fun resetSiteSettingsAndPermissions(host: String) = withContext(Dispatchers.IO) {
        val clean = host.lowercase().trim()
        if (clean.isBlank()) return@withContext
        dao.deleteSiteControl(clean)
        dao.deleteSitePermissionsForHost(clean)
    }

    suspend fun getSitePermission(host: String, permission: String): SitePermissionEntity? =
        withContext(Dispatchers.IO) {
            dao.getSitePermission(host.lowercase().trim(), permission)
        }

    suspend fun setSitePermission(host: String, permission: String, granted: Boolean) =
        withContext(Dispatchers.IO) {
            val clean = host.lowercase().trim()
            if (clean.isBlank()) return@withContext
            dao.upsertSitePermission(
                SitePermissionEntity(
                    host = clean,
                    permission = permission,
                    granted = granted,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun revokeSitePermission(host: String, permission: String) =
        withContext(Dispatchers.IO) {
            dao.deleteSitePermission(host.lowercase().trim(), permission)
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
            val decoded = decodeScaledWallpaperBitmap(uri, maxDimension = MAX_WALLPAPER_DIMENSION_PX)
                ?: return@withContext null

            val jpegDest = File(appContext.filesDir, WALLPAPER_FILENAME)
            val tmpFile = File(appContext.filesDir, "${WALLPAPER_FILENAME}.tmp")
            val compressedOk = tmpFile.outputStream().use { out ->
                val fmt = if (decoded.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                decoded.compress(fmt, 90, out)
            }
            decoded.recycle()

            if (!compressedOk || !tmpFile.exists() || tmpFile.length() <= 0L) {
                tmpFile.delete()
                return@withContext null
            }

            if (jpegDest.exists()) jpegDest.delete()
            if (!tmpFile.renameTo(jpegDest)) {
                tmpFile.copyTo(jpegDest, overwrite = true)
                tmpFile.delete()
            }

            // Versioned token guarantees StateFlow/DataStore emission and immediate UI refresh
            // even when replacing an earlier custom wallpaper.
            "$LOCAL_WALLPAPER_URI?v=${System.currentTimeMillis()}"
        }.getOrNull()
    }

    private fun decodeScaledWallpaperBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedByEngine = runCatching {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDimension && largest > 0) {
                        val scale = maxDimension.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decodedByEngine != null) return decodedByEngine
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        return rotateBitmapByExif(raw, orientation)
    }

    private fun rotateBitmapByExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }

    fun isLocalWallpaperAvailable(): Boolean {
        val file = File(appContext.filesDir, WALLPAPER_FILENAME)
        return file.exists() && file.length() > 0L
    }

    suspend fun clearLocalWallpaper() = withContext(Dispatchers.IO) {
        runCatching { File(appContext.filesDir, WALLPAPER_FILENAME).delete() }
    }

    suspend fun loadBitmapFromUrl(imageUrl: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (imageUrl == LOCAL_WALLPAPER_URI || imageUrl.startsWith("$LOCAL_WALLPAPER_URI?")) {
            val localFile = File(appContext.filesDir, WALLPAPER_FILENAME)
            if (!localFile.exists() || localFile.length() <= 0L) return@withContext null
            return@withContext runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(localFile.absolutePath, bounds)
                var sample = 1
                while (max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_WALLPAPER_DIMENSION_PX) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(localFile.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
        if (!imageUrl.startsWith("https://") && !imageUrl.startsWith("http://")) return@withContext null
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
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
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun computeStorageUsageSummary(): StorageUsageSummary = withContext(Dispatchers.IO) {
        fun dirSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            if (dir.isFile) return dir.length()
            var total = 0L
            dir.listFiles()?.forEach { child ->
                total += dirSize(child)
            }
            return total
        }

        val appCache = dirSize(appContext.cacheDir)
        val webViewCache = dirSize(File(appContext.applicationInfo.dataDir, "app_webview/Default/Cache"))
        val savedDir = getSavedPagesDir()
        val savedFiles = savedDir.listFiles()?.filter { it.isFile }.orEmpty()
        val savedBytes = savedFiles.sumOf { it.length() }
        val partialDir = File(appContext.filesDir, "downloads")
        val partialBytes = dirSize(partialDir)

        StorageUsageSummary(
            cacheBytes = appCache + webViewCache,
            savedPagesBytes = savedBytes,
            downloadsTempBytes = partialBytes,
            savedPagesCount = savedFiles.size
        )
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
        private const val WALLPAPER_FILENAME = "custom_wallpaper.jpg"
        private const val MAX_WALLPAPER_DIMENSION_PX = 1920
    }
}
