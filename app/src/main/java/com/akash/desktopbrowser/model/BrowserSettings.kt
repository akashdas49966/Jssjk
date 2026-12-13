package com.akash.desktopbrowser.model

enum class AppThemeMode(val id: String, val label: String) {
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val homepageUrl: String = BrowserConstants.HOME_URL,
    val desktopModeDefault: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val fontSizeSp: Int = 16,
    val defaultZoomPercent: Int = 100,
    val maxTabCount: Int = 8,
    val javaScriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val showBookmarkBar: Boolean = true,
    val showHomepageShortcuts: Boolean = true,
    val showRecentlyVisited: Boolean = true,
    val homepageBackground: HomepageBackground = HomepageBackground.CLEAN_WHITE,
    val customBackgroundUrl: String = "",
    val downloadLocationLabel: String = "Internal Storage / Downloads (System Downloads)"
)
