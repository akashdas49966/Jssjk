package com.akash.desktopbrowser.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.data.CustomSearchValidation
import com.akash.desktopbrowser.data.FilterListEntity
import com.akash.desktopbrowser.data.StorageUsageSummary
import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.WebsiteDarkMode
import com.akash.desktopbrowser.navigation.NavigationController
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSubPage(
    val title: String,
    val isBasic: Boolean,
    val keywords: String
) {
    HOME("Settings", true, ""),
    SEARCH_ENGINE("Search Engine", true, "google duckduckgo bing custom template query"),
    HOMEPAGE("Homepage", true, "start page url home wallpaper shortcuts"),
    PRIVACY_SECURITY("Privacy and Security", true, "https safe browsing adblock cookies javascript lock tracker"),
    SAFETY_CHECK("Safety Check", true, "security audit status check protection"),
    DEFAULT_BROWSER("Default Browser", true, "default app links role"),
    AUTOFILL("Autofill and Passwords", true, "autofill passwords forms system"),
    TABS_GROUPS("Tabs and Tab Groups", false, "tab count desktop user agent bookmarks bar"),
    HOMEPAGE_CUSTOMIZATION("Homepage Customization", false, "wallpaper shortcuts recent visits scaling"),
    NOTIFICATIONS("Notifications", false, "download alerts system notifications"),
    APPEARANCE("Appearance", false, "theme dark mode amoled address bar top bottom toolbar hud layout popup customize visual editor"),
    ACCESSIBILITY("Accessibility & Reading", false, "font size zoom images software rendering gestures"),
    SITE_SETTINGS("Site Settings", false, "permissions location camera microphone javascript popups sound"),
    LANGUAGES("Languages", false, "accept-language locale translate"),
    DOWNLOADS("Downloads", false, "wifi only ask before save path location"),
    STORAGE("Storage Management", false, "cache saved pages disk memory ram"),
    ADDONS_BACKUP("Add-ons & Backup", false, "userscripts bookmarks import export backup restore"),
    ABOUT("About AKASH Browser", false, "version license features")
}

private val SUPPORTED_LANGUAGES = listOf(
    "en" to "English",
    "bn" to "Bengali (বাংলা)",
    "hi" to "Hindi (हिन्दी)",
    "es" to "Spanish (Español)",
    "fr" to "French (Français)",
    "de" to "German (Deutsch)",
    "ar" to "Arabic (العربية)",
    "ja" to "Japanese (日本語)",
    "pt" to "Portuguese (Português)",
    "id" to "Indonesian (Bahasa)"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserSettingsScreen(
    settings: BrowserSettings,
    filterLists: List<FilterListEntity>,
    isUpdatingFilters: Boolean,
    loadedFilterRuleCount: Int,
    storageUsage: StorageUsageSummary = StorageUsageSummary(),
    isDefaultBrowser: Boolean = false,
    onValidateCustomSearch: (String) -> CustomSearchValidation,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onUpdateFiltersNow: () -> Unit,
    onApplyCustomAdBlockRules: (String) -> Unit,
    onClearSiteData: (Boolean, Boolean, Boolean) -> Unit,
    onOpenClearBrowsingData: () -> Unit = {},
    onOpenSitePermissions: () -> Unit = {},
    onOpenUserscripts: () -> Unit = {},
    onOpenCustomizeHomepage: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onRequestDefaultBrowser: () -> Unit = {},
    onOpenAutofillSettings: () -> Unit = {},
    onOpenAppNotificationSettings: () -> Unit = {},
    onRefreshStorageUsage: () -> Unit = {},
    onImportBookmarks: () -> Unit = {},
    onExportBookmarks: () -> Unit = {},
    onBackupSettings: () -> Unit = {},
    onRestoreSettings: () -> Unit = {},
    onOpenHudStudio: () -> Unit = {},
    onOpenPopupEditor: () -> Unit = {},
    onTrimMemory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activePage by remember { mutableStateOf(SettingsSubPage.HOME) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler {
        if (activePage != SettingsSubPage.HOME) {
            activePage = SettingsSubPage.HOME
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(activePage) {
        if (activePage == SettingsSubPage.STORAGE) {
            onRefreshStorageUsage()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (activePage != SettingsSubPage.HOME) {
                                activePage = SettingsSubPage.HOME
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (activePage == SettingsSubPage.HOME) {
                            stringResource(R.string.settings_title)
                        } else {
                            activePage.title
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (activePage == SettingsSubPage.HOME) {
                SettingsMainHome(
                    settings = settings,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    isDefaultBrowser = isDefaultBrowser,
                    loadedFilterRuleCount = loadedFilterRuleCount,
                    onSelectPage = { target ->
                        when (target) {
                            SettingsSubPage.SITE_SETTINGS -> onOpenSitePermissions()
                            else -> activePage = target
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (activePage) {
                        SettingsSubPage.SEARCH_ENGINE -> SearchEngineSettingsPage(
                            settings = settings,
                            onValidateCustomSearch = onValidateCustomSearch,
                            onUpdateSettings = onUpdateSettings
                        )

                        SettingsSubPage.HOMEPAGE -> HomepageSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onOpenCustomizeHomepage = onOpenCustomizeHomepage
                        )

                        SettingsSubPage.PRIVACY_SECURITY -> PrivacySecuritySettingsPage(
                            settings = settings,
                            filterLists = filterLists,
                            isUpdatingFilters = isUpdatingFilters,
                            loadedFilterRuleCount = loadedFilterRuleCount,
                            onUpdateSettings = onUpdateSettings,
                            onUpdateFiltersNow = onUpdateFiltersNow,
                            onApplyCustomAdBlockRules = onApplyCustomAdBlockRules,
                            onClearSiteData = onClearSiteData,
                            onOpenClearBrowsingData = onOpenClearBrowsingData,
                            onOpenSitePermissions = onOpenSitePermissions
                        )

                        SettingsSubPage.SAFETY_CHECK -> SafetyCheckSettingsPage(
                            settings = settings,
                            loadedFilterRuleCount = loadedFilterRuleCount,
                            onUpdateSettings = onUpdateSettings,
                            onUpdateFiltersNow = onUpdateFiltersNow
                        )

                        SettingsSubPage.DEFAULT_BROWSER -> DefaultBrowserSettingsPage(
                            isDefaultBrowser = isDefaultBrowser,
                            onRequestDefaultBrowser = onRequestDefaultBrowser
                        )

                        SettingsSubPage.AUTOFILL -> AutofillSettingsPage(
                            onOpenAutofillSettings = onOpenAutofillSettings
                        )

                        SettingsSubPage.TABS_GROUPS -> TabsSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        SettingsSubPage.HOMEPAGE_CUSTOMIZATION -> HomepageCustomizationSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onOpenCustomizeHomepage = onOpenCustomizeHomepage
                        )

                        SettingsSubPage.NOTIFICATIONS -> NotificationsSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onOpenAppNotificationSettings = onOpenAppNotificationSettings
                        )

                        SettingsSubPage.APPEARANCE -> AppearanceSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onOpenHudStudio = onOpenHudStudio,
                            onOpenPopupEditor = onOpenPopupEditor
                        )

                        SettingsSubPage.ACCESSIBILITY -> AccessibilitySettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        SettingsSubPage.LANGUAGES -> LanguagesSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        SettingsSubPage.DOWNLOADS -> DownloadsSettingsPage(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onOpenDownloads = onOpenDownloads
                        )

                        SettingsSubPage.STORAGE -> StorageManagementSettingsPage(
                            storageUsage = storageUsage,
                            onRefreshStorageUsage = onRefreshStorageUsage,
                            onClearSiteData = onClearSiteData,
                            onTrimMemory = onTrimMemory
                        )

                        SettingsSubPage.ADDONS_BACKUP -> AddonsBackupSettingsPage(
                            onOpenUserscripts = onOpenUserscripts,
                            onImportBookmarks = onImportBookmarks,
                            onExportBookmarks = onExportBookmarks,
                            onBackupSettings = onBackupSettings,
                            onRestoreSettings = onRestoreSettings
                        )

                        SettingsSubPage.ABOUT -> AboutBrowserSettingsPage()

                        SettingsSubPage.HOME,
                        SettingsSubPage.SITE_SETTINGS -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMainHome(
    settings: BrowserSettings,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isDefaultBrowser: Boolean,
    loadedFilterRuleCount: Int,
    onSelectPage: (SettingsSubPage) -> Unit
) {
    val allEntries = remember {
        SettingsSubPage.entries.filter { it != SettingsSubPage.HOME }
    }
    val filtered = remember(searchQuery, allEntries) {
        val q = searchQuery.trim()
        if (q.isEmpty()) allEntries
        else allEntries.filter {
            it.title.contains(q, ignoreCase = true) || it.keywords.contains(q, ignoreCase = true)
        }
    }
    val basicItems = filtered.filter { it.isBasic }
    val advancedItems = filtered.filter { !it.isBasic }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search settings…", fontSize = 13.5.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_input")
        )

        if (filtered.isEmpty()) {
            Text(
                text = "No settings match \"$searchQuery\".",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            return@Column
        }

        if (basicItems.isNotEmpty()) {
            Text(
                text = "Basic",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
            basicItems.forEach { page ->
                SettingsNavRow(
                    icon = settingsIcon(page),
                    title = page.title,
                    subtitle = settingsSummary(page, settings, isDefaultBrowser, loadedFilterRuleCount),
                    testTag = "settings_row_${page.name.lowercase()}",
                    onClick = { onSelectPage(page) }
                )
            }
        }

        if (advancedItems.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Advanced",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
            advancedItems.forEach { page ->
                SettingsNavRow(
                    icon = settingsIcon(page),
                    title = page.title,
                    subtitle = settingsSummary(page, settings, isDefaultBrowser, loadedFilterRuleCount),
                    testTag = "settings_row_${page.name.lowercase()}",
                    onClick = { onSelectPage(page) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SearchEngineSettingsPage(
    settings: BrowserSettings,
    onValidateCustomSearch: (String) -> CustomSearchValidation,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit
) {
    var customSearchDraft by remember(settings.customSearchUrlTemplate) {
        mutableStateOf(settings.customSearchUrlTemplate)
    }
    var customSearchError by remember { mutableStateOf<String?>(null) }
    val previewUrl = remember(settings.searchEngine, customSearchDraft) {
        NavigationController.buildQuerySearchUrl(
            query = "android desktop browser",
            engine = settings.searchEngine,
            customSearchUrlTemplate = customSearchDraft
        )
    }

    SettingsSectionCard(title = stringResource(R.string.settings_section_search), icon = Icons.Default.Search) {
        SearchEngine.entries.forEach { engine ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateSettings { it.copy(searchEngine = engine) } }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = settings.searchEngine == engine,
                    onClick = { onUpdateSettings { it.copy(searchEngine = engine) } }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(engine.displayName, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    if (engine != SearchEngine.CUSTOM) {
                        Text(
                            text = engine.searchUrlTemplate,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (settings.searchEngine == SearchEngine.CUSTOM) {
            OutlinedTextField(
                value = customSearchDraft,
                onValueChange = {
                    customSearchDraft = it
                    customSearchError = when (val res = onValidateCustomSearch(it)) {
                        is CustomSearchValidation.Valid -> null
                        is CustomSearchValidation.Invalid -> res.errorMessage
                    }
                },
                label = { Text(stringResource(R.string.search_custom_template_label)) },
                placeholder = { Text("https://search.example.com/?q=%s") },
                isError = customSearchError != null,
                supportingText = {
                    if (customSearchError != null) {
                        Text(customSearchError!!, color = MaterialTheme.colorScheme.error)
                    }
                },
                singleLine = true,
                trailingIcon = {
                    TextButton(onClick = {
                        when (val res = onValidateCustomSearch(customSearchDraft)) {
                            is CustomSearchValidation.Valid -> {
                                customSearchError = null
                                onUpdateSettings {
                                    it.copy(
                                        searchEngine = SearchEngine.CUSTOM,
                                        customSearchUrlTemplate = res.template
                                    )
                                }
                            }
                            is CustomSearchValidation.Invalid -> customSearchError = res.errorMessage
                        }
                    }) { Text("Save") }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_search_template_input")
            )
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(stringResource(R.string.search_preview_label), fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                Text(previewUrl, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun HomepageSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenCustomizeHomepage: () -> Unit
) {
    var homepageDraft by remember(settings.homepageUrl) { mutableStateOf(settings.homepageUrl) }
    SettingsSectionCard(title = "Homepage URL", icon = Icons.Default.Home) {
        OutlinedTextField(
            value = homepageDraft,
            onValueChange = { homepageDraft = it },
            label = { Text("Start page URL") },
            singleLine = true,
            trailingIcon = {
                TextButton(onClick = {
                    onUpdateSettings {
                        it.copy(homepageUrl = homepageDraft.trim().ifBlank { BrowserConstants.HOME_URL })
                    }
                }) { Text("Set") }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.homepageUrl == BrowserConstants.HOME_URL,
                onClick = {
                    homepageDraft = BrowserConstants.HOME_URL
                    onUpdateSettings { it.copy(homepageUrl = BrowserConstants.HOME_URL) }
                },
                label = { Text("Built-in AKASH Home") }
            )
        }
        OutlinedButton(onClick = onOpenCustomizeHomepage, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Image(), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Customize Wallpaper & Homepage", fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacySecuritySettingsPage(
    settings: BrowserSettings,
    filterLists: List<FilterListEntity>,
    isUpdatingFilters: Boolean,
    loadedFilterRuleCount: Int,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onUpdateFiltersNow: () -> Unit,
    onApplyCustomAdBlockRules: (String) -> Unit,
    onClearSiteData: (Boolean, Boolean, Boolean) -> Unit,
    onOpenClearBrowsingData: () -> Unit,
    onOpenSitePermissions: () -> Unit
) {
    var customFilterUrlsDraft by remember(settings.customFilterListUrls) { mutableStateOf(settings.customFilterListUrls) }
    var customAdRulesDraft by remember(settings.customAdBlockRules) { mutableStateOf(settings.customAdBlockRules) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US) }
    val lastUpdatedLabel = if (settings.lastFilterListUpdateMs > 0L) {
        dateFormatter.format(Date(settings.lastFilterListUpdateMs))
    } else {
        stringResource(R.string.adblock_never_updated)
    }

    SettingsSectionCard(title = stringResource(R.string.settings_section_privacy), icon = AppIcons.Security()) {
        SettingsToggleRow(
            title = "HTTPS-Only Mode",
            subtitle = "Upgrade http:// pages to HTTPS and warn before insecure fallback",
            checked = settings.httpsOnlyModeEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(httpsOnlyModeEnabled = c) } },
            switchModifier = Modifier.testTag("settings_https_only_switch")
        )
        SettingsToggleRow(
            title = "Google Safe Browsing",
            subtitle = "Warn before dangerous or phishing pages",
            checked = settings.safeBrowsingEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(safeBrowsingEnabled = c) } }
        )
        SettingsToggleRow(
            title = stringResource(R.string.adblock_global_label),
            subtitle = "$loadedFilterRuleCount active rules compiled (requests, cosmetic CSS & hosts)",
            checked = settings.adBlockEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(adBlockEnabled = c) } }
        )
        SettingsToggleRow(
            title = stringResource(R.string.adblock_popups_redirects),
            subtitle = "Ignore unrequested window.open & rapid cross-origin redirects",
            checked = settings.blockPopupsAndRedirects,
            onCheckedChange = { c -> onUpdateSettings { it.copy(blockPopupsAndRedirects = c) } }
        )
        SettingsToggleRow(
            title = "Send Do Not Track & Global Privacy Control",
            subtitle = "Attach DNT: 1 and Sec-GPC: 1 headers to outgoing requests",
            checked = settings.sendDntAndGpcHeaders,
            onCheckedChange = { c -> onUpdateSettings { it.copy(sendDntAndGpcHeaders = c) } }
        )
        SettingsToggleRow(
            title = "Cookies & Site Storage",
            subtitle = "Keep sign-ins active across standard sessions",
            checked = settings.cookiesEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(cookiesEnabled = c) } }
        )
        SettingsToggleRow(
            title = "Third-Party Cookies",
            subtitle = "Blocked by default across all tabs for cross-site privacy",
            checked = settings.thirdPartyCookiesEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(thirdPartyCookiesEnabled = c) } }
        )
        SettingsToggleRow(
            title = "Clear Browsing Data on Exit",
            subtitle = "Automatically clear history, cookies, cache, and site storage on exit",
            checked = settings.clearDataOnExit,
            onCheckedChange = { c -> onUpdateSettings { it.copy(clearDataOnExit = c) } }
        )

        HorizontalDivider()
        SettingsToggleRow(
            title = "App Lock (Biometric / Screen Lock)",
            subtitle = "Require authentication after leaving the app and mask app switcher previews",
            checked = settings.appLockEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(appLockEnabled = c) } },
            switchModifier = Modifier.testTag("settings_app_lock_switch")
        )
        if (settings.appLockEnabled) {
            Text("Auto-lock timeout", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Immediately", 60 to "1 min", 300 to "5 min", 900 to "15 min").forEach { (secs, label) ->
                    FilterChip(
                        selected = settings.appLockTimeoutSeconds == secs,
                        onClick = { onUpdateSettings { it.copy(appLockTimeoutSeconds = secs) } },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
        }
        SettingsToggleRow(
            title = "Lock Incognito Tabs",
            subtitle = "Require biometric or device PIN when returning to Incognito tabs",
            checked = settings.incognitoLockEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(incognitoLockEnabled = c) } }
        )

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.adblock_last_updated, lastUpdatedLabel), fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                Text("Cached lists: ${filterLists.size}", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
            }
            Button(
                onClick = onUpdateFiltersNow,
                enabled = !isUpdatingFilters,
                modifier = Modifier.testTag("adblock_update_now_button")
            ) {
                if (isUpdatingFilters) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.adblock_updating), fontSize = 12.sp)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.adblock_update_now), fontSize = 12.sp)
                }
            }
        }

        OutlinedTextField(
            value = customFilterUrlsDraft,
            onValueChange = {
                customFilterUrlsDraft = it
                onUpdateSettings { s -> s.copy(customFilterListUrls = it) }
            },
            label = { Text("Custom Filter List URLs (one https:// URL per line)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = customAdRulesDraft,
            onValueChange = { customAdRulesDraft = it },
            label = { Text("Custom Ad-Block Rules (e.g. ||example.com^ or ##.ad-slot)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { onApplyCustomAdBlockRules(customAdRulesDraft) }, modifier = Modifier.fillMaxWidth()) {
            Text("Apply Custom Rules")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenSitePermissions, modifier = Modifier.weight(1f)) {
                Text("Site Settings", fontSize = 12.sp)
            }
            Button(
                onClick = onOpenClearBrowsingData,
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_clear_browsing_data_button")
            ) {
                Text("Clear Data…", fontSize = 12.sp)
            }
        }
        OutlinedButton(onClick = { onClearSiteData(true, true, true) }, modifier = Modifier.fillMaxWidth()) {
            Text("Quick Clear Cache & Cookies", fontSize = 12.sp)
        }
    }
}

@Composable
private fun SafetyCheckSettingsPage(
    settings: BrowserSettings,
    loadedFilterRuleCount: Int,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onUpdateFiltersNow: () -> Unit
) {
    var checkedTimestamp by remember { mutableStateOf<Long?>(null) }

    SettingsSectionCard(title = "Browser Safety Check", icon = AppIcons.VerifiedUser()) {
        Text(
            text = "Inspect real active security and privacy protections configured in AKASH Browser.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.secondary
        )

        Button(
            onClick = {
                checkedTimestamp = System.currentTimeMillis()
                onUpdateFiltersNow()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("safety_check_run_button")
        ) {
            Text("Check now")
        }

        if (checkedTimestamp != null) {
            Text(
                text = "Last checked just now",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        SafetyCheckRow(
            title = "Google Safe Browsing",
            ok = settings.safeBrowsingEnabled,
            okText = "Active protection against phishing & malware",
            warnText = "Disabled — enable Safe Browsing",
            actionLabel = if (!settings.safeBrowsingEnabled) "Enable" else null,
            onAction = { onUpdateSettings { it.copy(safeBrowsingEnabled = true) } }
        )
        SafetyCheckRow(
            title = "HTTPS-Only Mode",
            ok = settings.httpsOnlyModeEnabled,
            okText = "Upgrading HTTP sites to HTTPS",
            warnText = "Disabled — insecure connections load without warning",
            actionLabel = if (!settings.httpsOnlyModeEnabled) "Enable" else null,
            onAction = { onUpdateSettings { it.copy(httpsOnlyModeEnabled = true) } }
        )
        SafetyCheckRow(
            title = "Ad & Tracker Filter Rules",
            ok = settings.adBlockEnabled && loadedFilterRuleCount > 0,
            okText = "$loadedFilterRuleCount rules active",
            warnText = "Ad blocker disabled or filter list empty",
            actionLabel = if (!settings.adBlockEnabled) "Enable" else null,
            onAction = { onUpdateSettings { it.copy(adBlockEnabled = true) } }
        )
        SafetyCheckRow(
            title = "Third-Party Cookie Isolation",
            ok = !settings.thirdPartyCookiesEnabled,
            okText = "Blocked cross-site tracking cookies",
            warnText = "Third-party cookies allowed",
            actionLabel = if (settings.thirdPartyCookiesEnabled) "Block" else null,
            onAction = { onUpdateSettings { it.copy(thirdPartyCookiesEnabled = false) } }
        )
    }
}

@Composable
private fun SafetyCheckRow(
    title: String,
    ok: Boolean,
    okText: String,
    warnText: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (ok) AppIcons.VerifiedUser() else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (ok) okText else warnText,
                fontSize = 11.5.sp,
                color = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
        }
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun DefaultBrowserSettingsPage(
    isDefaultBrowser: Boolean,
    onRequestDefaultBrowser: () -> Unit
) {
    SettingsSectionCard(title = "Default Browser", icon = AppIcons.OpenInNew()) {
        Text(
            text = if (isDefaultBrowser) {
                "AKASH Desktop Browser is currently set as your default Android web browser."
            } else {
                "AKASH Desktop Browser is not currently the default browser for web links."
            },
            fontSize = 13.sp,
            color = if (isDefaultBrowser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
        )
        Button(
            onClick = onRequestDefaultBrowser,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("set_default_browser_button")
        ) {
            Text(if (isDefaultBrowser) "Manage Default App Setting" else "Set as Default Browser")
        }
    }
}

@Composable
private fun AutofillSettingsPage(onOpenAutofillSettings: () -> Unit) {
    SettingsSectionCard(title = "Autofill & System Passwords", icon = Icons.Default.Lock) {
        Text(
            text = "Web form autofill and saved credentials are handled directly by your Android System Autofill Provider (such as your device password manager) to keep credentials isolated in Android's encrypted OS service.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        Button(
            onClick = onOpenAutofillSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_android_autofill_button")
        ) {
            Text("Open Android Autofill Settings")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabsSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit
) {
    SettingsSectionCard(title = "Tabs & Desktop Workspace", icon = AppIcons.FilterNone()) {
        Text("Maximum Open Tabs (${settings.maxTabCount})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 8, 12, 16, 24).forEach { count ->
                FilterChip(
                    selected = settings.maxTabCount == count,
                    onClick = { onUpdateSettings { it.copy(maxTabCount = count) } },
                    label = { Text("$count tabs", fontSize = 12.sp) }
                )
            }
        }
        SettingsToggleRow(
            title = "Desktop User-Agent by Default",
            subtitle = "Identify browser as Desktop Chrome 132",
            checked = settings.desktopModeDefault,
            onCheckedChange = { c -> onUpdateSettings { it.copy(desktopModeDefault = c) } }
        )
        SettingsToggleRow(
            title = "Show Bookmarks Bar",
            subtitle = "Display quick desktop bookmarks under toolbar",
            checked = settings.showBookmarkBar,
            onCheckedChange = { c -> onUpdateSettings { it.copy(showBookmarkBar = c) } }
        )
    }
}

@Composable
private fun HomepageCustomizationSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenCustomizeHomepage: () -> Unit
) {
    SettingsSectionCard(title = "Homepage Customization", icon = AppIcons.Image()) {
        Text(
            text = "Current wallpaper style: ${settings.homepageBackground.label} (${settings.wallpaperScale.label})",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        SettingsToggleRow(
            title = "Show Quick Shortcuts",
            subtitle = "Display pinned shortcut tiles below homepage search bar",
            checked = settings.showHomepageShortcuts,
            onCheckedChange = { c -> onUpdateSettings { it.copy(showHomepageShortcuts = c) } }
        )
        SettingsToggleRow(
            title = "Show Recently Visited",
            subtitle = "Display recent pages on the New Tab page",
            checked = settings.showRecentlyVisited,
            onCheckedChange = { c -> onUpdateSettings { it.copy(showRecentlyVisited = c) } }
        )
        Button(
            onClick = onOpenCustomizeHomepage,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Open Wallpaper & Background Picker")
        }
    }
}

@Composable
private fun NotificationsSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenAppNotificationSettings: () -> Unit
) {
    SettingsSectionCard(title = "Browser Notifications", icon = AppIcons.ErrorOutline()) {
        SettingsToggleRow(
            title = "Download Progress & Completion Alerts",
            subtitle = "Show Android notifications for active and finished downloads",
            checked = settings.downloadNotificationsEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(downloadNotificationsEnabled = c) } },
            switchModifier = Modifier.testTag("settings_download_notifications_switch")
        )
        Text(
            text = "Note: Web Push notifications from websites are not natively supported by Android WebView.",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        OutlinedButton(
            onClick = onOpenAppNotificationSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Open Android Notification Settings")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenHudStudio: () -> Unit = {},
    onOpenPopupEditor: () -> Unit = {}
) {
    SettingsSectionCard(title = "UI Builder, HUD & Popups", icon = AppIcons.Palette()) {
        Text(
            text = "Customize every toolbar, search bar placement, layout preset, side panel, floating bar, and popup visually or with CSS/JSON.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        Button(
            onClick = onOpenHudStudio,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_hud_studio_button")
        ) {
            Text("Open UI & HUD Studio")
        }
        OutlinedButton(
            onClick = onOpenPopupEditor,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_popup_editor_button")
        ) {
            Text("Open Live Popup Visual Editor")
        }
    }

    SettingsSectionCard(title = stringResource(R.string.settings_section_appearance), icon = AppIcons.Palette()) {
        Text("App Theme", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                    label = { Text(mode.label, fontSize = 12.sp) }
                )
            }
        }
        SettingsToggleRow(
            title = stringResource(R.string.theme_amoled_black),
            subtitle = "Use pure #000000 black surfaces across browser chrome and menus",
            checked = settings.amoledBlackEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(amoledBlackEnabled = c) } }
        )
        Text(stringResource(R.string.theme_web_dark_mode), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WebsiteDarkMode.entries.forEach { wMode ->
                FilterChip(
                    selected = settings.websiteDarkMode == wMode,
                    onClick = { onUpdateSettings { it.copy(websiteDarkMode = wMode) } },
                    label = { Text(wMode.label, fontSize = 11.sp) }
                )
            }
        }
        SettingsToggleRow(
            title = stringResource(R.string.theme_scheduled_dark),
            subtitle = "Activate Dark Mode between ${settings.darkScheduleStartHour}:00 and ${settings.darkScheduleEndHour}:00",
            checked = settings.scheduledDarkModeEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(scheduledDarkModeEnabled = c) } }
        )
        if (settings.scheduledDarkModeEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUpdateSettings { it.copy(darkScheduleStartHour = (it.darkScheduleStartHour + 1) % 24) } },
                    modifier = Modifier.weight(1f)
                ) { Text("Start: ${settings.darkScheduleStartHour}:00", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = { onUpdateSettings { it.copy(darkScheduleEndHour = (it.darkScheduleEndHour + 1) % 24) } },
                    modifier = Modifier.weight(1f)
                ) { Text("End: ${settings.darkScheduleEndHour}:00", fontSize = 12.sp) }
            }
        }

        HorizontalDivider()
        Text("Address Bar Position", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddressBarPosition.entries.forEach { pos ->
                FilterChip(
                    selected = settings.addressBarPosition == pos,
                    onClick = { onUpdateSettings { it.copy(addressBarPosition = pos) } },
                    label = { Text(pos.label, fontSize = 12.sp) }
                )
            }
        }
        SettingsToggleRow(
            title = "Show Home Button",
            subtitle = "Display quick Home icon in toolbar",
            checked = settings.toolbarShowHome,
            onCheckedChange = { c -> onUpdateSettings { it.copy(toolbarShowHome = c) } }
        )
        SettingsToggleRow(
            title = "Show Site Shield Badge",
            subtitle = "Show ad & tracker counter badge on toolbar",
            checked = settings.toolbarShowShield,
            onCheckedChange = { c -> onUpdateSettings { it.copy(toolbarShowShield = c) } }
        )
        SettingsToggleRow(
            title = "Show Bookmarks & Downloads",
            subtitle = "Display Bookmarks and Downloads shortcuts in desktop toolbar",
            checked = settings.toolbarShowBookmarks && settings.toolbarShowDownloads,
            onCheckedChange = { c -> onUpdateSettings { it.copy(toolbarShowBookmarks = c, toolbarShowDownloads = c) } }
        )
        SettingsToggleRow(
            title = "Show PC / Mobile Toggle Pill",
            subtitle = "Display quick User-Agent switch inside address bar",
            checked = settings.toolbarShowDesktopToggle,
            onCheckedChange = { c -> onUpdateSettings { it.copy(toolbarShowDesktopToggle = c) } }
        )
    }
}

@Composable
private fun AccessibilitySettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit
) {
    SettingsSectionCard(title = stringResource(R.string.settings_section_reading), icon = AppIcons.TextFields()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Default Text Size", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("${settings.fontSizeSp}sp (12–24sp)", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 2).coerceIn(12, 24)) } }) { Text("-A", fontSize = 12.sp) }
                OutlinedButton(onClick = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 2).coerceIn(12, 24)) } }) { Text("+A", fontSize = 12.sp) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Default Page Zoom", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("${settings.defaultZoomPercent}%", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent - 10).coerceIn(50, 200)) } }) { Text("-", fontSize = 13.sp) }
                OutlinedButton(onClick = { onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent + 10).coerceIn(50, 200)) } }) { Text("+", fontSize = 13.sp) }
            }
        }

        SettingsToggleRow(
            title = "Load Webpage Images",
            subtitle = "Disable to save mobile data and speed up slow connections",
            checked = settings.loadImages,
            onCheckedChange = { c -> onUpdateSettings { it.copy(loadImages = c) } },
            switchModifier = Modifier.testTag("settings_load_images_switch")
        )
        SettingsToggleRow(
            title = stringResource(R.string.settings_webview_compat_title),
            subtitle = stringResource(R.string.settings_webview_compat_subtitle),
            checked = settings.webViewSoftwareRendering,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(webViewSoftwareRendering = enabled) } },
            switchModifier = Modifier.testTag("webview_compat_rendering_switch")
        )

        HorizontalDivider()
        Text("Gesture Controls", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        SettingsToggleRow(
            title = "Swipe Address Bar to Switch Tabs",
            subtitle = "Swipe left or right across the address bar to switch tabs",
            checked = settings.gestureSwipeTabSwitchEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(gestureSwipeTabSwitchEnabled = c) } }
        )
        SettingsToggleRow(
            title = "Edge Swipe Navigation",
            subtitle = "Swipe inward from left/right screen edge for Back & Forward",
            checked = settings.gestureSwipeNavEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(gestureSwipeNavEnabled = c) } }
        )
        SettingsToggleRow(
            title = "Pull-to-Refresh Handle",
            subtitle = "Drag down from the top edge of a webpage to reload",
            checked = settings.gesturePullToRefreshEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(gesturePullToRefreshEnabled = c) } }
        )
    }
}

@Composable
private fun LanguagesSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit
) {
    SettingsSectionCard(title = "Preferred Webpage Language", icon = AppIcons.Language()) {
        Text(
            text = "Sent in HTTP Accept-Language headers when loading websites.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        SUPPORTED_LANGUAGES.forEach { (code, name) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateSettings { it.copy(preferredLanguageCode = code) } }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = settings.preferredLanguageCode == code,
                    onClick = { onUpdateSettings { it.copy(preferredLanguageCode = code) } }
                )
                Text(name, fontSize = 13.5.sp)
            }
        }
    }
}

@Composable
private fun DownloadsSettingsPage(
    settings: BrowserSettings,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenDownloads: () -> Unit
) {
    SettingsSectionCard(title = "Download Preferences", icon = AppIcons.Download()) {
        Text("Download Folder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = settings.downloadLocationLabel,
                fontSize = 12.sp,
                modifier = Modifier.padding(10.dp)
            )
        }
        SettingsToggleRow(
            title = "Ask where / confirm before downloading",
            subtitle = "Prompt for confirmation before starting file downloads",
            checked = settings.askBeforeDownloading,
            onCheckedChange = { c -> onUpdateSettings { it.copy(askBeforeDownloading = c) } },
            switchModifier = Modifier.testTag("settings_ask_before_download_switch")
        )
        SettingsToggleRow(
            title = "Download over Wi-Fi only",
            subtitle = "Pause or block new downloads when using metered cellular data",
            checked = settings.downloadOverWifiOnly,
            onCheckedChange = { c -> onUpdateSettings { it.copy(downloadOverWifiOnly = c) } },
            switchModifier = Modifier.testTag("settings_wifi_only_download_switch")
        )
        SettingsToggleRow(
            title = "Show download notifications",
            subtitle = "Display live progress and completion alerts",
            checked = settings.downloadNotificationsEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(downloadNotificationsEnabled = c) } }
        )
        Button(
            onClick = onOpenDownloads,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Open Downloads Manager")
        }
    }
}

@Composable
private fun StorageManagementSettingsPage(
    storageUsage: StorageUsageSummary,
    onRefreshStorageUsage: () -> Unit,
    onClearSiteData: (Boolean, Boolean, Boolean) -> Unit,
    onTrimMemory: () -> Unit
) {
    val totalBytes = storageUsage.cacheBytes + storageUsage.savedPagesBytes + storageUsage.downloadsTempBytes
    SettingsSectionCard(title = "Storage & Memory", icon = AppIcons.Tune()) {
        StorageStatLine("Browser & WebView Cache", SecurityUtils.formatByteSize(storageUsage.cacheBytes))
        StorageStatLine(
            "Saved Offline Pages (${storageUsage.savedPagesCount})",
            SecurityUtils.formatByteSize(storageUsage.savedPagesBytes)
        )
        StorageStatLine("Paused Partial Downloads (.part)", SecurityUtils.formatByteSize(storageUsage.downloadsTempBytes))
        HorizontalDivider()
        StorageStatLine("Total Browser Data", SecurityUtils.formatByteSize(totalBytes))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    onClearSiteData(false, true, false)
                    onRefreshStorageUsage()
                },
                modifier = Modifier.weight(1f)
            ) { Text("Clear Cache", fontSize = 12.sp) }

            Button(
                onClick = {
                    onClearSiteData(true, true, true)
                    onRefreshStorageUsage()
                },
                modifier = Modifier.weight(1f)
            ) { Text("Clear All Site Data", fontSize = 12.sp) }
        }
        OutlinedButton(
            onClick = onTrimMemory,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_trim_ram_button")
        ) {
            Text("Suspend Inactive Background Tabs (Free RAM)", fontSize = 12.sp)
        }
    }
}

@Composable
private fun StorageStatLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddonsBackupSettingsPage(
    onOpenUserscripts: () -> Unit,
    onImportBookmarks: () -> Unit,
    onExportBookmarks: () -> Unit,
    onBackupSettings: () -> Unit,
    onRestoreSettings: () -> Unit
) {
    SettingsSectionCard(title = stringResource(R.string.settings_section_backup), icon = AppIcons.Backup()) {
        OutlinedButton(
            onClick = onOpenUserscripts,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_open_userscripts_button")
        ) {
            Icon(AppIcons.Extension(), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Manage UserScripts (.user.js)", fontSize = 12.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onImportBookmarks, modifier = Modifier.weight(1f)) {
                Text("Import Bookmarks", fontSize = 12.sp)
            }
            OutlinedButton(onClick = onExportBookmarks, modifier = Modifier.weight(1f)) {
                Text("Export HTML", fontSize = 12.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onBackupSettings,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_backup_json_button")
            ) { Text("Backup Data", fontSize = 12.sp) }
            OutlinedButton(
                onClick = onRestoreSettings,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_restore_json_button")
            ) { Text("Restore Backup", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun AboutBrowserSettingsPage() {
    SettingsSectionCard(title = stringResource(R.string.settings_section_about), icon = Icons.Default.Info) {
        Text(
            text = "${BrowserConstants.APP_NAME} v${BrowserConstants.APP_VERSION}",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(
            text = "Fast, lightweight Android Desktop Browser built with Kotlin, Jetpack Compose, built-in Ad & Tracker Blocker, HTTPS-Only protection, Incognito isolation, streaming Download Manager, MediaStore Screenshot Studio, UserScripts, Reading Tools, Picture-in-Picture, and AMOLED Dark Mode.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun settingsIcon(page: SettingsSubPage): ImageVector = when (page) {
    SettingsSubPage.SEARCH_ENGINE -> Icons.Default.Search
    SettingsSubPage.HOMEPAGE -> Icons.Default.Home
    SettingsSubPage.PRIVACY_SECURITY -> AppIcons.Security()
    SettingsSubPage.SAFETY_CHECK -> AppIcons.VerifiedUser()
    SettingsSubPage.DEFAULT_BROWSER -> AppIcons.OpenInNew()
    SettingsSubPage.AUTOFILL -> Icons.Default.Lock
    SettingsSubPage.TABS_GROUPS -> AppIcons.FilterNone()
    SettingsSubPage.HOMEPAGE_CUSTOMIZATION -> AppIcons.Image()
    SettingsSubPage.NOTIFICATIONS -> AppIcons.ErrorOutline()
    SettingsSubPage.APPEARANCE -> AppIcons.Palette()
    SettingsSubPage.ACCESSIBILITY -> AppIcons.TextFields()
    SettingsSubPage.SITE_SETTINGS -> AppIcons.Shield()
    SettingsSubPage.LANGUAGES -> AppIcons.Language()
    SettingsSubPage.DOWNLOADS -> AppIcons.Download()
    SettingsSubPage.STORAGE -> AppIcons.Tune()
    SettingsSubPage.ADDONS_BACKUP -> AppIcons.Backup()
    SettingsSubPage.ABOUT, SettingsSubPage.HOME -> Icons.Default.Info
}

private fun settingsSummary(
    page: SettingsSubPage,
    settings: BrowserSettings,
    isDefaultBrowser: Boolean,
    loadedFilterRuleCount: Int
): String = when (page) {
    SettingsSubPage.SEARCH_ENGINE -> settings.searchEngine.displayName
    SettingsSubPage.HOMEPAGE -> if (settings.homepageUrl == BrowserConstants.HOME_URL) "AKASH Desktop Home" else settings.homepageUrl
    SettingsSubPage.PRIVACY_SECURITY -> "HTTPS-Only ${if (settings.httpsOnlyModeEnabled) "On" else "Off"} · $loadedFilterRuleCount filter rules"
    SettingsSubPage.SAFETY_CHECK -> "Audit Safe Browsing, HTTPS & Tracker Blocker"
    SettingsSubPage.DEFAULT_BROWSER -> if (isDefaultBrowser) "Set as default browser" else "Not set as default"
    SettingsSubPage.AUTOFILL -> "Android System Autofill & Passwords"
    SettingsSubPage.TABS_GROUPS -> "Max ${settings.maxTabCount} tabs · ${if (settings.desktopModeDefault) "Desktop" else "Mobile"} default"
    SettingsSubPage.HOMEPAGE_CUSTOMIZATION -> "${settings.homepageBackground.label} · ${settings.wallpaperScale.label}"
    SettingsSubPage.NOTIFICATIONS -> if (settings.downloadNotificationsEnabled) "Download alerts enabled" else "Muted"
    SettingsSubPage.APPEARANCE -> "${settings.themeMode.label} · Address bar: ${settings.addressBarPosition.label}"
    SettingsSubPage.ACCESSIBILITY -> "${settings.fontSizeSp}sp text · ${settings.defaultZoomPercent}% zoom"
    SettingsSubPage.SITE_SETTINGS -> "Location, Camera, Microphone, JS, Pop-ups, Sound, All Sites"
    SettingsSubPage.LANGUAGES -> SUPPORTED_LANGUAGES.firstOrNull { it.first == settings.preferredLanguageCode }?.second ?: settings.preferredLanguageCode
    SettingsSubPage.DOWNLOADS -> if (settings.downloadOverWifiOnly) "Wi-Fi only · AKASH Browser" else "Downloads / AKASH Browser"
    SettingsSubPage.STORAGE -> "Inspect cache, saved pages & RAM"
    SettingsSubPage.ADDONS_BACKUP -> "UserScripts, Bookmarks HTML & JSON Backup"
    SettingsSubPage.ABOUT, SettingsSubPage.HOME -> "Version ${BrowserConstants.APP_VERSION}"
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = switchModifier
        )
    }
}
