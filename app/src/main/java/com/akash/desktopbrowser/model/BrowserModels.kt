package com.akash.desktopbrowser.model

import java.util.UUID

data class BookmarkFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val folderId: String = DEFAULT_FOLDER_ID,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_FOLDER_ID = "bookmarks_bar"
    }
}

data class HistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

enum class HistoryClearRange(val label: String, val durationMs: Long?) {
    LAST_HOUR("Last hour", 60L * 60L * 1000L),
    LAST_24_HOURS("Last 24 hours", 24L * 60L * 60L * 1000L),
    LAST_7_DAYS("Last 7 days", 7L * 24L * 60L * 60L * 1000L),
    LAST_30_DAYS("Last 30 days", 30L * 24L * 60L * 60L * 1000L),
    ALL_TIME("All time", null)
}

enum class DownloadState(val label: String) {
    PENDING("Pending"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val downloadManagerId: Long = -1L,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val state: DownloadState = DownloadState.PENDING,
    val localUri: String = "",
    val failureReason: String = "",
    val sourceHost: String = "",
    val supportsPauseResume: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

data class ScreenshotItem(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val isFullPage: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class SitePermissionPolicy(val id: String, val label: String) {
    ASK("ASK", "Ask first"),
    ALLOW("ALLOW", "Allow"),
    BLOCK("BLOCK", "Block");

    companion object {
        fun fromId(id: String?): SitePermissionPolicy =
            entries.firstOrNull { it.id == id } ?: ASK
    }
}

enum class SiteSettingCategory(
    val key: String,
    val title: String,
    val supportsAsk: Boolean,
    val defaultPolicy: SitePermissionPolicy,
    val supportedInWebView: Boolean,
    val description: String
) {
    LOCATION(
        key = "LOCATION",
        title = "Location",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = true,
        description = "Share precise device location when requested by websites"
    ),
    CAMERA(
        key = "CAMERA",
        title = "Camera",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = true,
        description = "Allow websites to capture video via device camera"
    ),
    MICROPHONE(
        key = "MICROPHONE",
        title = "Microphone",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = true,
        description = "Allow websites to record audio via microphone"
    ),
    NOTIFICATIONS(
        key = "NOTIFICATIONS",
        title = "Notifications",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = false,
        description = "Web Push notifications are not natively supported by Android WebView; browser & download notifications use Android notification settings"
    ),
    JAVASCRIPT(
        key = "JAVASCRIPT",
        title = "JavaScript",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.ALLOW,
        supportedInWebView = true,
        description = "Run interactive scripts and web applications"
    ),
    THIRD_PARTY_COOKIES(
        key = "THIRD_PARTY_COOKIES",
        title = "Third-Party Cookies",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.BLOCK,
        supportedInWebView = true,
        description = "Allow or block third-party cookies per website (master cookie toggle applies globally in Android WebView)"
    ),
    POPUPS_REDIRECTS(
        key = "POPUPS_REDIRECTS",
        title = "Pop-ups and Redirects",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.BLOCK,
        supportedInWebView = true,
        description = "Prevent unsolicited pop-up windows and forced redirects"
    ),
    BACKGROUND_SYNC(
        key = "BACKGROUND_SYNC",
        title = "Background Sync",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.BLOCK,
        supportedInWebView = false,
        description = "Background Sync API is not exposed by Android WebView"
    ),
    AUTOMATIC_DOWNLOADS(
        key = "AUTOMATIC_DOWNLOADS",
        title = "Automatic Downloads",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = true,
        description = "Control websites starting downloads automatically"
    ),
    SOUND(
        key = "SOUND",
        title = "Sound",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.ALLOW,
        supportedInWebView = true,
        description = "Mute or allow audio playback from websites"
    ),
    IMAGES(
        key = "IMAGES",
        title = "Images",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.ALLOW,
        supportedInWebView = true,
        description = "Load or block images on webpages"
    ),
    CLIPBOARD(
        key = "CLIPBOARD",
        title = "Clipboard",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = false,
        description = "Background clipboard read access is restricted by Android WebView"
    ),
    MOTION_SENSORS(
        key = "MOTION_SENSORS",
        title = "Motion Sensors",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.BLOCK,
        supportedInWebView = false,
        description = "Per-origin Motion Sensor callbacks are not exposed by Android WebView"
    ),
    USB_DEVICES(
        key = "USB_DEVICES",
        title = "USB Devices",
        supportsAsk = false,
        defaultPolicy = SitePermissionPolicy.BLOCK,
        supportedInWebView = false,
        description = "WebUSB is unsupported in Android WebView"
    ),
    PROTECTED_CONTENT(
        key = "PROTECTED_CONTENT",
        title = "Protected Content",
        supportsAsk = true,
        defaultPolicy = SitePermissionPolicy.ASK,
        supportedInWebView = true,
        description = "Allow protected media identifiers for DRM playback"
    )
}

data class ShortcutItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val iconType: String = "web",
    val sortOrder: Int = 0
)

data class SuggestionItem(
    val text: String,
    val url: String? = null,
    val subtitle: String? = null
)

data class ReadLaterItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val isRead: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

data class UserscriptItem(
    val id: String = UUID.randomUUID().toString(),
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

data class ClosedTabRecord(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val isDesktopMode: Boolean = true,
    val zoomPercent: Int = 100,
    val closedAt: Long = System.currentTimeMillis()
)

data class LinkContextTarget(
    val linkUrl: String? = null,
    val imageUrl: String? = null
)

data class SavedWebPageItem(
    val fileName: String,
    val filePath: String,
    val title: String,
    val sizeBytes: Long,
    val savedAtMs: Long
)

data class WebPageInfo(
    val title: String,
    val url: String,
    val host: String,
    val isHttps: Boolean,
    val sslErrorMessage: String?,
    val isDesktopMode: Boolean,
    val charset: String = "UTF-8",
    val description: String = "",
    val blockedCount: Int = 0,
    val adBlockEnabled: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val imagesEnabled: Boolean = true
)

data class PageSourceState(
    val url: String,
    val title: String,
    val htmlSource: String
)

enum class SearchShortcut(
    val keyword: String,
    val label: String,
    val urlTemplate: String
) {
    GOOGLE("@g", "Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("@ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    YOUTUBE("@yt", "YouTube", "https://www.youtube.com/results?search_query=%s"),
    WIKIPEDIA("@wiki", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s"),
    GITHUB("@gh", "GitHub", "https://github.com/search?q=%s"),
    BING("@b", "Bing", "https://www.bing.com/search?q=%s");

    companion object {
        fun matchKeyword(input: String): Pair<SearchShortcut, String>? {
            val trimmed = input.trim()
            val spaceIdx = trimmed.indexOf(' ')
            if (spaceIdx <= 0) return null
            val prefix = trimmed.substring(0, spaceIdx).lowercase()
            val query = trimmed.substring(spaceIdx + 1).trim()
            if (query.isEmpty()) return null
            val shortcut = entries.firstOrNull { it.keyword == prefix } ?: return null
            return shortcut to query
        }
    }
}
