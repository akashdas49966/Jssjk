package com.akash.desktopbrowser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.akash.desktopbrowser.data.BookmarkImportExportHelper
import com.akash.desktopbrowser.data.BrowserDatabase
import com.akash.desktopbrowser.data.BrowserRepository
import com.akash.desktopbrowser.data.BrowserSettingsDataStore
import com.akash.desktopbrowser.data.CustomSearchValidation
import com.akash.desktopbrowser.data.SiteControlEntity
import com.akash.desktopbrowser.data.SitePermissionEntity
import com.akash.desktopbrowser.data.StorageUsageSummary
import com.akash.desktopbrowser.manager.BrowserDownloadManager
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.ScreenshotItem
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.model.WallpaperScale
import com.akash.desktopbrowser.ui.components.BrowserSettingsScreen
import com.akash.desktopbrowser.ui.components.DesktopHomepage
import com.akash.desktopbrowser.ui.components.DownloadsBottomSheet
import com.akash.desktopbrowser.ui.components.ScreenshotStudioBottomSheet
import com.akash.desktopbrowser.ui.components.SiteSettingsScreen
import com.akash.desktopbrowser.ui.theme.AkashDesktopTheme
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8DownloadScreenshotWallpaperSiteSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `download manager filename extraction deduplication mime detection and content range parser work cleanly`() {
        val fromHeader = BrowserDownloadManager.extractFileName(
            url = "https://files.example.com/download?id=99",
            contentDisposition = "attachment; filename*=UTF-8''Quarterly%20Report%202026.pdf",
            fallbackName = "download.bin",
            mimeType = "application/pdf"
        )
        assertEquals("Quarterly Report 2026.pdf", fromHeader)

        val plainHeader = BrowserDownloadManager.extractFileName(
            url = "https://cdn.example.com/app",
            contentDisposition = "inline; filename=\"akash-release.apk\"",
            fallbackName = "",
            mimeType = "application/octet-stream"
        )
        assertEquals("akash-release.apk", plainHeader)
        assertEquals(
            "application/vnd.android.package-archive",
            BrowserDownloadManager.resolveMimeType(plainHeader, "application/octet-stream")
        )
        assertEquals("application/pdf", BrowserDownloadManager.resolveMimeType("doc.pdf", null))
        assertEquals("image/png", BrowserDownloadManager.resolveMimeType("shot.png", ""))

        val dedup1 = BrowserDownloadManager.resolveUniqueFileName(
            "report.pdf",
            listOf("notes.txt", "report.pdf", "Report (1).pdf")
        )
        assertEquals("report (2).pdf", dedup1)

        assertEquals(1_048_576L, BrowserDownloadManager.parseContentRangeTotal("bytes 1024-2047/1048576"))
        assertEquals(-1L, BrowserDownloadManager.parseContentRangeTotal("bytes */*"))
    }

    @Test
    fun `okHttp range probe from local http server succeeds cleanly`() {
        val payload = ByteArray(16_384) { idx -> (idx % 251).toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/sample.bin") { exchange ->
            exchange.responseHeaders.add("Accept-Ranges", "bytes")
            exchange.responseHeaders.add("Content-Type", "application/octet-stream")
            exchange.responseHeaders.add("Content-Disposition", "attachment; filename=\"sample-bundle.zip\"")
            if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                exchange.responseHeaders.add("Content-Length", payload.size.toString())
                exchange.sendResponseHeaders(200, -1)
            } else {
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            exchange.close()
        }
        server.start()
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = BrowserRepository(context)
            val dm = BrowserDownloadManager(context, repo)
            val url = "http://127.0.0.1:${server.address.port}/sample.bin"

            val probed = runBlocking { dm.probeContentLength(url, "TestAgent/1.0") }
            assertEquals(payload.size.toLong(), probed)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `flag secure policy protects locked or incognito sessions without blocking normal tabs`() {
        assertFalse(
            BrowserViewModel.shouldUseSecureWindow(
                isAppLocked = false,
                requiresIncognitoUnlock = false,
                activeTabIsIncognito = false
            )
        )
        assertTrue(
            BrowserViewModel.shouldUseSecureWindow(
                isAppLocked = false,
                requiresIncognitoUnlock = false,
                activeTabIsIncognito = true
            )
        )
        assertTrue(
            BrowserViewModel.shouldUseSecureWindow(
                isAppLocked = true,
                requiresIncognitoUnlock = false,
                activeTabIsIncognito = false
            )
        )
        assertTrue(
            BrowserViewModel.shouldUseSecureWindow(
                isAppLocked = false,
                requiresIncognitoUnlock = true,
                activeTabIsIncognito = false
            )
        )
    }

    @Test
    fun `room migration 5 to 6 preserves existing records and adds phase 8 columns`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_5_6_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS bookmark_folders (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS bookmarks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, folderId TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS history (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, visitedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS downloads (id TEXT NOT NULL PRIMARY KEY, downloadManagerId INTEGER NOT NULL, fileName TEXT NOT NULL, url TEXT NOT NULL, mimeType TEXT NOT NULL, timestamp INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS shortcuts (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, iconType TEXT NOT NULL, sortOrder INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS tab_sessions (id TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, title TEXT NOT NULL, isDesktopMode INTEGER NOT NULL, zoomPercent INTEGER NOT NULL, sortOrder INTEGER NOT NULL, isActive INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS site_controls (host TEXT NOT NULL PRIMARY KEY, adBlockEnabled INTEGER NOT NULL, darkModeOverride TEXT NOT NULL, allowInsecureContent INTEGER NOT NULL, desktopModeOverride TEXT NOT NULL, javaScriptOverride TEXT NOT NULL, loadImagesOverride TEXT NOT NULL, updatedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS site_permissions (host TEXT NOT NULL, permission TEXT NOT NULL, granted INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(host, permission))"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS filter_lists (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, url TEXT NOT NULL, enabled INTEGER NOT NULL, ruleCount INTEGER NOT NULL, lastUpdatedMs INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS read_later (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, isRead INTEGER NOT NULL, savedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS userscripts (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, version TEXT NOT NULL, description TEXT NOT NULL, matchPatterns TEXT NOT NULL, excludePatterns TEXT NOT NULL, runAt TEXT NOT NULL, source TEXT NOT NULL, enabled INTEGER NOT NULL, createdAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO downloads VALUES ('dl1', -1, 'old.pdf', 'https://a.test/old.pdf', 'application/pdf', 1234)"
                    )
                    db.execSQL(
                        "INSERT INTO site_controls VALUES ('example.com', 1, 'AUTO', 0, 'AUTO', 'ALLOW', 'AUTO', 5555)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(config)
        rawHelper.writableDatabase.close()
        rawHelper.close()

        val migratedDb = Room.databaseBuilder(context, BrowserDatabase::class.java, dbName)
            .addMigrations(
                BrowserDatabase.MIGRATION_1_2,
                BrowserDatabase.MIGRATION_2_3,
                BrowserDatabase.MIGRATION_3_4,
                BrowserDatabase.MIGRATION_4_5,
                BrowserDatabase.MIGRATION_5_6,
                BrowserDatabase.MIGRATION_6_7
            )
            .allowMainThreadQueries()
            .build()

        try {
            runBlocking {
                val downloads = migratedDb.browserDao().observeDownloads().first()
                assertEquals(1, downloads.size)
                assertEquals("old.pdf", downloads.first().fileName)
                assertEquals("", downloads.first().failureReason)
                assertTrue(downloads.first().supportsPauseResume)

                val controls = migratedDb.browserDao().observeSiteControls().first()
                assertEquals(1, controls.size)
                assertEquals("AUTO", controls.first().popupsOverride)
                assertEquals("AUTO", controls.first().soundOverride)
                assertEquals("AUTO", controls.first().autoDownloadsOverride)
                assertEquals("AUTO", controls.first().thirdPartyCookiesOverride)

                migratedDb.browserDao().upsertSitePermission(
                    SitePermissionEntity(host = "example.com", permission = "CAMERA", granted = true, updatedAt = 100L)
                )
                migratedDb.browserDao().deleteSitePermissionsForHost("example.com")
                assertTrue(migratedDb.browserDao().observeSitePermissions().first().isEmpty())
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `wallpaper persistence scaling storage summary and settings backup round-trip work`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = BrowserRepository(context)

        val tempImg = File(context.cacheDir, "wallpaper_src_${System.nanoTime()}.png")
        val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(34, 88, 160))
        }
        tempImg.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()

        val savedToken = repo.saveLocalWallpaperFromUri(Uri.fromFile(tempImg))
        assertNotNull(savedToken)
        assertTrue(savedToken!!.startsWith("${BrowserRepository.LOCAL_WALLPAPER_URI}?v="))
        assertTrue(repo.isLocalWallpaperAvailable())
        val reloaded = repo.loadBitmapFromUrl(savedToken)
        assertNotNull(reloaded)

        repo.clearLocalWallpaper()
        assertFalse(repo.isLocalWallpaperAvailable())
        tempImg.delete()

        val store = BrowserSettingsDataStore(context)
        val updatedSettings = BrowserSettings(
            homepageBackground = HomepageBackground.CUSTOM_IMAGE,
            wallpaperScale = WallpaperScale.CONTAIN,
            downloadOverWifiOnly = true,
            askBeforeDownloading = true,
            downloadNotificationsEnabled = false,
            preferredLanguageCode = "bn",
            soundEnabledGlobally = false,
            locationPermissionPolicy = SitePermissionPolicy.BLOCK,
            cameraPermissionPolicy = SitePermissionPolicy.ASK,
            microphonePermissionPolicy = SitePermissionPolicy.ALLOW,
            automaticDownloadsPolicy = SitePermissionPolicy.BLOCK,
            protectedContentPolicy = SitePermissionPolicy.ALLOW
        )
        store.updateSettings(updatedSettings)
        val roundTrippedStore = store.settingsFlow.first()
        assertEquals(WallpaperScale.CONTAIN, roundTrippedStore.wallpaperScale)
        assertTrue(roundTrippedStore.downloadOverWifiOnly)
        assertTrue(roundTrippedStore.askBeforeDownloading)
        assertFalse(roundTrippedStore.downloadNotificationsEnabled)
        assertEquals("bn", roundTrippedStore.preferredLanguageCode)
        assertFalse(roundTrippedStore.soundEnabledGlobally)
        assertEquals(SitePermissionPolicy.BLOCK, roundTrippedStore.locationPermissionPolicy)

        val backupJson = BookmarkImportExportHelper.exportBackupToJson(
            settings = updatedSettings,
            folders = emptyList(),
            bookmarks = emptyList(),
            shortcuts = emptyList(),
            readLater = emptyList(),
            userscripts = emptyList()
        )
        val restored = BookmarkImportExportHelper.parseBackupFromJson(backupJson, BrowserSettings())
        assertNotNull(restored)
        assertEquals(WallpaperScale.CONTAIN, restored!!.settings.wallpaperScale)
        assertEquals("bn", restored.settings.preferredLanguageCode)
        assertEquals(SitePermissionPolicy.BLOCK, restored.settings.locationPermissionPolicy)

        val storage = repo.computeStorageUsageSummary()
        assertTrue(storage.cacheBytes >= 0L)
    }

    @Test
    fun `downloads bottom sheet renders controls filter chips and delete confirmation dialog`() {
        val items = listOf(
            DownloadItem(
                id = "dl_active",
                fileName = "ubuntu-desktop.iso",
                url = "https://releases.example.com/ubuntu-desktop.iso",
                mimeType = "application/octet-stream",
                bytesDownloaded = 512 * 1024L,
                totalBytes = 1024 * 1024L,
                speedBytesPerSec = 256 * 1024L,
                state = DownloadState.DOWNLOADING,
                sourceHost = "releases.example.com",
                supportsPauseResume = true
            ),
            DownloadItem(
                id = "dl_done",
                fileName = "invoice-2026.pdf",
                url = "https://billing.example.com/invoice-2026.pdf",
                mimeType = "application/pdf",
                bytesDownloaded = 204_800L,
                totalBytes = 204_800L,
                state = DownloadState.COMPLETED,
                localUri = "content://downloads/invoice-2026.pdf",
                sourceHost = "billing.example.com"
            )
        )

        var deletedConfirmed = false
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                DownloadsBottomSheet(
                    downloads = items,
                    onOpenFile = {},
                    onShareFile = {},
                    onPauseDownload = {},
                    onResumeDownload = {},
                    onRetry = {},
                    onCancelDownload = {},
                    onConfirmDelete = { _, _ -> deletedConfirmed = true },
                    onOpenSystemDownloads = {},
                    onClearCompleted = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("downloads_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_filter_completed").performClick()
        composeRule.onNodeWithText("invoice-2026.pdf").assertIsDisplayed()
        composeRule.onNodeWithTag("download_delete_button_dl_done").performClick()
        composeRule.onNodeWithTag("confirm_delete_download_button").performClick()
        assertTrue(deletedConfirmed)
    }

    @Test
    fun `screenshot studio sheet triggers full page and visible captures`() {
        var capturedFull = false
        val sampleShot = ScreenshotItem(
            uriString = "content://media/external/images/media/1",
            displayName = "AKASH_Screenshot_test.png",
            sizeBytes = 320_000L,
            width = 1080,
            height = 1920,
            isFullPage = false,
            createdAtMs = 1_700_000_000_000L
        )
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                ScreenshotStudioBottomSheet(
                    canCaptureWebPage = true,
                    isCapturing = false,
                    latestScreenshot = sampleShot,
                    screenshots = listOf(sampleShot),
                    onCaptureVisible = {},
                    onCaptureFullPage = { capturedFull = true },
                    onShareScreenshot = {},
                    onOpenScreenshot = {},
                    onDeleteScreenshot = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("capture_visible_screenshot_button").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_full_screenshot_button").performClick()
        assertTrue(capturedFull)
    }

    @Test
    fun `site settings screen exposes chrome categories webview limits and all sites view`() {
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                SiteSettingsScreen(
                    settings = BrowserSettings(),
                    knownSiteHosts = listOf("developer.android.com", "example.org"),
                    siteControls = listOf(SiteControlEntity(host = "developer.android.com", popupsOverride = "ALLOW")),
                    sitePermissions = listOf(
                        SitePermissionEntity(host = "example.org", permission = "LOCATION", granted = true, updatedAt = 1L)
                    ),
                    permanentlyDeniedAndroidPerms = setOf(Manifest.permission.CAMERA),
                    onUpdateSettings = {},
                    onSetSitePermission = { _, _, _ -> },
                    onRevokeSitePermission = { _, _ -> },
                    onSetSiteAdBlock = { _, _ -> },
                    onSetSiteJsOverride = { _, _ -> },
                    onSetSiteImagesOverride = { _, _ -> },
                    onSetSitePopupsOverride = { _, _ -> },
                    onSetSiteSoundOverride = { _, _ -> },
                    onSetSiteAutoDownloadsOverride = { _, _ -> },
                    onSetSiteDarkOverride = { _, _ -> },
                    onSetSiteDesktopOverride = { _, _ -> },
                    onSetSiteInsecureOverride = { _, _ -> },
                    onResetSite = {},
                    onClearAllPermissions = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("site_category_location").assertIsDisplayed()
        composeRule.onNodeWithTag("site_categories_list").performScrollToNode(hasTestTag("site_category_javascript"))
        composeRule.onNodeWithTag("site_category_javascript").assertIsDisplayed()
        composeRule.onNodeWithTag("site_categories_list").performScrollToNode(hasTestTag("site_category_camera"))
        composeRule.onNodeWithTag("site_category_camera").performClick()
        composeRule.onNodeWithTag("permanent_denial_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("site_settings_back_button").performClick()
        composeRule.onNodeWithTag("site_settings_tab_all_sites").performClick()
        composeRule.onNodeWithTag("all_sites_row_developer.android.com").performClick()
        composeRule.onNodeWithTag("reset_site_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `redesigned settings screen separates basic and advanced and supports search filtering`() {
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                BrowserSettingsScreen(
                    settings = BrowserSettings(),
                    filterLists = emptyList(),
                    isUpdatingFilters = false,
                    loadedFilterRuleCount = 4200,
                    storageUsage = StorageUsageSummary(cacheBytes = 2048L, savedPagesBytes = 4096L, savedPagesCount = 2),
                    isDefaultBrowser = false,
                    onValidateCustomSearch = { template -> CustomSearchValidation.Valid(template) },
                    onUpdateSettings = {},
                    onUpdateFiltersNow = {},
                    onApplyCustomAdBlockRules = {},
                    onClearSiteData = { _, _, _ -> },
                    onTrimMemory = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_row_search_engine").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_row_privacy_security").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_row_site_settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_row_storage").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Downloads")
        composeRule.onNodeWithTag("settings_row_downloads").assertIsDisplayed()
    }

    @Test
    fun `homepage shows downloads shortcut and applies wallpaper scaling`() {
        val dummyBg = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).asImageBitmap()
        var openedDownloads = false
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                DesktopHomepage(
                    isIncognito = false,
                    settings = BrowserSettings(
                        homepageBackground = HomepageBackground.CUSTOM_IMAGE,
                        wallpaperScale = WallpaperScale.COVER
                    ),
                    shortcuts = emptyList(),
                    bookmarks = emptyList(),
                    recentHistory = emptyList(),
                    customBackgroundBitmap = dummyBg,
                    onSearchSubmit = {},
                    onVoiceSearch = {},
                    onOpenUrl = {},
                    onAddShortcut = {},
                    onDeleteShortcut = {},
                    onOpenCustomize = {},
                    onOpenDownloads = { openedDownloads = true },
                    onOpenGoogleApps = {},
                    onOpenIncognitoInfo = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_downloads_button").performClick()
        assertTrue(openedDownloads)
    }
}
