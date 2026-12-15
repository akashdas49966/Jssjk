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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.model.WebsiteDarkMode
import com.akash.desktopbrowser.navigation.NavigationController
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserSettingsScreen(
    settings: BrowserSettings,
    filterLists: List<FilterListEntity>,
    isUpdatingFilters: Boolean,
    loadedFilterRuleCount: Int,
    onValidateCustomSearch: (String) -> CustomSearchValidation,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onUpdateFiltersNow: () -> Unit,
    onApplyCustomAdBlockRules: (String) -> Unit,
    onClearSiteData: (Boolean, Boolean, Boolean) -> Unit,
    onOpenClearBrowsingData: () -> Unit = {},
    onOpenSitePermissions: () -> Unit = {},
    onOpenUserscripts: () -> Unit = {},
    onOpenCustomizeHomepage: () -> Unit = {},
    onImportBookmarks: () -> Unit = {},
    onExportBookmarks: () -> Unit = {},
    onBackupSettings: () -> Unit = {},
    onRestoreSettings: () -> Unit = {},
    onTrimMemory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var customSearchDraft by remember(settings.customSearchUrlTemplate) {
        mutableStateOf(settings.customSearchUrlTemplate)
    }
    var customSearchError by remember { mutableStateOf<String?>(null) }
    var homepageDraft by remember(settings.homepageUrl) { mutableStateOf(settings.homepageUrl) }
    var customFilterUrlsDraft by remember(settings.customFilterListUrls) {
        mutableStateOf(settings.customFilterListUrls)
    }
    var customAdRulesDraft by remember(settings.customAdBlockRules) {
        mutableStateOf(settings.customAdBlockRules)
    }

    val previewUrl = remember(settings.searchEngine, customSearchDraft) {
        NavigationController.buildQuerySearchUrl(
            query = "android desktop browser",
            engine = settings.searchEngine,
            customSearchUrlTemplate = customSearchDraft
        )
    }

    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US) }
    val lastUpdatedLabel = if (settings.lastFilterListUpdateMs > 0L) {
        dateFormatter.format(Date(settings.lastFilterListUpdateMs))
    } else {
        stringResource(R.string.adblock_never_updated)
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to browser"
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // SECTION 1: SEARCH
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_search),
                    icon = Icons.Default.Search
                ) {
                    SearchEngine.entries.forEach { engine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(searchEngine = engine) }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.searchEngine == engine,
                                onClick = {
                                    onUpdateSettings { it.copy(searchEngine = engine) }
                                }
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
                        Spacer(Modifier.height(6.dp))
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
                                        is CustomSearchValidation.Invalid -> {
                                            customSearchError = res.errorMessage
                                        }
                                    }
                                }) {
                                    Text("Save")
                                }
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
                            Text(
                                text = stringResource(R.string.search_preview_label),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = previewUrl,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // SECTION 2: PRIVACY AND AD BLOCKING
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_privacy),
                    icon = AppIcons.Security()
                ) {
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.adblock_last_updated, lastUpdatedLabel),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Auto-updates every 7 days via WorkManager (Wi-Fi preferred)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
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

                    if (filterLists.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Cached Filter Lists:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            filterLists.forEach { list ->
                                Text(
                                    text = "• ${list.name} (${list.ruleCount} rules)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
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
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onApplyCustomAdBlockRules(customAdRulesDraft) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply Custom Rules")
                    }

                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "HTTPS-Only Mode",
                        subtitle = "Automatically upgrade http:// pages to HTTPS and warn before insecure fallback",
                        checked = settings.httpsOnlyModeEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(httpsOnlyModeEnabled = c) } },
                        switchModifier = Modifier.testTag("settings_https_only_switch")
                    )
                    SettingsToggleRow(
                        title = "Send Do Not Track & Global Privacy Control",
                        subtitle = "Attach DNT: 1 and Sec-GPC: 1 headers to outgoing requests",
                        checked = settings.sendDntAndGpcHeaders,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(sendDntAndGpcHeaders = c) } }
                    )
                    SettingsToggleRow(
                        title = "JavaScript",
                        subtitle = "Allow websites to execute interactive JavaScript",
                        checked = settings.javaScriptEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(javaScriptEnabled = c) } }
                    )
                    SettingsToggleRow(
                        title = "Cookies & Site Storage",
                        subtitle = "Keep sign-ins active across standard sessions",
                        checked = settings.cookiesEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(cookiesEnabled = c) } }
                    )
                    SettingsToggleRow(
                        title = "Third-Party Cookies",
                        subtitle = "Blocked by default across all tabs for stronger cross-site privacy",
                        checked = settings.thirdPartyCookiesEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(thirdPartyCookiesEnabled = c) } }
                    )
                    SettingsToggleRow(
                        title = "Google Safe Browsing",
                        subtitle = "Warn before dangerous or phishing pages",
                        checked = settings.safeBrowsingEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(safeBrowsingEnabled = c) } }
                    )
                    SettingsToggleRow(
                        title = "Clear Browsing Data on Exit",
                        subtitle = "Automatically clear history, cookies, cache, and site storage when exiting",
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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenSitePermissions, modifier = Modifier.weight(1f)) {
                            Text("Site Permissions", fontSize = 12.sp)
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
                    OutlinedButton(
                        onClick = { onClearSiteData(true, true, true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Quick Clear Cache & Cookies", fontSize = 12.sp)
                    }
                }

                // SECTION 3: PERFORMANCE & COMPATIBILITY
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_performance),
                    icon = AppIcons.Tune()
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_webview_compat_title),
                        subtitle = stringResource(R.string.settings_webview_compat_subtitle),
                        checked = settings.webViewSoftwareRendering,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(webViewSoftwareRendering = enabled) }
                        },
                        switchModifier = Modifier.testTag("webview_compat_rendering_switch")
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_trim_ram_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.settings_trim_ram_subtitle),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onTrimMemory,
                            modifier = Modifier.testTag("settings_trim_ram_button")
                        ) {
                            Text("Optimize", fontSize = 12.sp)
                        }
                    }
                }

                // SECTION 4: APPEARANCE
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_appearance),
                    icon = AppIcons.Palette()
                ) {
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

                    Text(
                        text = stringResource(R.string.theme_web_dark_mode),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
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
                        subtitle = "Automatically activate Dark Mode between ${settings.darkScheduleStartHour}:00 and ${settings.darkScheduleEndHour}:00",
                        checked = settings.scheduledDarkModeEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(scheduledDarkModeEnabled = c) } }
                    )

                    if (settings.scheduledDarkModeEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(darkScheduleStartHour = (it.darkScheduleStartHour + 1) % 24)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Start: ${settings.darkScheduleStartHour}:00", fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(darkScheduleEndHour = (it.darkScheduleEndHour + 1) % 24)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("End: ${settings.darkScheduleEndHour}:00", fontSize = 12.sp) }
                        }
                    }

                    OutlinedTextField(
                        value = homepageDraft,
                        onValueChange = { homepageDraft = it },
                        label = { Text("Homepage URL") },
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

                // SECTION 5: READING & WEB TOOLS
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_reading),
                    icon = AppIcons.TextFields()
                ) {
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
                            OutlinedButton(onClick = {
                                onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 2).coerceIn(12, 24)) }
                            }) { Text("-A", fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 2).coerceIn(12, 24)) }
                            }) { Text("+A", fontSize = 12.sp) }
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
                            OutlinedButton(onClick = {
                                onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent - 10).coerceIn(50, 200)) }
                            }) { Text("-", fontSize = 13.sp) }
                            OutlinedButton(onClick = {
                                onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent + 10).coerceIn(50, 200)) }
                            }) { Text("+", fontSize = 13.sp) }
                        }
                    }

                    SettingsToggleRow(
                        title = "Load Webpage Images",
                        subtitle = "Disable to save mobile data and speed up slow connections",
                        checked = settings.loadImages,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(loadImages = c) } },
                        switchModifier = Modifier.testTag("settings_load_images_switch")
                    )
                }

                // SECTION 6: TOOLBAR & GESTURES CUSTOMIZATION
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_customization),
                    icon = AppIcons.Swipe()
                ) {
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

                    HorizontalDivider()
                    Text("Toolbar Buttons", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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
                        onCheckedChange = { c ->
                            onUpdateSettings { it.copy(toolbarShowBookmarks = c, toolbarShowDownloads = c) }
                        }
                    )
                    SettingsToggleRow(
                        title = "Show PC / Mobile Toggle Pill",
                        subtitle = "Display quick User-Agent switch inside address bar",
                        checked = settings.toolbarShowDesktopToggle,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(toolbarShowDesktopToggle = c) } }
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

                    OutlinedButton(
                        onClick = onOpenCustomizeHomepage,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(AppIcons.Image(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Customize Homepage & Wallpaper", fontSize = 12.sp)
                    }
                }

                // SECTION 7: ADD-ONS, IMPORT & BACKUP
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_backup),
                    icon = AppIcons.Backup()
                ) {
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
                        OutlinedButton(
                            onClick = onImportBookmarks,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Import Bookmarks", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onExportBookmarks,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export HTML", fontSize = 12.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onBackupSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_backup_json_button")
                        ) {
                            Text("Backup Data", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onRestoreSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_json_button")
                        ) {
                            Text("Restore Backup", fontSize = 12.sp)
                        }
                    }
                }

                // SECTION 8: ABOUT
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_about),
                    icon = Icons.Default.Info
                ) {
                    Text(
                        text = "${BrowserConstants.APP_NAME} v${BrowserConstants.APP_VERSION}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Fast, lightweight Android Desktop Browser built with Kotlin, Jetpack Compose, built-in Ad & Tracker Blocker, HTTPS-Only protection, Incognito isolation, UserScripts, Reading Tools, Picture-in-Picture, and AMOLED Dark Mode.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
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
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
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
