package com.akash.desktopbrowser.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.browserSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "akash_browser_settings"
)

class BrowserSettingsDataStore(context: Context) {

    private val dataStore = context.applicationContext.browserSettingsDataStore

    val settingsFlow: Flow<BrowserSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }
        .map { prefs ->
            BrowserSettings(
                searchEngine = SearchEngine.fromId(prefs[KEY_SEARCH_ENGINE]),
                homepageUrl = prefs[KEY_HOMEPAGE_URL] ?: BrowserConstants.HOME_URL,
                desktopModeDefault = prefs[KEY_DESKTOP_DEFAULT] ?: true,
                themeMode = AppThemeMode.fromId(prefs[KEY_THEME_MODE]),
                fontSizeSp = (prefs[KEY_FONT_SIZE] ?: 16).coerceIn(12, 24),
                defaultZoomPercent = (prefs[KEY_ZOOM_PERCENT] ?: 100).coerceIn(50, 200),
                maxTabCount = (prefs[KEY_MAX_TABS] ?: 8).coerceIn(4, 16),
                javaScriptEnabled = prefs[KEY_JAVASCRIPT] ?: true,
                cookiesEnabled = prefs[KEY_COOKIES] ?: true,
                thirdPartyCookiesEnabled = prefs[KEY_THIRD_PARTY_COOKIES] ?: true,
                safeBrowsingEnabled = prefs[KEY_SAFE_BROWSING] ?: true,
                adBlockEnabled = prefs[KEY_AD_BLOCK] ?: true,
                showBookmarkBar = prefs[KEY_SHOW_BOOKMARK_BAR] ?: true,
                showHomepageShortcuts = prefs[KEY_SHOW_SHORTCUTS] ?: true,
                showRecentlyVisited = prefs[KEY_SHOW_RECENTS] ?: true,
                homepageBackground = HomepageBackground.fromId(prefs[KEY_HOMEPAGE_BG]),
                customBackgroundUrl = prefs[KEY_CUSTOM_BG_URL] ?: ""
            )
        }

    suspend fun updateSettings(settings: BrowserSettings) {
        dataStore.edit { prefs ->
            prefs[KEY_SEARCH_ENGINE] = settings.searchEngine.id
            prefs[KEY_HOMEPAGE_URL] = settings.homepageUrl
            prefs[KEY_DESKTOP_DEFAULT] = settings.desktopModeDefault
            prefs[KEY_THEME_MODE] = settings.themeMode.id
            prefs[KEY_FONT_SIZE] = settings.fontSizeSp.coerceIn(12, 24)
            prefs[KEY_ZOOM_PERCENT] = settings.defaultZoomPercent.coerceIn(50, 200)
            prefs[KEY_MAX_TABS] = settings.maxTabCount.coerceIn(4, 16)
            prefs[KEY_JAVASCRIPT] = settings.javaScriptEnabled
            prefs[KEY_COOKIES] = settings.cookiesEnabled
            prefs[KEY_THIRD_PARTY_COOKIES] = settings.thirdPartyCookiesEnabled
            prefs[KEY_SAFE_BROWSING] = settings.safeBrowsingEnabled
            prefs[KEY_AD_BLOCK] = settings.adBlockEnabled
            prefs[KEY_SHOW_BOOKMARK_BAR] = settings.showBookmarkBar
            prefs[KEY_SHOW_SHORTCUTS] = settings.showHomepageShortcuts
            prefs[KEY_SHOW_RECENTS] = settings.showRecentlyVisited
            prefs[KEY_HOMEPAGE_BG] = settings.homepageBackground.id
            prefs[KEY_CUSTOM_BG_URL] = settings.customBackgroundUrl
        }
    }

    companion object {
        private val KEY_SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val KEY_HOMEPAGE_URL = stringPreferencesKey("homepage_url")
        private val KEY_DESKTOP_DEFAULT = booleanPreferencesKey("desktop_mode_default")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_FONT_SIZE = intPreferencesKey("font_size_sp")
        private val KEY_ZOOM_PERCENT = intPreferencesKey("default_zoom_percent")
        private val KEY_MAX_TABS = intPreferencesKey("max_tab_count")
        private val KEY_JAVASCRIPT = booleanPreferencesKey("javascript_enabled")
        private val KEY_COOKIES = booleanPreferencesKey("cookies_enabled")
        private val KEY_THIRD_PARTY_COOKIES = booleanPreferencesKey("third_party_cookies")
        private val KEY_SAFE_BROWSING = booleanPreferencesKey("safe_browsing_enabled")
        private val KEY_AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        private val KEY_SHOW_BOOKMARK_BAR = booleanPreferencesKey("show_bookmark_bar")
        private val KEY_SHOW_SHORTCUTS = booleanPreferencesKey("show_homepage_shortcuts")
        private val KEY_SHOW_RECENTS = booleanPreferencesKey("show_recently_visited")
        private val KEY_HOMEPAGE_BG = stringPreferencesKey("homepage_bg")
        private val KEY_CUSTOM_BG_URL = stringPreferencesKey("custom_bg_url")
    }
}
