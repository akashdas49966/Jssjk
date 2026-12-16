package com.akash.desktopbrowser.ui.components

import android.Manifest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.data.SiteControlEntity
import com.akash.desktopbrowser.data.SitePermissionEntity
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.model.SiteSettingCategory
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons

private enum class SiteSettingsTab {
    CATEGORIES,
    ALL_SITES
}

@Composable
fun SiteSettingsScreen(
    settings: BrowserSettings,
    knownSiteHosts: List<String>,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>,
    permanentlyDeniedAndroidPerms: Set<String> = emptySet(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onSetSitePermission: (host: String, permission: String, granted: Boolean) -> Unit,
    onRevokeSitePermission: (host: String, permission: String) -> Unit,
    onSetSiteAdBlock: (host: String, enabled: Boolean) -> Unit,
    onSetSiteJsOverride: (host: String, mode: String) -> Unit,
    onSetSiteImagesOverride: (host: String, mode: String) -> Unit,
    onSetSitePopupsOverride: (host: String, mode: String) -> Unit,
    onSetSiteSoundOverride: (host: String, mode: String) -> Unit,
    onSetSiteAutoDownloadsOverride: (host: String, mode: String) -> Unit,
    onSetSiteThirdPartyCookiesOverride: (host: String, mode: String) -> Unit = { _, _ -> },
    onSetSiteDarkOverride: (host: String, mode: String) -> Unit,
    onSetSiteDesktopOverride: (host: String, mode: String) -> Unit,
    onSetSiteInsecureOverride: (host: String, allow: Boolean) -> Unit,
    onClearSiteCookies: (host: String) -> Unit = {},
    onClearSiteData: (host: String) -> Unit = {},
    onClearBrowserCache: () -> Unit = {},
    onResetSite: (host: String) -> Unit,
    onClearAllPermissions: () -> Unit,
    onOpenAppSystemSettings: () -> Unit = {},
    onOpenAppNotificationSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(SiteSettingsTab.CATEGORIES) }
    var selectedCategory by remember { mutableStateOf<SiteSettingCategory?>(null) }
    var selectedHost by remember { mutableStateOf<String?>(null) }
    var siteSearchQuery by remember { mutableStateOf("") }

    BackHandler {
        when {
            selectedHost != null -> selectedHost = null
            selectedCategory != null -> selectedCategory = null
            else -> onDismiss()
        }
    }

    val allHosts = remember(knownSiteHosts, siteControls, sitePermissions) {
        (knownSiteHosts + siteControls.map { it.host } + sitePermissions.map { it.host })
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("site_settings_screen"),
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
                            when {
                                selectedHost != null -> selectedHost = null
                                selectedCategory != null -> selectedCategory = null
                                else -> onDismiss()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("site_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                selectedHost != null -> selectedHost!!
                                selectedCategory != null -> selectedCategory!!.title
                                else -> "Site Settings"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedHost != null) {
                            Text(
                                text = "https://${selectedHost}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (selectedHost == null && selectedCategory == null && sitePermissions.isNotEmpty()) {
                        TextButton(onClick = onClearAllPermissions) {
                            Text("Clear All", fontSize = 12.sp)
                        }
                    }
                }
            }

            when {
                selectedHost != null -> {
                    val host = selectedHost!!
                    SiteDetailView(
                        host = host,
                        control = siteControls.firstOrNull { it.host.equals(host, ignoreCase = true) },
                        permissions = sitePermissions.filter { it.host.equals(host, ignoreCase = true) },
                        onSetPermission = { perm, granted -> onSetSitePermission(host, perm, granted) },
                        onRevokePermission = { perm -> onRevokeSitePermission(host, perm) },
                        onSetAdBlock = { enabled -> onSetSiteAdBlock(host, enabled) },
                        onSetJsOverride = { mode -> onSetSiteJsOverride(host, mode) },
                        onSetImagesOverride = { mode -> onSetSiteImagesOverride(host, mode) },
                        onSetPopupsOverride = { mode -> onSetSitePopupsOverride(host, mode) },
                        onSetSoundOverride = { mode -> onSetSiteSoundOverride(host, mode) },
                        onSetAutoDownloadsOverride = { mode -> onSetSiteAutoDownloadsOverride(host, mode) },
                        onSetThirdPartyCookiesOverride = { mode -> onSetSiteThirdPartyCookiesOverride(host, mode) },
                        onSetDarkOverride = { mode -> onSetSiteDarkOverride(host, mode) },
                        onSetDesktopOverride = { mode -> onSetSiteDesktopOverride(host, mode) },
                        onSetInsecureOverride = { allow -> onSetSiteInsecureOverride(host, allow) },
                        onOpenAppNotificationSettings = onOpenAppNotificationSettings,
                        onClearCookies = { onClearSiteCookies(host) },
                        onClearSiteData = { onClearSiteData(host) },
                        onClearBrowserCache = onClearBrowserCache,
                        onResetSite = {
                            onResetSite(host)
                            selectedHost = null
                        }
                    )
                }

                selectedCategory != null -> {
                    val cat = selectedCategory!!
                    CategoryDetailView(
                        category = cat,
                        settings = settings,
                        siteControls = siteControls,
                        sitePermissions = sitePermissions,
                        permanentlyDeniedAndroidPerms = permanentlyDeniedAndroidPerms,
                        onUpdateSettings = onUpdateSettings,
                        onSetSitePermission = onSetSitePermission,
                        onRevokeSitePermission = onRevokeSitePermission,
                        onSetSiteJsOverride = onSetSiteJsOverride,
                        onSetSiteImagesOverride = onSetSiteImagesOverride,
                        onSetSitePopupsOverride = onSetSitePopupsOverride,
                        onSetSiteSoundOverride = onSetSiteSoundOverride,
                        onSetSiteAutoDownloadsOverride = onSetSiteAutoDownloadsOverride,
                        onSetSiteThirdPartyCookiesOverride = onSetSiteThirdPartyCookiesOverride,
                        onOpenAppSystemSettings = onOpenAppSystemSettings,
                        onOpenAppNotificationSettings = onOpenAppNotificationSettings,
                        onOpenSiteDetail = { host -> selectedHost = host }
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeTab == SiteSettingsTab.CATEGORIES,
                            onClick = { activeTab = SiteSettingsTab.CATEGORIES },
                            label = { Text("Permissions & Controls") },
                            modifier = Modifier.testTag("site_settings_tab_categories")
                        )
                        FilterChip(
                            selected = activeTab == SiteSettingsTab.ALL_SITES,
                            onClick = { activeTab = SiteSettingsTab.ALL_SITES },
                            label = { Text("All Sites (${allHosts.size})") },
                            modifier = Modifier.testTag("site_settings_tab_all_sites")
                        )
                    }

                    if (activeTab == SiteSettingsTab.CATEGORIES) {
                        CategoriesListView(
                            settings = settings,
                            siteControls = siteControls,
                            sitePermissions = sitePermissions,
                            allSitesCount = allHosts.size,
                            onSelectCategory = { selectedCategory = it },
                            onOpenAllSites = { activeTab = SiteSettingsTab.ALL_SITES }
                        )
                    } else {
                        AllSitesListView(
                            hosts = allHosts,
                            query = siteSearchQuery,
                            onQueryChange = { siteSearchQuery = it },
                            siteControls = siteControls,
                            sitePermissions = sitePermissions,
                            onSelectHost = { selectedHost = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesListView(
    settings: BrowserSettings,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>,
    allSitesCount: Int,
    onSelectCategory: (SiteSettingCategory) -> Unit,
    onOpenAllSites: () -> Unit
) {
    val supported = SiteSettingCategory.entries.filter { it.supportedInWebView }
    val unsupported = SiteSettingCategory.entries.filter { !it.supportedInWebView }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("site_categories_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAllSites)
                    .testTag("site_settings_all_sites_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.Apps(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("All Sites", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "Inspect per-site permissions & overrides ($allSitesCount domains)",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            Text(
                text = "Permissions & Content Controls",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
        }

        items(supported, key = { it.key }) { cat ->
            val summary = resolveCategoryStatusLabel(cat, settings, siteControls, sitePermissions)
            CategoryRowCard(
                category = cat,
                icon = categoryIcon(cat),
                statusLabel = summary,
                onClick = { onSelectCategory(cat) }
            )
        }

        item {
            Text(
                text = "Android WebView Platform Limits",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }

        items(unsupported, key = { it.key }) { cat ->
            CategoryRowCard(
                category = cat,
                icon = categoryIcon(cat),
                statusLabel = "WebView platform limited",
                onClick = { onSelectCategory(cat) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CategoryRowCard(
    category: SiteSettingCategory,
    icon: ImageVector,
    statusLabel: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("site_category_${category.key.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (category.supportedInWebView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(category.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = statusLabel,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!category.supportedInWebView) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Limited",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDetailView(
    category: SiteSettingCategory,
    settings: BrowserSettings,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>,
    permanentlyDeniedAndroidPerms: Set<String>,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onSetSitePermission: (host: String, permission: String, granted: Boolean) -> Unit,
    onRevokeSitePermission: (host: String, permission: String) -> Unit,
    onSetSiteJsOverride: (host: String, mode: String) -> Unit,
    onSetSiteImagesOverride: (host: String, mode: String) -> Unit,
    onSetSitePopupsOverride: (host: String, mode: String) -> Unit,
    onSetSiteSoundOverride: (host: String, mode: String) -> Unit,
    onSetSiteAutoDownloadsOverride: (host: String, mode: String) -> Unit,
    onSetSiteThirdPartyCookiesOverride: (host: String, mode: String) -> Unit,
    onOpenAppSystemSettings: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit,
    onOpenSiteDetail: (host: String) -> Unit
) {
    var exceptionHostInput by remember { mutableStateOf("") }
    var hostInputError by remember { mutableStateOf<String?>(null) }

    val requiredAndroidPerm = when (category) {
        SiteSettingCategory.LOCATION -> Manifest.permission.ACCESS_FINE_LOCATION
        SiteSettingCategory.CAMERA -> Manifest.permission.CAMERA
        SiteSettingCategory.MICROPHONE -> Manifest.permission.RECORD_AUDIO
        else -> null
    }
    val isPermanentlyDenied = requiredAndroidPerm != null && requiredAndroidPerm in permanentlyDeniedAndroidPerms

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = category.description,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.secondary
        )

        if (!category.supportedInWebView) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("webview_limitation_banner_${category.key.lowercase()}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Android WebView Platform Notice", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    Text(
                        text = category.description,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (category == SiteSettingCategory.NOTIFICATIONS) {
                        OutlinedButton(onClick = onOpenAppNotificationSettings) {
                            Text("Open Android Notification Settings", fontSize = 12.sp)
                        }
                    }
                }
            }
            return@Column
        }

        if (isPermanentlyDenied) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("permanent_denial_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Android System Permission Blocked", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Text(
                        text = "Android permission for ${category.title} was permanently denied. Enable it in System App Settings to allow sites to use it.",
                        fontSize = 12.sp
                    )
                    Button(onClick = onOpenAppSystemSettings) {
                        Text("Open Android App Settings", fontSize = 12.sp)
                    }
                }
            }
        }

        // Global Default Policy
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Default Behavior", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                val currentPolicy = currentGlobalPolicyForCategory(category, settings)
                val options = if (category.supportsAsk) {
                    listOf(SitePermissionPolicy.ASK, SitePermissionPolicy.ALLOW, SitePermissionPolicy.BLOCK)
                } else {
                    listOf(SitePermissionPolicy.ALLOW, SitePermissionPolicy.BLOCK)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { pol ->
                        FilterChip(
                            selected = currentPolicy == pol,
                            onClick = { applyGlobalPolicyForCategory(category, pol, onUpdateSettings) },
                            label = { Text(pol.label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("category_policy_${category.key.lowercase()}_${pol.id.lowercase()}")
                        )
                    }
                }
                if (category == SiteSettingCategory.THIRD_PARTY_COOKIES) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Accept Cookies (All Sites)", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "Master cookie toggle applies globally across Android WebView.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = settings.cookiesEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(cookiesEnabled = enabled) }
                            },
                            modifier = Modifier.testTag("global_cookies_switch")
                        )
                    }
                }
            }
        }

        // Add Site Exception
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Site Exception", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = exceptionHostInput,
                    onValueChange = {
                        exceptionHostInput = it
                        hostInputError = null
                    },
                    label = { Text("Domain (e.g. example.com)") },
                    isError = hostInputError != null,
                    supportingText = hostInputError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_site_exception_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val cleanHost = normalizeHostInput(exceptionHostInput)
                            if (cleanHost == null) {
                                hostInputError = "Enter a valid website domain"
                            } else {
                                applySiteCategoryException(
                                    category = category,
                                    host = cleanHost,
                                    allow = true,
                                    onSetSitePermission = onSetSitePermission,
                                    onSetSiteJsOverride = onSetSiteJsOverride,
                                    onSetSiteImagesOverride = onSetSiteImagesOverride,
                                    onSetSitePopupsOverride = onSetSitePopupsOverride,
                                    onSetSiteSoundOverride = onSetSiteSoundOverride,
                                    onSetSiteAutoDownloadsOverride = onSetSiteAutoDownloadsOverride,
                                    onSetSiteThirdPartyCookiesOverride = onSetSiteThirdPartyCookiesOverride
                                )
                                exceptionHostInput = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_site_exception_allow")
                    ) { Text("Allow", fontSize = 12.sp) }

                    OutlinedButton(
                        onClick = {
                            val cleanHost = normalizeHostInput(exceptionHostInput)
                            if (cleanHost == null) {
                                hostInputError = "Enter a valid website domain"
                            } else {
                                applySiteCategoryException(
                                    category = category,
                                    host = cleanHost,
                                    allow = false,
                                    onSetSitePermission = onSetSitePermission,
                                    onSetSiteJsOverride = onSetSiteJsOverride,
                                    onSetSiteImagesOverride = onSetSiteImagesOverride,
                                    onSetSitePopupsOverride = onSetSitePopupsOverride,
                                    onSetSiteSoundOverride = onSetSiteSoundOverride,
                                    onSetSiteAutoDownloadsOverride = onSetSiteAutoDownloadsOverride,
                                    onSetSiteThirdPartyCookiesOverride = onSetSiteThirdPartyCookiesOverride
                                )
                                exceptionHostInput = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_site_exception_block")
                    ) { Text("Block", fontSize = 12.sp) }
                }
            }
        }

        // Existing Exceptions
        val exceptions = collectCategoryExceptions(category, siteControls, sitePermissions)
        Text(
            text = "Site Exceptions (${exceptions.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        if (exceptions.isEmpty()) {
            Text(
                text = "No site-specific exceptions configured yet.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.secondary
            )
        } else {
            exceptions.forEach { (host, statusLabel, isAllowed) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSiteDetail(host) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(host, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = statusLabel,
                                fontSize = 11.5.sp,
                                color = if (isAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(
                            onClick = {
                                clearSiteCategoryException(
                                    category = category,
                                    host = host,
                                    onRevokeSitePermission = onRevokeSitePermission,
                                    onSetSiteJsOverride = onSetSiteJsOverride,
                                    onSetSiteImagesOverride = onSetSiteImagesOverride,
                                    onSetSitePopupsOverride = onSetSitePopupsOverride,
                                    onSetSiteSoundOverride = onSetSiteSoundOverride,
                                    onSetSiteAutoDownloadsOverride = onSetSiteAutoDownloadsOverride,
                                    onSetSiteThirdPartyCookiesOverride = onSetSiteThirdPartyCookiesOverride
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove exception for $host", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllSitesListView(
    hosts: List<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>,
    onSelectHost: (String) -> Unit
) {
    val filtered = remember(hosts, query) {
        if (query.isBlank()) hosts
        else hosts.filter { it.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search domains (e.g. wikipedia.org)", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("all_sites_search_input")
        )

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (hosts.isEmpty()) {
                        "Visited sites and domains with custom settings appear here."
                    } else {
                        "No domains match \"$query\"."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it }) { host ->
                    val permCount = sitePermissions.count { it.host.equals(host, ignoreCase = true) }
                    val ctrl = siteControls.firstOrNull { it.host.equals(host, ignoreCase = true) }
                    val overrideCount = permCount + countSiteControlOverrides(ctrl)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectHost(host) }
                            .testTag("all_sites_row_$host")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(host, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (overrideCount > 0) "$overrideCount custom settings / permissions" else "Using default settings",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SiteDetailView(
    host: String,
    control: SiteControlEntity?,
    permissions: List<SitePermissionEntity>,
    onSetPermission: (permission: String, granted: Boolean) -> Unit,
    onRevokePermission: (permission: String) -> Unit,
    onSetAdBlock: (Boolean) -> Unit,
    onSetJsOverride: (String) -> Unit,
    onSetImagesOverride: (String) -> Unit,
    onSetPopupsOverride: (String) -> Unit,
    onSetSoundOverride: (String) -> Unit,
    onSetAutoDownloadsOverride: (String) -> Unit,
    onSetThirdPartyCookiesOverride: (String) -> Unit,
    onSetDarkOverride: (String) -> Unit,
    onSetDesktopOverride: (String) -> Unit,
    onSetInsecureOverride: (Boolean) -> Unit,
    onOpenAppNotificationSettings: () -> Unit,
    onClearCookies: () -> Unit,
    onClearSiteData: () -> Unit,
    onClearBrowserCache: () -> Unit,
    onResetSite: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Permissions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        listOf(
            "LOCATION" to "Location",
            "CAMERA" to "Camera",
            "MICROPHONE" to "Microphone",
            "PROTECTED_CONTENT" to "Protected Content"
        ).forEach { (permKey, label) ->
            val current = permissions.firstOrNull { it.permission == permKey }
            val currentState = when (current?.granted) {
                true -> "ALLOW"
                false -> "BLOCK"
                null -> "ASK"
            }
            SiteTripleOverrideCard(
                title = label,
                options = listOf("ASK" to "Ask", "ALLOW" to "Allow", "BLOCK" to "Block"),
                selected = currentState,
                onSelect = { opt ->
                    when (opt) {
                        "ASK" -> onRevokePermission(permKey)
                        "ALLOW" -> onSetPermission(permKey, true)
                        "BLOCK" -> onSetPermission(permKey, false)
                    }
                }
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Notifications", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Android WebView does not expose Web Push notifications per website. Manage browser & download notifications in Android Settings.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedButton(
                    onClick = onOpenAppNotificationSettings,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("App Notification Settings", fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider()
        Text("Content & Privacy Controls", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

        SiteTripleOverrideCard(
            title = "JavaScript",
            options = listOf("AUTO" to "Default", "ALLOW" to "Allow", "BLOCK" to "Block"),
            selected = control?.javaScriptOverride ?: "AUTO",
            onSelect = onSetJsOverride
        )
        SiteTripleOverrideCard(
            title = "Third-Party Cookies",
            options = listOf("AUTO" to "Default", "ALLOW" to "Allow", "BLOCK" to "Block"),
            selected = control?.thirdPartyCookiesOverride ?: "AUTO",
            onSelect = onSetThirdPartyCookiesOverride
        )
        SiteTripleOverrideCard(
            title = "Images",
            options = listOf("AUTO" to "Default", "ALLOW" to "Allow", "BLOCK" to "Block"),
            selected = control?.loadImagesOverride ?: "AUTO",
            onSelect = onSetImagesOverride
        )
        SiteTripleOverrideCard(
            title = "Pop-ups & Redirects",
            options = listOf("AUTO" to "Default", "ALLOW" to "Allow", "BLOCK" to "Block"),
            selected = control?.popupsOverride ?: "AUTO",
            onSelect = onSetPopupsOverride
        )
        SiteTripleOverrideCard(
            title = "Sound",
            options = listOf("AUTO" to "Default", "ALLOW" to "Allow", "BLOCK" to "Mute"),
            selected = control?.soundOverride ?: "AUTO",
            onSelect = onSetSoundOverride
        )
        SiteTripleOverrideCard(
            title = "Automatic Downloads",
            options = listOf("AUTO" to "Default", "ASK" to "Ask", "ALLOW" to "Allow", "BLOCK" to "Block"),
            selected = control?.autoDownloadsOverride ?: "AUTO",
            onSelect = onSetAutoDownloadsOverride
        )
        SiteTripleOverrideCard(
            title = "View Mode",
            options = listOf("AUTO" to "Default", "DESKTOP" to "Desktop", "MOBILE" to "Mobile"),
            selected = control?.desktopModeOverride ?: "AUTO",
            onSelect = onSetDesktopOverride
        )
        SiteTripleOverrideCard(
            title = "Page Dark Mode",
            options = listOf("AUTO" to "Auto", "DARK" to "Dark", "LIGHT" to "Light"),
            selected = control?.darkModeOverride ?: "AUTO",
            onSelect = onSetDarkOverride
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Built-in Ad & Tracker Blocking", fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    Switch(checked = control?.adBlockEnabled ?: true, onCheckedChange = onSetAdBlock)
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow insecure mixed content", fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    Switch(checked = control?.allowInsecureContent ?: false, onCheckedChange = onSetInsecureOverride)
                }
            }
        }

        HorizontalDivider()
        Text("Storage & Data", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

        OutlinedButton(
            onClick = onClearCookies,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("clear_site_cookies_button")
        ) {
            Text("Clear Cookies for $host", fontSize = 12.5.sp)
        }

        OutlinedButton(
            onClick = onClearSiteData,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("clear_site_data_button")
        ) {
            Text("Clear All Site Data (Cookies, Storage & GPS)", fontSize = 12.5.sp)
        }

        OutlinedButton(
            onClick = onClearBrowserCache,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("clear_site_cache_button")
        ) {
            Text("Clear Shared Browser Cache", fontSize = 12.5.sp)
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { confirmReset = true },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("reset_site_button")
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reset Site Permissions & Settings")
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset $host?") },
            text = { Text("Reset all remembered permissions, site data, and overrides for $host back to browser defaults?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmReset = false
                        onResetSite()
                    },
                    modifier = Modifier.testTag("confirm_reset_site_button")
                ) { Text("Reset Site") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SiteTripleOverrideCard(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = selected == key,
                        onClick = { onSelect(key) },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun categoryIcon(cat: SiteSettingCategory): ImageVector = when (cat) {
    SiteSettingCategory.LOCATION -> AppIcons.OpenInNew()
    SiteSettingCategory.CAMERA -> AppIcons.Image()
    SiteSettingCategory.MICROPHONE -> AppIcons.Mic()
    SiteSettingCategory.NOTIFICATIONS -> AppIcons.ErrorOutline()
    SiteSettingCategory.JAVASCRIPT -> AppIcons.Code()
    SiteSettingCategory.THIRD_PARTY_COOKIES -> AppIcons.Security()
    SiteSettingCategory.POPUPS_REDIRECTS -> AppIcons.Block()
    SiteSettingCategory.AUTOMATIC_DOWNLOADS -> AppIcons.Download()
    SiteSettingCategory.SOUND -> AppIcons.Tune()
    SiteSettingCategory.IMAGES -> AppIcons.Image()
    SiteSettingCategory.PROTECTED_CONTENT -> AppIcons.Shield()
    else -> AppIcons.Security()
}

private fun resolveCategoryStatusLabel(
    category: SiteSettingCategory,
    settings: BrowserSettings,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>
): String {
    val policy = currentGlobalPolicyForCategory(category, settings)
    val count = collectCategoryExceptions(category, siteControls, sitePermissions).size
    return if (count > 0) "${policy.label} · $count exceptions" else policy.label
}

private fun currentGlobalPolicyForCategory(
    category: SiteSettingCategory,
    settings: BrowserSettings
): SitePermissionPolicy = when (category) {
    SiteSettingCategory.LOCATION -> settings.locationPermissionPolicy
    SiteSettingCategory.CAMERA -> settings.cameraPermissionPolicy
    SiteSettingCategory.MICROPHONE -> settings.microphonePermissionPolicy
    SiteSettingCategory.JAVASCRIPT -> if (settings.javaScriptEnabled) SitePermissionPolicy.ALLOW else SitePermissionPolicy.BLOCK
    SiteSettingCategory.THIRD_PARTY_COOKIES -> if (settings.thirdPartyCookiesEnabled) SitePermissionPolicy.ALLOW else SitePermissionPolicy.BLOCK
    SiteSettingCategory.POPUPS_REDIRECTS -> if (settings.blockPopupsAndRedirects) SitePermissionPolicy.BLOCK else SitePermissionPolicy.ALLOW
    SiteSettingCategory.AUTOMATIC_DOWNLOADS -> settings.automaticDownloadsPolicy
    SiteSettingCategory.SOUND -> if (settings.soundEnabledGlobally) SitePermissionPolicy.ALLOW else SitePermissionPolicy.BLOCK
    SiteSettingCategory.IMAGES -> if (settings.loadImages) SitePermissionPolicy.ALLOW else SitePermissionPolicy.BLOCK
    SiteSettingCategory.PROTECTED_CONTENT -> settings.protectedContentPolicy
    else -> category.defaultPolicy
}

private fun applyGlobalPolicyForCategory(
    category: SiteSettingCategory,
    policy: SitePermissionPolicy,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit
) {
    onUpdateSettings { s ->
        when (category) {
            SiteSettingCategory.LOCATION -> s.copy(locationPermissionPolicy = policy)
            SiteSettingCategory.CAMERA -> s.copy(cameraPermissionPolicy = policy)
            SiteSettingCategory.MICROPHONE -> s.copy(microphonePermissionPolicy = policy)
            SiteSettingCategory.JAVASCRIPT -> s.copy(javaScriptEnabled = policy == SitePermissionPolicy.ALLOW)
            SiteSettingCategory.THIRD_PARTY_COOKIES -> s.copy(thirdPartyCookiesEnabled = policy == SitePermissionPolicy.ALLOW)
            SiteSettingCategory.POPUPS_REDIRECTS -> s.copy(blockPopupsAndRedirects = policy == SitePermissionPolicy.BLOCK)
            SiteSettingCategory.AUTOMATIC_DOWNLOADS -> s.copy(automaticDownloadsPolicy = policy)
            SiteSettingCategory.SOUND -> s.copy(soundEnabledGlobally = policy == SitePermissionPolicy.ALLOW)
            SiteSettingCategory.IMAGES -> s.copy(loadImages = policy == SitePermissionPolicy.ALLOW)
            SiteSettingCategory.PROTECTED_CONTENT -> s.copy(protectedContentPolicy = policy)
            else -> s
        }
    }
}

private data class CategoryExceptionRow(
    val host: String,
    val statusLabel: String,
    val isAllowed: Boolean
)

private fun collectCategoryExceptions(
    category: SiteSettingCategory,
    siteControls: List<SiteControlEntity>,
    sitePermissions: List<SitePermissionEntity>
): List<CategoryExceptionRow> {
    return when (category) {
        SiteSettingCategory.LOCATION,
        SiteSettingCategory.CAMERA,
        SiteSettingCategory.MICROPHONE,
        SiteSettingCategory.PROTECTED_CONTENT -> {
            sitePermissions.filter { it.permission == category.key }
                .sortedBy { it.host }
                .map {
                    CategoryExceptionRow(
                        host = it.host,
                        statusLabel = if (it.granted) "Allowed" else "Blocked",
                        isAllowed = it.granted
                    )
                }
        }
        SiteSettingCategory.JAVASCRIPT -> siteControls.filter { it.javaScriptOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, if (it.javaScriptOverride == "ALLOW") "Allowed" else "Blocked", it.javaScriptOverride == "ALLOW")
        }
        SiteSettingCategory.THIRD_PARTY_COOKIES -> siteControls.filter { it.thirdPartyCookiesOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, if (it.thirdPartyCookiesOverride == "ALLOW") "Allowed" else "Blocked", it.thirdPartyCookiesOverride == "ALLOW")
        }
        SiteSettingCategory.IMAGES -> siteControls.filter { it.loadImagesOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, if (it.loadImagesOverride == "ALLOW") "Allowed" else "Blocked", it.loadImagesOverride == "ALLOW")
        }
        SiteSettingCategory.POPUPS_REDIRECTS -> siteControls.filter { it.popupsOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, if (it.popupsOverride == "ALLOW") "Allowed" else "Blocked", it.popupsOverride == "ALLOW")
        }
        SiteSettingCategory.SOUND -> siteControls.filter { it.soundOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, if (it.soundOverride == "ALLOW") "Allowed" else "Muted", it.soundOverride == "ALLOW")
        }
        SiteSettingCategory.AUTOMATIC_DOWNLOADS -> siteControls.filter { it.autoDownloadsOverride != "AUTO" }.map {
            CategoryExceptionRow(it.host, it.autoDownloadsOverride, it.autoDownloadsOverride == "ALLOW")
        }
        else -> emptyList()
    }
}

private fun applySiteCategoryException(
    category: SiteSettingCategory,
    host: String,
    allow: Boolean,
    onSetSitePermission: (host: String, permission: String, granted: Boolean) -> Unit,
    onSetSiteJsOverride: (host: String, mode: String) -> Unit,
    onSetSiteImagesOverride: (host: String, mode: String) -> Unit,
    onSetSitePopupsOverride: (host: String, mode: String) -> Unit,
    onSetSiteSoundOverride: (host: String, mode: String) -> Unit,
    onSetSiteAutoDownloadsOverride: (host: String, mode: String) -> Unit,
    onSetSiteThirdPartyCookiesOverride: (host: String, mode: String) -> Unit
) {
    val mode = if (allow) "ALLOW" else "BLOCK"
    when (category) {
        SiteSettingCategory.LOCATION,
        SiteSettingCategory.CAMERA,
        SiteSettingCategory.MICROPHONE,
        SiteSettingCategory.PROTECTED_CONTENT -> onSetSitePermission(host, category.key, allow)
        SiteSettingCategory.JAVASCRIPT -> onSetSiteJsOverride(host, mode)
        SiteSettingCategory.THIRD_PARTY_COOKIES -> onSetSiteThirdPartyCookiesOverride(host, mode)
        SiteSettingCategory.IMAGES -> onSetSiteImagesOverride(host, mode)
        SiteSettingCategory.POPUPS_REDIRECTS -> onSetSitePopupsOverride(host, mode)
        SiteSettingCategory.SOUND -> onSetSiteSoundOverride(host, mode)
        SiteSettingCategory.AUTOMATIC_DOWNLOADS -> onSetSiteAutoDownloadsOverride(host, mode)
        else -> Unit
    }
}

private fun clearSiteCategoryException(
    category: SiteSettingCategory,
    host: String,
    onRevokeSitePermission: (host: String, permission: String) -> Unit,
    onSetSiteJsOverride: (host: String, mode: String) -> Unit,
    onSetSiteImagesOverride: (host: String, mode: String) -> Unit,
    onSetSitePopupsOverride: (host: String, mode: String) -> Unit,
    onSetSiteSoundOverride: (host: String, mode: String) -> Unit,
    onSetSiteAutoDownloadsOverride: (host: String, mode: String) -> Unit,
    onSetSiteThirdPartyCookiesOverride: (host: String, mode: String) -> Unit
) {
    when (category) {
        SiteSettingCategory.LOCATION,
        SiteSettingCategory.CAMERA,
        SiteSettingCategory.MICROPHONE,
        SiteSettingCategory.PROTECTED_CONTENT -> onRevokeSitePermission(host, category.key)
        SiteSettingCategory.JAVASCRIPT -> onSetSiteJsOverride(host, "AUTO")
        SiteSettingCategory.THIRD_PARTY_COOKIES -> onSetSiteThirdPartyCookiesOverride(host, "AUTO")
        SiteSettingCategory.IMAGES -> onSetSiteImagesOverride(host, "AUTO")
        SiteSettingCategory.POPUPS_REDIRECTS -> onSetSitePopupsOverride(host, "AUTO")
        SiteSettingCategory.SOUND -> onSetSiteSoundOverride(host, "AUTO")
        SiteSettingCategory.AUTOMATIC_DOWNLOADS -> onSetSiteAutoDownloadsOverride(host, "AUTO")
        else -> Unit
    }
}

private fun countSiteControlOverrides(ctrl: SiteControlEntity?): Int {
    if (ctrl == null) return 0
    var count = 0
    if (!ctrl.adBlockEnabled) count++
    if (ctrl.darkModeOverride != "AUTO") count++
    if (ctrl.allowInsecureContent) count++
    if (ctrl.desktopModeOverride != "AUTO") count++
    if (ctrl.javaScriptOverride != "AUTO") count++
    if (ctrl.loadImagesOverride != "AUTO") count++
    if (ctrl.popupsOverride != "AUTO") count++
    if (ctrl.soundOverride != "AUTO") count++
    if (ctrl.autoDownloadsOverride != "AUTO") count++
    if (ctrl.thirdPartyCookiesOverride != "AUTO") count++
    return count
}

private fun normalizeHostInput(raw: String): String? {
    val trimmed = raw.trim().lowercase()
    if (trimmed.isEmpty() || ' ' in trimmed) return null
    val urlLike = if ("://" in trimmed) trimmed else "https://$trimmed"
    val extracted = SecurityUtils.extractHost(urlLike)
    return extracted.takeIf { it.isNotBlank() && '.' in it }
}
