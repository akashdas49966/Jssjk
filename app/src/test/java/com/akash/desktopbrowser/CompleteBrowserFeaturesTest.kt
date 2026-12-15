package com.akash.desktopbrowser

import com.akash.desktopbrowser.data.BookmarkImportExportHelper
import com.akash.desktopbrowser.data.UserscriptParser
import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.BookmarkFolder
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.SearchShortcut
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.navigation.NavigationController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompleteBrowserFeaturesTest {

    @Test
    fun `userscript parser parses headers and evaluates match and exclude patterns`() {
        val raw = """
            // ==UserScript==
            // @name         Dark Docs Helper
            // @version      2.1.0
            // @description  Enhances docs readability
            // @match        https://developer.android.com/*
            // @exclude      https://developer.android.com/preview/*
            // @run-at       document-start
            // ==/UserScript==
            document.documentElement.dataset.enhanced = '1';
        """.trimIndent()

        val meta = UserscriptParser.parse(raw)
        assertEquals("Dark Docs Helper", meta.name)
        assertEquals("2.1.0", meta.version)
        assertEquals("Enhances docs readability", meta.description)
        assertEquals("document-start", meta.runAt)
        assertEquals(listOf("https://developer.android.com/*"), meta.matches)
        assertEquals(listOf("https://developer.android.com/preview/*"), meta.excludes)

        assertTrue(
            UserscriptParser.matchesUrl(
                "https://developer.android.com/guide/topics/ui",
                meta.matches,
                meta.excludes
            )
        )
        assertFalse(
            UserscriptParser.matchesUrl(
                "https://developer.android.com/preview/notes",
                meta.matches,
                meta.excludes
            )
        )
        assertFalse(
            UserscriptParser.matchesUrl(
                "https://example.com/",
                meta.matches,
                meta.excludes
            )
        )
        assertFalse(
            UserscriptParser.matchesUrl(
                "about:home",
                listOf("*://*/*"),
                emptyList()
            )
        )

        val wrapped = UserscriptParser.wrapForInjection("console.log('ok');")
        assertTrue(wrapped.contains("try {"))
        assertTrue(wrapped.contains("console.log('ok');"))
    }

    @Test
    fun `bookmark html export and import round-trip preserves valid http urls and rejects javascript`() {
        val folders = listOf(
            BookmarkFolder(id = "default", name = "Bookmarks Bar"),
            BookmarkFolder(id = "dev", name = "Developer")
        )
        val bookmarks = listOf(
            BookmarkItem(title = "Android Developers", url = "https://developer.android.com", folderId = "dev"),
            BookmarkItem(title = "Kotlin & Compose", url = "https://kotlinlang.org", folderId = "default")
        )

        val html = BookmarkImportExportHelper.exportBookmarksToHtml(bookmarks, folders)
        assertTrue(html.contains("NETSCAPE-Bookmark-file-1"))
        assertTrue(html.contains("Kotlin &amp; Compose"))

        val injectedHtml = html + "\n<DT><A HREF=\"javascript:alert(1)\">XSS</A>"
        val parsed = BookmarkImportExportHelper.parseImportedBookmarks(injectedHtml)
        assertEquals(2, parsed.size)
        assertTrue(parsed.any { it.url == "https://developer.android.com" && it.title == "Android Developers" })
        assertTrue(parsed.any { it.url == "https://kotlinlang.org" && it.title == "Kotlin & Compose" })

        val jsonBookmarks = """[{"title":"GitHub","url":"https://github.com"},{"title":"Bad","url":"file:///etc/passwd"}]"""
        val parsedJson = BookmarkImportExportHelper.parseImportedBookmarks(jsonBookmarks)
        assertEquals(1, parsedJson.size)
        assertEquals("https://github.com", parsedJson.first().url)
    }

    @Test
    fun `settings backup export and restore round-trip preserves full customization state`() {
        val originalSettings = BrowserSettings(
            searchEngine = SearchEngine.DUCKDUCKGO,
            addressBarPosition = AddressBarPosition.BOTTOM,
            loadImages = false,
            fontSizeSp = 19,
            toolbarShowHome = false,
            toolbarShowBookmarks = true,
            toolbarShowDownloads = false,
            toolbarShowDesktopToggle = true,
            toolbarShowShield = false,
            gestureSwipeNavEnabled = false,
            gestureSwipeTabSwitchEnabled = true,
            gesturePullToRefreshEnabled = false
        )
        val folders = listOf(BookmarkFolder(id = "f1", name = "Work"))
        val bookmarks = listOf(BookmarkItem(id = "b1", title = "Work Portal", url = "https://work.example.com", folderId = "f1"))
        val shortcuts = listOf(ShortcutItem(id = "s1", title = "Wiki", url = "https://en.wikipedia.org"))
        val readLater = listOf(ReadLaterItem(id = "r1", title = "Article", url = "https://example.org/post", isRead = true))
        val userscripts = listOf(
            UserscriptItem(
                id = "u1",
                name = "Test Script",
                version = "1.2",
                description = "Desc",
                matchPatterns = "https://example.org/*",
                excludePatterns = "",
                runAt = "document-end",
                source = "console.log(1);",
                enabled = false
            )
        )

        val json = BookmarkImportExportHelper.exportBackupToJson(
            settings = originalSettings,
            folders = folders,
            bookmarks = bookmarks,
            shortcuts = shortcuts,
            readLater = readLater,
            userscripts = userscripts
        )

        val restored = BookmarkImportExportHelper.parseBackupFromJson(json, BrowserSettings())
        assertNotNull(restored)
        restored!!
        assertEquals(SearchEngine.DUCKDUCKGO, restored.settings.searchEngine)
        assertEquals(AddressBarPosition.BOTTOM, restored.settings.addressBarPosition)
        assertFalse(restored.settings.loadImages)
        assertEquals(19, restored.settings.fontSizeSp)
        assertFalse(restored.settings.toolbarShowHome)
        assertFalse(restored.settings.toolbarShowDownloads)
        assertFalse(restored.settings.toolbarShowShield)
        assertFalse(restored.settings.gestureSwipeNavEnabled)
        assertTrue(restored.settings.gestureSwipeTabSwitchEnabled)
        assertFalse(restored.settings.gesturePullToRefreshEnabled)
        assertEquals(1, restored.folders.size)
        assertEquals(1, restored.bookmarks.size)
        assertEquals(1, restored.shortcuts.size)
        assertEquals(1, restored.readLater.size)
        assertTrue(restored.readLater.first().isRead)
        assertEquals(1, restored.userscripts.size)
        assertFalse(restored.userscripts.first().enabled)

        assertNull(BookmarkImportExportHelper.parseBackupFromJson("{not-valid", BrowserSettings()))
    }

    @Test
    fun `search shortcuts resolve keywords cleanly and preserve default engine behavior`() {
        val settings = BrowserSettings(searchEngine = SearchEngine.GOOGLE)

        assertEquals(
            "https://www.youtube.com/results?search_query=jetpack+compose",
            NavigationController.resolveInputToUrl("@yt jetpack compose", settings)
        )
        assertEquals(
            "https://github.com/search?q=android+webview",
            NavigationController.resolveInputToUrl("@gh android webview", settings)
        )
        assertEquals(
            "https://en.wikipedia.org/w/index.php?search=kotlin",
            NavigationController.resolveInputToUrl("@wiki kotlin", settings)
        )
        assertEquals(
            "https://github.com",
            NavigationController.resolveInputToUrl("github.com", settings)
        )
        assertEquals(
            "https://www.google.com/search?q=desktop+browser",
            NavigationController.resolveInputToUrl("desktop browser", settings)
        )

        assertEquals(6, SearchShortcut.entries.size)
    }
}
