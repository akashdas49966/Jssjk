package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.ActionPlacement
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.hud.ui.hudActionIcon
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import com.example.R

@Composable
fun BrowserToolbar(
    activeTab: BrowserTab?,
    addressInput: String,
    searchEngineName: String,
    isBookmarked: Boolean,
    isCompactChrome: Boolean,
    isFullscreen: Boolean,
    themeMode: AppThemeMode,
    blockedCount: Int,
    adBlockActiveForSite: Boolean,
    suggestions: List<SuggestionItem>,
    showSuggestions: Boolean,
    addressFocusRequester: FocusRequester,
    settings: BrowserSettings = BrowserSettings(),
    isBottomBar: Boolean = false,
    hasRecentlyClosedTab: Boolean = false,
    readLaterUnreadCount: Int = 0,
    onSwipeNextTab: () -> Unit = {},
    onSwipePrevTab: () -> Unit = {},
    onBack: () -> Unit,
    onForward: () -> Unit,
    onRefreshOrStop: () -> Unit,
    onHome: () -> Unit,
    onAddressChange: (String) -> Unit,
    onAddressSubmit: (String) -> Unit,
    onSuggestionSelected: (SuggestionItem) -> Unit,
    onDismissSuggestions: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onNewTab: () -> Unit,
    onOpenIncognitoTab: () -> Unit,
    onReopenClosedTab: () -> Unit = {},
    onOpenTabSwitcher: () -> Unit = {},
    onOpenSiteControls: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenReadLater: () -> Unit = {},
    onAddToReadLater: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSavedPages: () -> Unit = {},
    onSavePageOffline: () -> Unit = {},
    onOpenFindInPage: () -> Unit = {},
    onOpenTranslatePage: () -> Unit = {},
    onFontSizeSmaller: () -> Unit = {},
    onFontSizeLarger: () -> Unit = {},
    onToggleLoadImages: () -> Unit = {},
    onViewPageSource: () -> Unit = {},
    onOpenWebpageInfo: () -> Unit = {},
    onOpenScreenshots: () -> Unit = {},
    onOpenUserscripts: () -> Unit = {},
    onSharePage: () -> Unit = {},
    onCopyLink: () -> Unit = {},
    onPrintPage: () -> Unit = {},
    onOpenExternalApp: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onFullscreenToggle: () -> Unit,
    onEnterPipMode: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onSecurityBadgeClick: () -> Unit,
    onOpenHudStudio: () -> Unit = {},
    onOpenPopupEditor: () -> Unit = {},
    onVoiceSearch: () -> Unit = {},
    onCycleSearchEngine: () -> Unit = {},
    hideIntegratedAddressBar: Boolean = false,
    onInvokeExtraAction: (HudActionId) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val hudProfile = LocalHudProfile.current
    val workspace = LocalHudWorkspace.current
    val tbConfig = hudProfile.toolbar(if (isBottomBar) HudTargetId.BOTTOM_TOOLBAR else HudTargetId.TOP_TOOLBAR)
    val menuPopup = hudProfile.popup(HudPopupId.MAIN_MENU)
    var overflowExpanded by remember { mutableStateOf(false) }
    var moreToolsExpanded by remember(menuPopup.expandSecondarySection) {
        mutableStateOf(menuPopup.expandSecondarySection)
    }

    val canGoBack = activeTab?.canGoBack == true ||
        (activeTab?.url != null && activeTab.url != BrowserConstants.HOME_URL)
    val canGoForward = activeTab?.canGoForward == true
    val isDesktopMode = activeTab?.isDesktopMode ?: true
    val isLoading = activeTab?.isLoading == true
    val zoomPercent = activeTab?.zoomPercent ?: 100
    val isWebPage = activeTab?.url != null && activeTab.url != BrowserConstants.HOME_URL

    val toolbarBg = HudLayoutGeometry.parseHexColorOrNull(tbConfig.backgroundHex, workspace.themeVariables)
        ?: palette.toolbarBackground
    val toolbarBorder = HudLayoutGeometry.parseHexColorOrNull(tbConfig.borderHex, workspace.themeVariables)
    val toolbarHeight = tbConfig.heightDp.coerceIn(36, 84).dp
    val placementTarget = if (isBottomBar) ActionPlacement.TOOLBAR_BOTTOM else ActionPlacement.TOOLBAR_TOP
    val coreBuiltInIds = setOf(
        HudActionId.BACK,
        HudActionId.FORWARD,
        HudActionId.RELOAD,
        HudActionId.HOME,
        HudActionId.SHIELD,
        HudActionId.BOOKMARKS,
        HudActionId.DOWNLOADS
    )
    val extraPinnedActions = remember(hudProfile.actions, placementTarget) {
        hudProfile.actionsFor(placementTarget).filter { it.id !in coreBuiltInIds }
    }

    Surface(
        shape = RoundedCornerShape(tbConfig.cornerRadiusDp.dp),
        color = toolbarBg,
        shadowElevation = tbConfig.elevationDp.dp,
        border = if (tbConfig.borderWidthDp > 0f && toolbarBorder != null) {
            BorderStroke(tbConfig.borderWidthDp.dp, toolbarBorder)
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth((tbConfig.widthPercent / 100f).coerceIn(0.4f, 1f))
            .alpha(tbConfig.opacity)
    ) {
        Column {
            if (isBottomBar) {
                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = palette.accentBlue,
                        trackColor = palette.dividerColor.copy(alpha = 0.25f)
                    )
                } else {
                    HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.7f))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(toolbarHeight)
                    .padding(horizontal = tbConfig.paddingDp.coerceIn(2, 20).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isCompactChrome) {
                    ToolbarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                        enabled = canGoBack,
                        testTag = "nav_back_button",
                        onClick = onBack
                    )
                    ToolbarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.nav_forward),
                        enabled = canGoForward,
                        testTag = "nav_forward_button",
                        onClick = onForward
                    )
                    ToolbarIconButton(
                        icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = stringResource(if (isLoading) R.string.nav_stop else R.string.nav_reload),
                        enabled = true,
                        testTag = "nav_reload_button",
                        onClick = onRefreshOrStop
                    )
                    if (settings.toolbarShowHome) {
                        ToolbarIconButton(
                            icon = Icons.Default.Home,
                            contentDescription = stringResource(R.string.nav_home),
                            enabled = true,
                            testTag = "nav_home_button",
                            onClick = onHome
                        )
                    }
                } else if (settings.toolbarShowHome) {
                    ToolbarIconButton(
                        icon = Icons.Default.Home,
                        contentDescription = stringResource(R.string.nav_home),
                        enabled = true,
                        testTag = "nav_home_button",
                        onClick = onHome
                    )
                }

                Spacer(Modifier.width(4.dp))

                if (!hideIntegratedAddressBar && hudProfile.searchBar.visible) {
                    AddressBar(
                        input = addressInput,
                        currentUrl = activeTab?.url ?: "",
                        searchEngineName = searchEngineName,
                        isBookmarked = isBookmarked,
                        isDesktopMode = isDesktopMode,
                        isCompactChrome = isCompactChrome || !settings.toolbarShowDesktopToggle,
                        zoomPercent = zoomPercent,
                        hasSslError = !activeTab?.sslErrorMessage.isNullOrBlank(),
                        suggestions = suggestions,
                        showSuggestions = showSuggestions,
                        focusRequester = addressFocusRequester,
                        isBottomBar = isBottomBar,
                        gestureSwipeTabSwitchEnabled = settings.gestureSwipeTabSwitchEnabled,
                        onSwipeNextTab = onSwipeNextTab,
                        onSwipePrevTab = onSwipePrevTab,
                        onInputChange = onAddressChange,
                        onSubmit = onAddressSubmit,
                        onSuggestionSelected = onSuggestionSelected,
                        onDismissSuggestions = onDismissSuggestions,
                        onToggleBookmark = onToggleBookmark,
                        onToggleDesktopMode = onToggleDesktopMode,
                        onZoomClick = onZoomOut,
                        onSecurityBadgeClick = onSecurityBadgeClick,
                        onVoiceSearch = onVoiceSearch,
                        onCycleSearchEngine = onCycleSearchEngine,
                        pageTitle = activeTab?.title ?: "",
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (isCompactChrome) {
                    ToolbarIconButton(
                        icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = stringResource(if (isLoading) R.string.nav_stop else R.string.nav_reload),
                        enabled = true,
                        testTag = "nav_reload_button",
                        onClick = onRefreshOrStop
                    )
                }

                if (settings.toolbarShowShield) {
                    IconButton(
                        onClick = onOpenSiteControls,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toolbar_shield_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (blockedCount > 0) {
                                    Badge {
                                        Text(
                                            text = if (blockedCount > 99) "99+" else blockedCount.toString(),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = AppIcons.Shield(),
                                contentDescription = stringResource(R.string.toolbar_shield),
                                tint = if (adBlockActiveForSite) palette.accentBlue else palette.secondaryText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                if (!isCompactChrome && settings.toolbarShowBookmarks) {
                    ToolbarIconButton(
                        icon = AppIcons.Bookmarks(),
                        contentDescription = stringResource(R.string.toolbar_bookmarks),
                        enabled = true,
                        testTag = "open_bookmarks_button",
                        onClick = onOpenBookmarks
                    )
                }
                if (!isCompactChrome && settings.toolbarShowDownloads) {
                    ToolbarIconButton(
                        icon = AppIcons.Download(),
                        contentDescription = stringResource(R.string.toolbar_downloads),
                        enabled = true,
                        testTag = "open_downloads_button",
                        onClick = onOpenDownloads
                    )
                }

                extraPinnedActions.take(4).forEach { extra ->
                    ToolbarIconButton(
                        icon = hudActionIcon(extra.id),
                        contentDescription = extra.id.label,
                        enabled = extra.enabled,
                        testTag = "toolbar_extra_${extra.id.id}",
                        onClick = { onInvokeExtraAction(extra.id) }
                    )
                }

                Box {
                    ToolbarIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.toolbar_menu),
                        enabled = true,
                        testTag = "browser_menu_button",
                        onClick = { overflowExpanded = true }
                    )

                    val menuBg = HudLayoutGeometry.parseHexColorOrNull(menuPopup.backgroundHex, workspace.themeVariables)
                        ?: palette.menuBackground
                    val secondaryActions = remember(hudProfile.actions, menuPopup.hiddenItems) {
                        hudProfile.actionsFor(ActionPlacement.SECONDARY_MENU)
                            .filter { it.id.id !in menuPopup.hiddenItems }
                    }
                    fun menuVisible(actionId: HudActionId): Boolean =
                        actionId.id !in menuPopup.hiddenItems &&
                            hudProfile.action(actionId)?.placement != ActionPlacement.HIDDEN
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        containerColor = menuBg,
                        shape = RoundedCornerShape(menuPopup.cornerRadiusDp.dp),
                        modifier = Modifier
                            .width(menuPopup.maxWidthDp.coerceIn(240, 420).dp)
                            .heightIn(max = menuPopup.maxHeightDp.coerceIn(280, 680).dp)
                            .alpha(menuPopup.opacity)
                            .testTag("browser_overflow_menu")
                    ) {
                        if (menuPopup.showHeaderCustomizeChip) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Menu",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.secondaryText
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.accentBlue.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            overflowExpanded = false
                                            onOpenPopupEditor()
                                        }
                                        .testTag("menu_quick_customize_chip")
                                ) {
                                    Text(
                                        text = "Customize",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accentBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Top Quick Actions Strip
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.menuItemContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QuickMenuTile(
                                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                                    label = stringResource(R.string.nav_forward),
                                    enabled = canGoForward,
                                    active = false,
                                    onClick = {
                                        overflowExpanded = false
                                        onForward()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickMenuTile(
                                    icon = if (isBookmarked) Icons.Default.Star else AppIcons.StarBorder(),
                                    label = stringResource(
                                        if (isBookmarked) R.string.menu_bookmark_saved else R.string.menu_bookmark_add
                                    ),
                                    enabled = true,
                                    active = isBookmarked,
                                    onClick = {
                                        overflowExpanded = false
                                        onToggleBookmark()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickMenuTile(
                                    icon = if (isDesktopMode) AppIcons.DesktopWindows() else AppIcons.Smartphone(),
                                    label = stringResource(
                                        if (isDesktopMode) R.string.menu_desktop_site else R.string.menu_mobile_site
                                    ),
                                    enabled = true,
                                    active = isDesktopMode,
                                    onClick = {
                                        overflowExpanded = false
                                        onToggleDesktopMode()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickMenuTile(
                                    icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                    label = stringResource(if (isLoading) R.string.nav_stop else R.string.nav_reload),
                                    enabled = true,
                                    active = false,
                                    onClick = {
                                        overflowExpanded = false
                                        onRefreshOrStop()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Tabs
                        MenuActionRow(
                            icon = Icons.Default.Add,
                            label = stringResource(R.string.nav_new_tab),
                            testTag = "menu_new_tab",
                            onClick = {
                                overflowExpanded = false
                                onNewTab()
                            }
                        )
                        if (menuVisible(HudActionId.NEW_INCOGNITO)) {
                            MenuActionRow(
                                icon = AppIcons.PrivacyTip(),
                                label = stringResource(R.string.nav_new_incognito_tab),
                                testTag = "menu_new_incognito_tab",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenIncognitoTab()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.REOPEN_CLOSED)) {
                            MenuActionRow(
                                icon = AppIcons.Restore(),
                                label = stringResource(R.string.menu_reopen_closed_tab),
                                enabled = hasRecentlyClosedTab,
                                testTag = "menu_reopen_closed_tab",
                                onClick = {
                                    overflowExpanded = false
                                    onReopenClosedTab()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.TAB_SWITCHER)) {
                            MenuActionRow(
                                icon = AppIcons.FilterNone(),
                                label = stringResource(R.string.nav_tabs),
                                testTag = "menu_tab_switcher",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenTabSwitcher()
                                }
                            )
                        }

                        MenuDivider(palette.dividerColor)

                        // Library & Offline
                        MenuActionRow(
                            icon = AppIcons.Bookmarks(),
                            label = stringResource(R.string.toolbar_bookmarks),
                            testTag = "menu_bookmarks",
                            onClick = {
                                overflowExpanded = false
                                onOpenBookmarks()
                            }
                        )
                        if (menuVisible(HudActionId.READ_LATER)) {
                            MenuActionRow(
                                icon = AppIcons.BookmarkAdd(),
                                label = stringResource(R.string.menu_read_later),
                                trailingBadge = if (readLaterUnreadCount > 0) readLaterUnreadCount.toString() else null,
                                testTag = "menu_read_later",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenReadLater()
                                }
                            )
                        }
                        if (isWebPage && menuVisible(HudActionId.ADD_READ_LATER)) {
                            MenuActionRow(
                                icon = AppIcons.BookmarkAdd(),
                                label = stringResource(R.string.menu_add_read_later),
                                testTag = "menu_add_read_later",
                                onClick = {
                                    overflowExpanded = false
                                    onAddToReadLater()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.HISTORY)) {
                            MenuActionRow(
                                icon = AppIcons.History(),
                                label = stringResource(R.string.toolbar_history),
                                testTag = "menu_history",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenHistory()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.DOWNLOADS)) {
                            MenuActionRow(
                                icon = AppIcons.Download(),
                                label = stringResource(R.string.toolbar_downloads),
                                testTag = "menu_downloads",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenDownloads()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.SAVED_PAGES)) {
                            MenuActionRow(
                                icon = AppIcons.SaveAlt(),
                                label = stringResource(R.string.menu_saved_pages),
                                testTag = "menu_saved_pages",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSavedPages()
                                }
                            )
                        }
                        if (isWebPage && menuVisible(HudActionId.SAVE_OFFLINE)) {
                            MenuActionRow(
                                icon = AppIcons.SaveAlt(),
                                label = stringResource(R.string.menu_save_page_offline),
                                testTag = "menu_save_page_offline",
                                onClick = {
                                    overflowExpanded = false
                                    onSavePageOffline()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.USERSCRIPTS)) {
                            MenuActionRow(
                                icon = AppIcons.Extension(),
                                label = stringResource(R.string.menu_userscripts),
                                testTag = "menu_userscripts",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenUserscripts()
                                }
                            )
                        }

                        MenuDivider(palette.dividerColor)

                        // Reading & Web Tools
                        if (menuVisible(HudActionId.FIND_IN_PAGE)) {
                            MenuActionRow(
                                icon = AppIcons.FindInPage(),
                                label = stringResource(R.string.menu_find_in_page),
                                enabled = isWebPage,
                                testTag = "menu_find_in_page",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenFindInPage()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.TRANSLATE)) {
                            MenuActionRow(
                                icon = AppIcons.Translate(),
                                label = stringResource(R.string.menu_translate_page),
                                enabled = isWebPage,
                                testTag = "menu_translate_page",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenTranslatePage()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.FONT_SIZE)) {
                            StepperMenuRow(
                                icon = AppIcons.TextFields(),
                                label = stringResource(R.string.menu_font_size),
                                valueLabel = "${settings.fontSizeSp}sp",
                                onDecrement = onFontSizeSmaller,
                                onIncrement = onFontSizeLarger,
                                decTag = "menu_font_smaller",
                                incTag = "menu_font_larger"
                            )
                        }
                        if (menuVisible(HudActionId.ZOOM)) {
                            StepperMenuRow(
                                icon = AppIcons.Tune(),
                                label = stringResource(R.string.menu_zoom_label),
                                valueLabel = "$zoomPercent%",
                                onDecrement = onZoomOut,
                                onIncrement = onZoomIn,
                                decTag = "menu_zoom_out",
                                incTag = "menu_zoom_in"
                            )
                        }
                        if (menuVisible(HudActionId.LOAD_IMAGES)) {
                            MenuActionRow(
                                icon = AppIcons.Image(),
                                label = stringResource(R.string.menu_images_toggle),
                                trailingBadge = if (settings.loadImages) "ON" else "OFF",
                                testTag = "menu_images_toggle",
                                onClick = {
                                    overflowExpanded = false
                                    onToggleLoadImages()
                                }
                            )
                        }
                        if (isWebPage && menuVisible(HudActionId.VIEW_SOURCE)) {
                            MenuActionRow(
                                icon = AppIcons.Code(),
                                label = stringResource(R.string.menu_view_source),
                                testTag = "menu_view_source",
                                onClick = {
                                    overflowExpanded = false
                                    onViewPageSource()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.PAGE_INFO)) {
                            MenuActionRow(
                                icon = Icons.Default.Info,
                                label = stringResource(R.string.menu_page_info),
                                testTag = "menu_page_info",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenWebpageInfo()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.SCREENSHOT)) {
                            MenuActionRow(
                                icon = AppIcons.CropSquare(),
                                label = stringResource(R.string.menu_screenshot),
                                testTag = "menu_screenshot",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenScreenshots()
                                }
                            )
                        }

                        MenuDivider(palette.dividerColor)

                        // Share, System & Privacy
                        if (isWebPage) {
                            if (menuVisible(HudActionId.SHARE)) {
                                MenuActionRow(
                                    icon = Icons.Default.Share,
                                    label = stringResource(R.string.menu_share_page),
                                    testTag = "menu_share_page",
                                    onClick = {
                                        overflowExpanded = false
                                        onSharePage()
                                    }
                                )
                            }
                            if (menuVisible(HudActionId.COPY_LINK)) {
                                MenuActionRow(
                                    icon = AppIcons.ContentCopy(),
                                    label = stringResource(R.string.menu_copy_link),
                                    testTag = "menu_copy_link",
                                    onClick = {
                                        overflowExpanded = false
                                        onCopyLink()
                                    }
                                )
                            }
                            if (menuVisible(HudActionId.PRINT)) {
                                MenuActionRow(
                                    icon = AppIcons.Print(),
                                    label = stringResource(R.string.menu_print_page),
                                    testTag = "menu_print_page",
                                    onClick = {
                                        overflowExpanded = false
                                        onPrintPage()
                                    }
                                )
                            }
                            if (menuVisible(HudActionId.OPEN_EXTERNAL)) {
                                MenuActionRow(
                                    icon = AppIcons.OpenInNew(),
                                    label = stringResource(R.string.menu_open_external),
                                    testTag = "menu_open_external",
                                    onClick = {
                                        overflowExpanded = false
                                        onOpenExternalApp()
                                    }
                                )
                            }
                        }
                        if (menuVisible(HudActionId.SHIELD)) {
                            MenuActionRow(
                                icon = AppIcons.Shield(),
                                label = stringResource(R.string.site_controls_title),
                                iconTint = if (adBlockActiveForSite) palette.accentBlue else palette.primaryText,
                                trailingBadge = if (blockedCount > 0) blockedCount.toString() else null,
                                testTag = "menu_site_controls",
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSiteControls()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.FULLSCREEN)) {
                            MenuActionRow(
                                icon = if (isFullscreen) AppIcons.FullscreenExit() else AppIcons.Fullscreen(),
                                label = stringResource(
                                    if (isFullscreen) R.string.window_ctrl_exit_fullscreen else R.string.menu_fullscreen
                                ),
                                testTag = "menu_fullscreen",
                                onClick = {
                                    overflowExpanded = false
                                    onFullscreenToggle()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.PIP)) {
                            MenuActionRow(
                                icon = AppIcons.Pip(),
                                label = stringResource(R.string.menu_pip),
                                testTag = "menu_pip",
                                onClick = {
                                    overflowExpanded = false
                                    onEnterPipMode()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.THEME_CYCLE)) {
                            MenuActionRow(
                                icon = AppIcons.Palette(),
                                label = stringResource(R.string.menu_theme_prefix, themeMode.label),
                                testTag = "menu_theme_cycle",
                                onClick = {
                                    overflowExpanded = false
                                    onCycleTheme()
                                }
                            )
                        }
                        if (menuVisible(HudActionId.CLEAR_CACHE)) {
                            MenuActionRow(
                                icon = AppIcons.Block(),
                                label = stringResource(R.string.menu_clear_cache),
                                testTag = "menu_clear_cache",
                                onClick = {
                                    overflowExpanded = false
                                    onClearCache()
                                }
                            )
                        }

                        if (secondaryActions.isNotEmpty()) {
                            MenuDivider(palette.dividerColor)
                            MenuActionRow(
                                icon = AppIcons.MoreHoriz(),
                                label = if (moreToolsExpanded) "Hide Extra Tools ▲" else "More Tools (${secondaryActions.size}) ▼",
                                testTag = "menu_more_tools_toggle",
                                onClick = { moreToolsExpanded = !moreToolsExpanded }
                            )
                            if (moreToolsExpanded) {
                                secondaryActions.forEach { extra ->
                                    MenuActionRow(
                                        icon = hudActionIcon(extra.id),
                                        label = extra.id.label,
                                        enabled = extra.enabled,
                                        testTag = "menu_secondary_${extra.id.id}",
                                        onClick = {
                                            overflowExpanded = false
                                            onInvokeExtraAction(extra.id)
                                        }
                                    )
                                }
                            }
                        }

                        MenuDivider(palette.dividerColor)

                        MenuActionRow(
                            icon = com.akash.desktopbrowser.hud.ui.hudActionIcon(HudActionId.HUD_STUDIO),
                            label = "Customize UI & HUD",
                            testTag = "menu_hud_studio",
                            onClick = {
                                overflowExpanded = false
                                onOpenHudStudio()
                            }
                        )
                        MenuActionRow(
                            icon = Icons.Default.MoreVert,
                            label = "Live Popup Editor",
                            testTag = "menu_popup_editor",
                            onClick = {
                                overflowExpanded = false
                                onOpenPopupEditor()
                            }
                        )
                        MenuActionRow(
                            icon = Icons.Default.Settings,
                            label = stringResource(R.string.menu_settings),
                            testTag = "menu_settings",
                            onClick = {
                                overflowExpanded = false
                                onOpenSettings()
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            if (!isBottomBar) {
                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = palette.accentBlue,
                        trackColor = palette.dividerColor.copy(alpha = 0.25f)
                    )
                } else {
                    HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun MenuDivider(dividerColor: Color) {
    HorizontalDivider(
        color = dividerColor.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    )
}

@Composable
private fun StepperMenuRow(
    icon: ImageVector,
    label: String,
    valueLabel: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decTag: String,
    incTag: String
) {
    val palette = LocalChromePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = palette.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.menuItemContainer,
            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.6f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .clickable(onClick = onDecrement)
                        .testTag(decTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Remove(),
                        contentDescription = "Decrease $label",
                        tint = palette.primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = valueLabel,
                    color = palette.primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                        .clickable(onClick = onIncrement)
                        .testTag(incTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase $label",
                        tint = palette.primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CompactBottomNavBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onShowTabs: () -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val hudProfile = LocalHudProfile.current
    val workspace = LocalHudWorkspace.current
    val navConfig = hudProfile.toolbar(HudTargetId.NAVIGATION_TOOLBAR)
    val navBg = HudLayoutGeometry.parseHexColorOrNull(navConfig.backgroundHex, workspace.themeVariables)
        ?: palette.toolbarBackground
    Surface(
        modifier = modifier
            .fillMaxWidth((navConfig.widthPercent / 100f).coerceIn(0.4f, 1f))
            .alpha(navConfig.opacity),
        color = navBg,
        tonalElevation = 3.dp
    ) {
        Column {
            HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(navConfig.heightDp.coerceIn(44, 72).dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bottom_nav_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                        tint = if (canGoBack) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bottom_nav_forward")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.nav_forward),
                        tint = if (canGoForward) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onHome,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bottom_nav_home")
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = stringResource(R.string.nav_home),
                        tint = palette.primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onShowTabs)
                        .testTag("bottom_nav_tabs"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.6.dp, palette.primaryText),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (tabCount > 99) "99" else tabCount.toString(),
                                color = palette.primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onNewTab,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bottom_nav_new_tab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.nav_new_tab),
                        tint = palette.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMenuTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val tint = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.4f)
        active -> palette.accentBlue
        else -> palette.primaryText
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    enabled: Boolean = true,
    iconTint: Color? = null,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalChromePalette.current
    val menuPopup = LocalHudProfile.current.popup(HudPopupId.MAIN_MENU)
    val alpha = if (enabled) 1f else 0.42f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = menuPopup.itemHeightDp.coerceIn(44, 72).dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = menuPopup.paddingDp.coerceIn(8, 24).dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = (iconTint ?: palette.secondaryText).copy(alpha = alpha),
            modifier = Modifier.size(menuPopup.iconSizeDp.coerceIn(14, 28).dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = palette.primaryText.copy(alpha = alpha),
            fontSize = menuPopup.fontSizeSp.coerceIn(11, 19).sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingBadge.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.accentBlue.copy(alpha = 0.16f)
            ) {
                Text(
                    text = trailingBadge,
                    color = palette.accentBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun DesktopBookmarkBar(
    bookmarks: List<BookmarkItem>,
    onOpenBookmark: (String) -> Unit,
    onManageBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val hudProfile = LocalHudProfile.current
    val workspace = LocalHudWorkspace.current
    val barConfig = hudProfile.component(HudTargetId.BOOKMARK_BAR)
    val barBg = HudLayoutGeometry.parseHexColorOrNull(barConfig.backgroundHex, workspace.themeVariables)
        ?: palette.bookmarkBarBackground
    val scroll = rememberScrollState()

    Surface(
        modifier = modifier
            .fillMaxWidth((barConfig.widthPercent / 100f).coerceIn(0.4f, 1f))
            .height(barConfig.heightDp.coerceIn(26, 56).dp)
            .alpha(barConfig.opacity),
        color = barBg
    ) {
        Column {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .horizontalScroll(scroll)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(barConfig.itemSpacingDp.coerceIn(2, 16).dp)
            ) {
                bookmarks.take(14).forEach { bm ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.surfaceCard,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onOpenBookmark(bm.url) }
                            .testTag("bookmark_bar_item_${bm.id}")
                    ) {
                        Text(
                            text = bm.title,
                            color = palette.primaryText,
                            fontSize = barConfig.fontSizeSp.coerceIn(10, 16).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 140.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Manage...",
                    color = palette.accentBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onManageBookmarks)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("bookmark_bar_manage_button")
                )
            }
            HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalChromePalette.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(36.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) palette.primaryText else palette.secondaryText.copy(alpha = 0.42f),
            modifier = Modifier.size(19.dp)
        )
    }
}
