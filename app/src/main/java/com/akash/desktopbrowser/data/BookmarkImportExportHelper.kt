package com.akash.desktopbrowser.data

import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BookmarkFolder
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.model.WallpaperScale
import com.akash.desktopbrowser.model.WebsiteDarkMode
import org.json.JSONArray
import org.json.JSONObject

data class SettingsBackupBundle(
    val settings: BrowserSettings,
    val folders: List<BookmarkFolder>,
    val bookmarks: List<BookmarkItem>,
    val shortcuts: List<ShortcutItem>,
    val readLater: List<ReadLaterItem>,
    val userscripts: List<UserscriptItem>
)

object BookmarkImportExportHelper {

    fun exportBookmarksToHtml(
        bookmarks: List<BookmarkItem>,
        folders: List<BookmarkFolder>
    ): String {
        val folderNames = folders.associate { it.id to it.name }
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<!-- Exported by Akash Desktop Browser -->")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>Bookmarks</TITLE>")
        sb.appendLine("<H1>Bookmarks</H1>")
        sb.appendLine("<DL><p>")

        val grouped = bookmarks.groupBy { it.folderId }
        grouped.forEach { (folderId, items) ->
            val folderName = escapeHtml(folderNames[folderId] ?: "Bookmarks Bar")
            sb.appendLine("    <DT><H3>$folderName</H3>")
            sb.appendLine("    <DL><p>")
            items.forEach { item ->
                val addDateSec = (item.createdAt / 1000L).coerceAtLeast(1L)
                val safeUrl = escapeHtml(item.url)
                val safeTitle = escapeHtml(item.title.ifBlank { item.url })
                sb.appendLine("        <DT><A HREF=\"$safeUrl\" ADD_DATE=\"$addDateSec\">$safeTitle</A>")
            }
            sb.appendLine("    </DL><p>")
        }

        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    fun parseImportedBookmarks(rawContent: String): List<BookmarkItem> {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Support JSON array/object bookmarks too
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            return parseBookmarksJson(trimmed)
        }

        val results = mutableListOf<BookmarkItem>()
        val anchorRegex = Regex(
            """<A\s+[^>]*HREF\s*=\s*["']([^"']+)["'][^>]*>(.*?)</A>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        anchorRegex.findAll(trimmed).forEach { match ->
            val rawUrl = unescapeHtml(match.groupValues[1].trim())
            val rawTitle = unescapeHtml(match.groupValues[2].replace(Regex("<[^>]+>"), "").trim())
            if (rawUrl.startsWith("http://", ignoreCase = true) ||
                rawUrl.startsWith("https://", ignoreCase = true)
            ) {
                results.add(
                    BookmarkItem(
                        title = rawTitle.ifBlank { rawUrl },
                        url = rawUrl,
                        folderId = BookmarkItem.DEFAULT_FOLDER_ID
                    )
                )
            }
        }
        return results.distinctBy { it.url.lowercase() }
    }

    private fun parseBookmarksJson(rawJson: String): List<BookmarkItem> {
        return runCatching {
            val array = if (rawJson.startsWith("[")) {
                JSONArray(rawJson)
            } else {
                JSONObject(rawJson).optJSONArray("bookmarks") ?: JSONArray()
            }
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.startsWith("http://", ignoreCase = true) ||
                        url.startsWith("https://", ignoreCase = true)
                    ) {
                        add(
                            BookmarkItem(
                                title = obj.optString("title").ifBlank { url },
                                url = url,
                                folderId = obj.optString("folderId")
                                    .ifBlank { BookmarkItem.DEFAULT_FOLDER_ID }
                            )
                        )
                    }
                }
            }.distinctBy { it.url.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun exportBackupToJson(
        settings: BrowserSettings,
        folders: List<BookmarkFolder>,
        bookmarks: List<BookmarkItem>,
        shortcuts: List<ShortcutItem>,
        readLater: List<ReadLaterItem>,
        userscripts: List<UserscriptItem>
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val s = JSONObject().apply {
            put("searchEngine", settings.searchEngine.id)
            put("customSearchUrlTemplate", settings.customSearchUrlTemplate)
            put("homepageUrl", settings.homepageUrl)
            put("desktopModeDefault", settings.desktopModeDefault)
            put("themeMode", settings.themeMode.id)
            put("amoledBlackEnabled", settings.amoledBlackEnabled)
            put("websiteDarkMode", settings.websiteDarkMode.id)
            put("scheduledDarkModeEnabled", settings.scheduledDarkModeEnabled)
            put("darkScheduleStartHour", settings.darkScheduleStartHour)
            put("darkScheduleEndHour", settings.darkScheduleEndHour)
            put("isCompactWindowLayout", settings.isCompactWindowLayout)
            put("addressBarPosition", settings.addressBarPosition.id)
            put("fontSizeSp", settings.fontSizeSp)
            put("defaultZoomPercent", settings.defaultZoomPercent)
            put("loadImages", settings.loadImages)
            put("maxTabCount", settings.maxTabCount)
            put("javaScriptEnabled", settings.javaScriptEnabled)
            put("cookiesEnabled", settings.cookiesEnabled)
            put("thirdPartyCookiesEnabled", settings.thirdPartyCookiesEnabled)
            put("safeBrowsingEnabled", settings.safeBrowsingEnabled)
            put("httpsOnlyModeEnabled", settings.httpsOnlyModeEnabled)
            put("sendDntAndGpcHeaders", settings.sendDntAndGpcHeaders)
            put("clearDataOnExit", settings.clearDataOnExit)
            put("appLockEnabled", settings.appLockEnabled)
            put("appLockTimeoutSeconds", settings.appLockTimeoutSeconds)
            put("incognitoLockEnabled", settings.incognitoLockEnabled)
            put("adBlockEnabled", settings.adBlockEnabled)
            put("blockPopupsAndRedirects", settings.blockPopupsAndRedirects)
            put("customFilterListUrls", settings.customFilterListUrls)
            put("customAdBlockRules", settings.customAdBlockRules)
            put("webViewSoftwareRendering", settings.webViewSoftwareRendering)
            put("showBookmarkBar", settings.showBookmarkBar)
            put("showHomepageShortcuts", settings.showHomepageShortcuts)
            put("showRecentlyVisited", settings.showRecentlyVisited)
            put("homepageBackground", settings.homepageBackground.id)
            put("customBackgroundUrl", settings.customBackgroundUrl)
            put("wallpaperScale", settings.wallpaperScale.id)
            put("toolbarShowHome", settings.toolbarShowHome)
            put("toolbarShowBookmarks", settings.toolbarShowBookmarks)
            put("toolbarShowDownloads", settings.toolbarShowDownloads)
            put("toolbarShowDesktopToggle", settings.toolbarShowDesktopToggle)
            put("toolbarShowShield", settings.toolbarShowShield)
            put("gestureSwipeNavEnabled", settings.gestureSwipeNavEnabled)
            put("gestureSwipeTabSwitchEnabled", settings.gestureSwipeTabSwitchEnabled)
            put("gesturePullToRefreshEnabled", settings.gesturePullToRefreshEnabled)
            put("downloadOverWifiOnly", settings.downloadOverWifiOnly)
            put("askBeforeDownloading", settings.askBeforeDownloading)
            put("downloadNotificationsEnabled", settings.downloadNotificationsEnabled)
            put("preferredLanguageCode", settings.preferredLanguageCode)
            put("soundEnabledGlobally", settings.soundEnabledGlobally)
            put("locationPermissionPolicy", settings.locationPermissionPolicy.id)
            put("cameraPermissionPolicy", settings.cameraPermissionPolicy.id)
            put("microphonePermissionPolicy", settings.microphonePermissionPolicy.id)
            put("automaticDownloadsPolicy", settings.automaticDownloadsPolicy.id)
            put("protectedContentPolicy", settings.protectedContentPolicy.id)
        }
        root.put("settings", s)

        root.put("folders", JSONArray().apply {
            folders.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("createdAt", f.createdAt)
                })
            }
        })
        root.put("bookmarks", JSONArray().apply {
            bookmarks.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("url", b.url)
                    put("folderId", b.folderId)
                    put("createdAt", b.createdAt)
                })
            }
        })
        root.put("shortcuts", JSONArray().apply {
            shortcuts.forEach { sc ->
                put(JSONObject().apply {
                    put("id", sc.id)
                    put("title", sc.title)
                    put("url", sc.url)
                    put("iconType", sc.iconType)
                    put("sortOrder", sc.sortOrder)
                })
            }
        })
        root.put("readLater", JSONArray().apply {
            readLater.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("url", r.url)
                    put("isRead", r.isRead)
                    put("savedAt", r.savedAt)
                })
            }
        })
        root.put("userscripts", JSONArray().apply {
            userscripts.forEach { u ->
                put(JSONObject().apply {
                    put("id", u.id)
                    put("name", u.name)
                    put("version", u.version)
                    put("description", u.description)
                    put("matchPatterns", u.matchPatterns)
                    put("excludePatterns", u.excludePatterns)
                    put("runAt", u.runAt)
                    put("source", u.source)
                    put("enabled", u.enabled)
                    put("createdAt", u.createdAt)
                })
            }
        })

        return root.toString(2)
    }

    fun parseBackupFromJson(rawJson: String, currentSettings: BrowserSettings): SettingsBackupBundle? {
        return runCatching {
            val root = JSONObject(rawJson)
            val sObj = root.optJSONObject("settings") ?: return null
            val restoredSettings = currentSettings.copy(
                searchEngine = SearchEngine.fromId(sObj.optString("searchEngine", currentSettings.searchEngine.id)),
                customSearchUrlTemplate = sObj.optString("customSearchUrlTemplate", currentSettings.customSearchUrlTemplate),
                homepageUrl = sObj.optString("homepageUrl", BrowserConstants.HOME_URL).ifBlank { BrowserConstants.HOME_URL },
                desktopModeDefault = sObj.optBoolean("desktopModeDefault", currentSettings.desktopModeDefault),
                themeMode = AppThemeMode.fromId(sObj.optString("themeMode", currentSettings.themeMode.id)),
                amoledBlackEnabled = sObj.optBoolean("amoledBlackEnabled", currentSettings.amoledBlackEnabled),
                websiteDarkMode = WebsiteDarkMode.fromId(sObj.optString("websiteDarkMode", currentSettings.websiteDarkMode.id)),
                scheduledDarkModeEnabled = sObj.optBoolean("scheduledDarkModeEnabled", currentSettings.scheduledDarkModeEnabled),
                darkScheduleStartHour = sObj.optInt("darkScheduleStartHour", currentSettings.darkScheduleStartHour).coerceIn(0, 23),
                darkScheduleEndHour = sObj.optInt("darkScheduleEndHour", currentSettings.darkScheduleEndHour).coerceIn(0, 23),
                isCompactWindowLayout = sObj.optBoolean("isCompactWindowLayout", currentSettings.isCompactWindowLayout),
                addressBarPosition = AddressBarPosition.fromId(sObj.optString("addressBarPosition", currentSettings.addressBarPosition.id)),
                fontSizeSp = sObj.optInt("fontSizeSp", currentSettings.fontSizeSp).coerceIn(12, 24),
                defaultZoomPercent = sObj.optInt("defaultZoomPercent", currentSettings.defaultZoomPercent).coerceIn(50, 200),
                loadImages = sObj.optBoolean("loadImages", currentSettings.loadImages),
                maxTabCount = sObj.optInt("maxTabCount", currentSettings.maxTabCount).coerceIn(4, 16),
                javaScriptEnabled = sObj.optBoolean("javaScriptEnabled", currentSettings.javaScriptEnabled),
                cookiesEnabled = sObj.optBoolean("cookiesEnabled", currentSettings.cookiesEnabled),
                thirdPartyCookiesEnabled = sObj.optBoolean("thirdPartyCookiesEnabled", currentSettings.thirdPartyCookiesEnabled),
                safeBrowsingEnabled = sObj.optBoolean("safeBrowsingEnabled", currentSettings.safeBrowsingEnabled),
                httpsOnlyModeEnabled = sObj.optBoolean("httpsOnlyModeEnabled", currentSettings.httpsOnlyModeEnabled),
                sendDntAndGpcHeaders = sObj.optBoolean("sendDntAndGpcHeaders", currentSettings.sendDntAndGpcHeaders),
                clearDataOnExit = sObj.optBoolean("clearDataOnExit", currentSettings.clearDataOnExit),
                appLockEnabled = sObj.optBoolean("appLockEnabled", currentSettings.appLockEnabled),
                appLockTimeoutSeconds = sObj.optInt("appLockTimeoutSeconds", currentSettings.appLockTimeoutSeconds).coerceIn(0, 300),
                incognitoLockEnabled = sObj.optBoolean("incognitoLockEnabled", currentSettings.incognitoLockEnabled),
                adBlockEnabled = sObj.optBoolean("adBlockEnabled", currentSettings.adBlockEnabled),
                blockPopupsAndRedirects = sObj.optBoolean("blockPopupsAndRedirects", currentSettings.blockPopupsAndRedirects),
                customFilterListUrls = sObj.optString("customFilterListUrls", currentSettings.customFilterListUrls),
                customAdBlockRules = sObj.optString("customAdBlockRules", currentSettings.customAdBlockRules),
                webViewSoftwareRendering = sObj.optBoolean("webViewSoftwareRendering", currentSettings.webViewSoftwareRendering),
                showBookmarkBar = sObj.optBoolean("showBookmarkBar", currentSettings.showBookmarkBar),
                showHomepageShortcuts = sObj.optBoolean("showHomepageShortcuts", currentSettings.showHomepageShortcuts),
                showRecentlyVisited = sObj.optBoolean("showRecentlyVisited", currentSettings.showRecentlyVisited),
                homepageBackground = HomepageBackground.fromId(sObj.optString("homepageBackground", currentSettings.homepageBackground.id)),
                customBackgroundUrl = sObj.optString("customBackgroundUrl", currentSettings.customBackgroundUrl),
                wallpaperScale = WallpaperScale.fromId(sObj.optString("wallpaperScale", currentSettings.wallpaperScale.id)),
                toolbarShowHome = sObj.optBoolean("toolbarShowHome", currentSettings.toolbarShowHome),
                toolbarShowBookmarks = sObj.optBoolean("toolbarShowBookmarks", currentSettings.toolbarShowBookmarks),
                toolbarShowDownloads = sObj.optBoolean("toolbarShowDownloads", currentSettings.toolbarShowDownloads),
                toolbarShowDesktopToggle = sObj.optBoolean("toolbarShowDesktopToggle", currentSettings.toolbarShowDesktopToggle),
                toolbarShowShield = sObj.optBoolean("toolbarShowShield", currentSettings.toolbarShowShield),
                gestureSwipeNavEnabled = sObj.optBoolean("gestureSwipeNavEnabled", currentSettings.gestureSwipeNavEnabled),
                gestureSwipeTabSwitchEnabled = sObj.optBoolean("gestureSwipeTabSwitchEnabled", currentSettings.gestureSwipeTabSwitchEnabled),
                gesturePullToRefreshEnabled = sObj.optBoolean("gesturePullToRefreshEnabled", currentSettings.gesturePullToRefreshEnabled),
                downloadOverWifiOnly = sObj.optBoolean("downloadOverWifiOnly", currentSettings.downloadOverWifiOnly),
                askBeforeDownloading = sObj.optBoolean("askBeforeDownloading", currentSettings.askBeforeDownloading),
                downloadNotificationsEnabled = sObj.optBoolean("downloadNotificationsEnabled", currentSettings.downloadNotificationsEnabled),
                preferredLanguageCode = sObj.optString("preferredLanguageCode", currentSettings.preferredLanguageCode),
                soundEnabledGlobally = sObj.optBoolean("soundEnabledGlobally", currentSettings.soundEnabledGlobally),
                locationPermissionPolicy = SitePermissionPolicy.fromId(
                    sObj.optString("locationPermissionPolicy", currentSettings.locationPermissionPolicy.id)
                ),
                cameraPermissionPolicy = SitePermissionPolicy.fromId(
                    sObj.optString("cameraPermissionPolicy", currentSettings.cameraPermissionPolicy.id)
                ),
                microphonePermissionPolicy = SitePermissionPolicy.fromId(
                    sObj.optString("microphonePermissionPolicy", currentSettings.microphonePermissionPolicy.id)
                ),
                automaticDownloadsPolicy = SitePermissionPolicy.fromId(
                    sObj.optString("automaticDownloadsPolicy", currentSettings.automaticDownloadsPolicy.id)
                ),
                protectedContentPolicy = SitePermissionPolicy.fromId(
                    sObj.optString("protectedContentPolicy", currentSettings.protectedContentPolicy.id)
                )
            )

            val foldersArr = root.optJSONArray("folders") ?: JSONArray()
            val folders = buildList {
                for (i in 0 until foldersArr.length()) {
                    val o = foldersArr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val name = o.optString("name")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        add(BookmarkFolder(id = id, name = name, createdAt = o.optLong("createdAt", System.currentTimeMillis())))
                    }
                }
            }

            val bookmarksArr = root.optJSONArray("bookmarks") ?: JSONArray()
            val bookmarks = buildList {
                for (i in 0 until bookmarksArr.length()) {
                    val o = bookmarksArr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        add(
                            BookmarkItem(
                                id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                title = o.optString("title").ifBlank { url },
                                url = url,
                                folderId = o.optString("folderId").ifBlank { BookmarkItem.DEFAULT_FOLDER_ID },
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val shortcutsArr = root.optJSONArray("shortcuts") ?: JSONArray()
            val shortcuts = buildList {
                for (i in 0 until shortcutsArr.length()) {
                    val o = shortcutsArr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        add(
                            ShortcutItem(
                                id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                title = o.optString("title").ifBlank { url },
                                url = url,
                                iconType = o.optString("iconType", "web"),
                                sortOrder = o.optInt("sortOrder", i)
                            )
                        )
                    }
                }
            }

            val readLaterArr = root.optJSONArray("readLater") ?: JSONArray()
            val readLater = buildList {
                for (i in 0 until readLaterArr.length()) {
                    val o = readLaterArr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        add(
                            ReadLaterItem(
                                id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                title = o.optString("title").ifBlank { url },
                                url = url,
                                isRead = o.optBoolean("isRead", false),
                                savedAt = o.optLong("savedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val scriptsArr = root.optJSONArray("userscripts") ?: JSONArray()
            val userscripts = buildList {
                for (i in 0 until scriptsArr.length()) {
                    val o = scriptsArr.optJSONObject(i) ?: continue
                    val source = o.optString("source")
                    if (source.isNotBlank()) {
                        add(
                            UserscriptItem(
                                id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                name = o.optString("name").ifBlank { "Custom Script" },
                                version = o.optString("version", "1.0"),
                                description = o.optString("description", ""),
                                matchPatterns = o.optString("matchPatterns", "*://*/*"),
                                excludePatterns = o.optString("excludePatterns", ""),
                                runAt = o.optString("runAt", "document-end"),
                                source = source,
                                enabled = o.optBoolean("enabled", true),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            SettingsBackupBundle(
                settings = restoredSettings,
                folders = folders,
                bookmarks = bookmarks,
                shortcuts = shortcuts,
                readLater = readLater,
                userscripts = userscripts
            )
        }.getOrNull()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun unescapeHtml(text: String): String =
        text.replace("&quot;", "\"")
            .replace("&gt;", ">")
            .replace("&lt;", "<")
            .replace("&amp;", "&")
}
