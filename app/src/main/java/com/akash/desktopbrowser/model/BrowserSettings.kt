package com.akash.desktopbrowser.model

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System default"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class WebsiteDarkMode(val id: String, val label: String) {
    AUTO("auto", "Auto (follow app theme)"),
    ON("on", "Always Dark"),
    OFF("off", "Always Light");

    companion object {
        fun fromId(id: String?): WebsiteDarkMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AddressBarPosition(val id: String, val label: String) {
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom");

    companion object {
        fun fromId(id: String?): AddressBarPosition =
            entries.firstOrNull { it.id == id } ?: TOP
    }
}

enum class WallpaperScale(val id: String, val label: String) {
    COVER("cover", "Cover"),
    CONTAIN("contain", "Contain"),
    CENTER("center", "Center");

    companion object {
        fun fromId(id: String?): WallpaperScale =
            entries.firstOrNull { it.id == id } ?: COVER
    }
}

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val customSearchUrlTemplate: String = "",
    val homepageUrl: String = BrowserConstants.HOME_URL,
    val desktopModeDefault: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val amoledBlackEnabled: Boolean = false,
    val websiteDarkMode: WebsiteDarkMode = WebsiteDarkMode.AUTO,
    val scheduledDarkModeEnabled: Boolean = false,
    val darkScheduleStartHour: Int = 20,
    val darkScheduleEndHour: Int = 7,
    val isCompactWindowLayout: Boolean = false,
    val addressBarPosition: AddressBarPosition = AddressBarPosition.TOP,
    val fontSizeSp: Int = 16,
    val defaultZoomPercent: Int = 100,
    val loadImages: Boolean = true,
    val maxTabCount: Int = 8,
    val javaScriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val httpsOnlyModeEnabled: Boolean = true,
    val sendDntAndGpcHeaders: Boolean = true,
    val clearDataOnExit: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockTimeoutSeconds: Int = 60,
    val incognitoLockEnabled: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val blockPopupsAndRedirects: Boolean = true,
    val customFilterListUrls: String = "",
    val customAdBlockRules: String = "",
    val lastFilterListUpdateMs: Long = 0L,
    val webViewSoftwareRendering: Boolean = false,
    val showBookmarkBar: Boolean = true,
    val showHomepageShortcuts: Boolean = true,
    val showRecentlyVisited: Boolean = true,
    val homepageBackground: HomepageBackground = HomepageBackground.CLEAN_WHITE,
    val customBackgroundUrl: String = "",
    val wallpaperScale: WallpaperScale = WallpaperScale.COVER,
    val toolbarShowHome: Boolean = true,
    val toolbarShowBookmarks: Boolean = true,
    val toolbarShowDownloads: Boolean = true,
    val toolbarShowDesktopToggle: Boolean = true,
    val toolbarShowShield: Boolean = true,
    val gestureSwipeNavEnabled: Boolean = true,
    val gestureSwipeTabSwitchEnabled: Boolean = true,
    val gesturePullToRefreshEnabled: Boolean = true,
    val downloadLocationLabel: String = "Internal Storage / Downloads / AKASH Browser",
    val downloadOverWifiOnly: Boolean = false,
    val askBeforeDownloading: Boolean = false,
    val downloadNotificationsEnabled: Boolean = true,
    val preferredLanguageCode: String = "en",
    val soundEnabledGlobally: Boolean = true,
    val automaticDownloadsPolicy: SitePermissionPolicy = SitePermissionPolicy.ASK,
    val locationPermissionPolicy: SitePermissionPolicy = SitePermissionPolicy.ASK,
    val cameraPermissionPolicy: SitePermissionPolicy = SitePermissionPolicy.ASK,
    val microphonePermissionPolicy: SitePermissionPolicy = SitePermissionPolicy.ASK,
    val protectedContentPolicy: SitePermissionPolicy = SitePermissionPolicy.ASK
)
