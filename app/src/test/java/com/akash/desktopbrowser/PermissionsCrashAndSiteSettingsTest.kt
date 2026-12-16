package com.akash.desktopbrowser

import android.Manifest
import android.content.Context
import android.webkit.PermissionRequest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.akash.desktopbrowser.adblock.TabAdBlockStats
import com.akash.desktopbrowser.data.BrowserDatabase
import com.akash.desktopbrowser.data.SiteControlEntity
import com.akash.desktopbrowser.data.SitePermissionEntity
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.ui.components.SiteControlsBottomSheet
import com.akash.desktopbrowser.ui.components.SiteSettingsScreen
import com.akash.desktopbrowser.ui.theme.AkashDesktopTheme
import com.akash.desktopbrowser.viewmodel.SitePermissionLifecycleHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionsCrashAndSiteSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `approximate coarse location satisfies android 12 runtime location checks`() {
        val requested = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(listOf("LOCATION"))
        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            requested
        )

        // Android 12+ user selects "Approximate" -> COARSE granted, FINE denied
        assertTrue(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = requested,
                grantResults = mapOf(
                    Manifest.permission.ACCESS_FINE_LOCATION to false,
                    Manifest.permission.ACCESS_COARSE_LOCATION to true
                )
            )
        )

        // Both denied -> false
        assertFalse(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = requested,
                grantResults = mapOf(
                    Manifest.permission.ACCESS_FINE_LOCATION to false,
                    Manifest.permission.ACCESS_COARSE_LOCATION to false
                )
            )
        )

        // Empty canceled result -> false
        assertFalse(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = requested,
                grantResults = emptyMap()
            )
        )

        // Camera + Microphone requires both non-location permissions granted
        val avRequested = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(
            listOf("CAMERA", "MICROPHONE")
        )
        assertFalse(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = avRequested,
                grantResults = mapOf(
                    Manifest.permission.CAMERA to true,
                    Manifest.permission.RECORD_AUDIO to false
                )
            )
        )
        assertTrue(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = avRequested,
                grantResults = mapOf(
                    Manifest.permission.CAMERA to true,
                    Manifest.permission.RECORD_AUDIO to true
                )
            )
        )

        // Combined Location (coarse only) + Camera succeeds
        val camLocRequested = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(
            listOf("LOCATION", "CAMERA")
        )
        assertTrue(
            SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
                requestedPermissions = camLocRequested,
                grantResults = mapOf(
                    Manifest.permission.ACCESS_FINE_LOCATION to false,
                    Manifest.permission.ACCESS_COARSE_LOCATION to true,
                    Manifest.permission.CAMERA to true
                )
            )
        )
    }

    @Test
    fun `web permission resource filtering never grants unapproved or unsupported resources`() {
        val resources = arrayOf(
            PermissionRequest.RESOURCE_VIDEO_CAPTURE,
            PermissionRequest.RESOURCE_AUDIO_CAPTURE,
            PermissionRequest.RESOURCE_MIDI_SYSEX,
            PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
        )

        val grantedCameraOnly = SitePermissionLifecycleHelper.filterSupportedWebResources(
            requestedResources = resources,
            approvedSitePerms = listOf("CAMERA")
        )
        assertEquals(listOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE), grantedCameraOnly)

        val grantedCameraAndMic = SitePermissionLifecycleHelper.filterSupportedWebResources(
            requestedResources = resources,
            approvedSitePerms = listOf("CAMERA", "MICROPHONE")
        )
        assertEquals(
            listOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE
            ),
            grantedCameraAndMic
        )
        assertFalse(PermissionRequest.RESOURCE_MIDI_SYSEX in grantedCameraAndMic)
    }

    @Test
    fun `geolocation and third party cookie policy helpers honor per-site and global rules`() {
        // Location WebView setting respects per-site overrides and global policy
        assertTrue(SitePermissionLifecycleHelper.resolveGeolocationEnabled(true, SitePermissionPolicy.BLOCK))
        assertFalse(SitePermissionLifecycleHelper.resolveGeolocationEnabled(false, SitePermissionPolicy.ALLOW))
        assertTrue(SitePermissionLifecycleHelper.resolveGeolocationEnabled(null, SitePermissionPolicy.ASK))
        assertFalse(SitePermissionLifecycleHelper.resolveGeolocationEnabled(null, SitePermissionPolicy.BLOCK))

        // Third-party cookies honor global cookie kill-switch, incognito, and per-site override
        assertFalse(
            SitePermissionLifecycleHelper.resolveThirdPartyCookiesEnabled(
                cookiesEnabledGlobally = false,
                thirdPartyCookiesEnabledGlobally = true,
                siteOverride = "ALLOW",
                isIncognito = false
            )
        )
        assertFalse(
            SitePermissionLifecycleHelper.resolveThirdPartyCookiesEnabled(
                cookiesEnabledGlobally = true,
                thirdPartyCookiesEnabledGlobally = true,
                siteOverride = "ALLOW",
                isIncognito = true
            )
        )
        assertTrue(
            SitePermissionLifecycleHelper.resolveThirdPartyCookiesEnabled(
                cookiesEnabledGlobally = true,
                thirdPartyCookiesEnabledGlobally = false,
                siteOverride = "ALLOW",
                isIncognito = false
            )
        )
        assertFalse(
            SitePermissionLifecycleHelper.resolveThirdPartyCookiesEnabled(
                cookiesEnabledGlobally = true,
                thirdPartyCookiesEnabledGlobally = true,
                siteOverride = "BLOCK",
                isIncognito = false
            )
        )

        assertEquals(
            listOf("SID", "session_token", "theme"),
            SitePermissionLifecycleHelper.extractCookieNames("SID=abc123; session_token=x=y; theme=dark; SID=dup")
        )
    }

    @Test
    fun `room migration 6 to 7 adds thirdPartyCookiesOverride without losing site controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_to_7_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS bookmark_folders (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS bookmarks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, folderId TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS history (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, visitedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS downloads (id TEXT NOT NULL PRIMARY KEY, downloadManagerId INTEGER NOT NULL, fileName TEXT NOT NULL, url TEXT NOT NULL, mimeType TEXT NOT NULL, timestamp INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS shortcuts (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, iconType TEXT NOT NULL, sortOrder INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS tab_sessions (id TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, title TEXT NOT NULL, isDesktopMode INTEGER NOT NULL, zoomPercent INTEGER NOT NULL, sortOrder INTEGER NOT NULL, isActive INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS site_controls (host TEXT NOT NULL PRIMARY KEY, adBlockEnabled INTEGER NOT NULL, darkModeOverride TEXT NOT NULL, allowInsecureContent INTEGER NOT NULL, desktopModeOverride TEXT NOT NULL, javaScriptOverride TEXT NOT NULL, loadImagesOverride TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS site_permissions (host TEXT NOT NULL, permission TEXT NOT NULL, granted INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(host, permission))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS filter_lists (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, url TEXT NOT NULL, enabled INTEGER NOT NULL, ruleCount INTEGER NOT NULL, lastUpdatedMs INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS read_later (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, url TEXT NOT NULL, isRead INTEGER NOT NULL, savedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS userscripts (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, version TEXT NOT NULL, description TEXT NOT NULL, matchPatterns TEXT NOT NULL, excludePatterns TEXT NOT NULL, runAt TEXT NOT NULL, source TEXT NOT NULL, enabled INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                    BrowserDatabase.MIGRATION_5_6.migrate(db)
                    db.execSQL("INSERT INTO site_controls (host, adBlockEnabled, darkModeOverride, allowInsecureContent, desktopModeOverride, javaScriptOverride, loadImagesOverride, popupsOverride, soundOverride, autoDownloadsOverride, updatedAt) VALUES ('meet.jit.si', 1, 'AUTO', 0, 'DESKTOP', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ASK', 7777)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(config).apply {
            writableDatabase.close()
            close()
        }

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
                val controls = migratedDb.browserDao().observeSiteControls().first()
                assertEquals(1, controls.size)
                assertEquals("meet.jit.si", controls.first().host)
                assertEquals("AUTO", controls.first().thirdPartyCookiesOverride)
                migratedDb.browserDao().upsertSiteControl(
                    controls.first().copy(thirdPartyCookiesOverride = "BLOCK")
                )
                assertEquals(
                    "BLOCK",
                    migratedDb.browserDao().getSiteControl("meet.jit.si")?.thirdPartyCookiesOverride
                )
            }
        } finally {
            migratedDb.close()
            File(dbFile.path).delete()
        }
    }

    @Test
    fun `site settings exposes third party cookies storage actions and controls sheet overrides`() {
        var clearedCookiesHost: String? = null
        var clearedDataHost: String? = null
        var clearedCacheCount = 0
        var selected3pCookiesMode: String? = null

        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                SiteSettingsScreen(
                    settings = BrowserSettings(),
                    knownSiteHosts = listOf("meet.example.com"),
                    siteControls = listOf(
                        SiteControlEntity(
                            host = "meet.example.com",
                            thirdPartyCookiesOverride = "BLOCK"
                        )
                    ),
                    sitePermissions = listOf(
                        SitePermissionEntity(
                            host = "meet.example.com",
                            permission = "CAMERA",
                            granted = true,
                            updatedAt = 1L
                        )
                    ),
                    onUpdateSettings = {},
                    onSetSitePermission = { _, _, _ -> },
                    onRevokeSitePermission = { _, _ -> },
                    onSetSiteAdBlock = { _, _ -> },
                    onSetSiteJsOverride = { _, _ -> },
                    onSetSiteImagesOverride = { _, _ -> },
                    onSetSitePopupsOverride = { _, _ -> },
                    onSetSiteSoundOverride = { _, _ -> },
                    onSetSiteAutoDownloadsOverride = { _, _ -> },
                    onSetSiteThirdPartyCookiesOverride = { _, _ -> },
                    onSetSiteDarkOverride = { _, _ -> },
                    onSetSiteDesktopOverride = { _, _ -> },
                    onSetSiteInsecureOverride = { _, _ -> },
                    onClearSiteCookies = { clearedCookiesHost = it },
                    onClearSiteData = { clearedDataHost = it },
                    onClearBrowserCache = { clearedCacheCount++ },
                    onResetSite = {},
                    onClearAllPermissions = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("site_categories_list")
            .performScrollToNode(hasTestTag("site_category_third_party_cookies"))
        composeRule.onNodeWithTag("site_category_third_party_cookies").performClick()
        composeRule.onNodeWithTag("site_settings_back_button").performClick()

        composeRule.onNodeWithTag("site_categories_list")
            .performScrollToNode(hasTestTag("site_category_notifications"))
        composeRule.onNodeWithTag("site_category_notifications").performClick()
        composeRule.onNodeWithTag("webview_limitation_banner_notifications").assertIsDisplayed()
        composeRule.onNodeWithTag("site_settings_back_button").performClick()

        composeRule.onNodeWithTag("site_settings_tab_all_sites").performClick()
        composeRule.onNodeWithTag("all_sites_row_meet.example.com").performClick()
        composeRule.onNodeWithTag("clear_site_cookies_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("clear_site_data_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("clear_site_cache_button").performScrollTo().performClick()

        assertEquals("meet.example.com", clearedCookiesHost)
        assertEquals("meet.example.com", clearedDataHost)
        assertEquals(1, clearedCacheCount)
    }

    @Test
    fun `site controls sheet exposes per site third party cookie chips`() {
        var selected3pCookiesMode: String? = null
        composeRule.setContent {
            AkashDesktopTheme(settings = BrowserSettings(), isIncognito = false) {
                SiteControlsBottomSheet(
                    pageHost = "meet.example.com",
                    isIncognito = false,
                    globalAdBlockEnabled = true,
                    siteAdBlockEnabled = true,
                    siteDarkModeOverride = "AUTO",
                    tabStats = TabAdBlockStats(),
                    onToggleSiteAdBlock = {},
                    onSelectSiteThemeOverride = {},
                    onSelectSiteThirdPartyCookiesOverride = { selected3pCookiesMode = it },
                    onOpenSettings = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("site_3pcookies_block").performScrollTo().performClick()
        assertEquals("BLOCK", selected3pCookiesMode)
    }
}
