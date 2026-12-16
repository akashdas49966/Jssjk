package com.akash.desktopbrowser.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akash.desktopbrowser.adblock.TabAdBlockStats
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudProfileMode
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.hud.ui.HudDesktopSidePanel
import com.akash.desktopbrowser.hud.ui.HudFloatingToolbarOverlay
import com.akash.desktopbrowser.hud.ui.HudInteractiveChromeWrapper
import com.akash.desktopbrowser.hud.ui.HudLiveEditFloatingBanner
import com.akash.desktopbrowser.hud.ui.HudQuickActionsStrip
import com.akash.desktopbrowser.hud.ui.HudStudioModal
import com.akash.desktopbrowser.hud.ui.LivePopupEditorModal
import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.NetworkErrorKind
import com.akash.desktopbrowser.model.SearchEngine
import com.akash.desktopbrowser.ui.components.AddShortcutDialog
import com.akash.desktopbrowser.ui.components.AddressBar
import com.akash.desktopbrowser.ui.components.ApkInstallConfirmDialog
import com.akash.desktopbrowser.ui.components.AppLockOverlay
import com.akash.desktopbrowser.ui.components.BookmarksManagerDialog
import com.akash.desktopbrowser.ui.components.BrowserSettingsScreen
import com.akash.desktopbrowser.ui.components.BrowserTabBar
import com.akash.desktopbrowser.ui.components.BrowserToolbar
import com.akash.desktopbrowser.ui.components.ClearBrowsingDataDialog
import com.akash.desktopbrowser.ui.components.CloseConfirmDialog
import com.akash.desktopbrowser.ui.components.CompactBottomNavBar
import com.akash.desktopbrowser.ui.components.CustomizeHomepageDialog
import com.akash.desktopbrowser.ui.components.DesktopBookmarkBar
import com.akash.desktopbrowser.ui.components.DesktopHomepage
import com.akash.desktopbrowser.ui.components.DownloadsBottomSheet
import com.akash.desktopbrowser.ui.components.EditBookmarkDialog
import com.akash.desktopbrowser.ui.components.ExternalSchemeConfirmDialog
import com.akash.desktopbrowser.ui.components.FindInPageBar
import com.akash.desktopbrowser.ui.components.GoogleAppsLauncherDialog
import com.akash.desktopbrowser.ui.components.HistoryManagerDialog
import com.akash.desktopbrowser.ui.components.HttpsOnlyWarningPage
import com.akash.desktopbrowser.ui.components.IncognitoDisclosureDialog
import com.akash.desktopbrowser.ui.components.LinkContextMenuDialog
import com.akash.desktopbrowser.ui.components.ReadLaterDialog
import com.akash.desktopbrowser.ui.components.RiskyDownloadConfirmDialog
import com.akash.desktopbrowser.ui.components.SafeBrowsingWarningPage
import com.akash.desktopbrowser.ui.components.SavedPagesDialog
import com.akash.desktopbrowser.ui.components.ScreenshotStudioBottomSheet
import com.akash.desktopbrowser.ui.components.SecurityStatusDialog
import com.akash.desktopbrowser.ui.components.SiteControlsBottomSheet
import com.akash.desktopbrowser.ui.components.SitePermissionPromptDialog
import com.akash.desktopbrowser.ui.components.SiteSettingsScreen
import com.akash.desktopbrowser.ui.components.SslErrorWarningPage
import com.akash.desktopbrowser.ui.components.TabSearchDialog
import com.akash.desktopbrowser.ui.components.TranslatePageDialog
import com.akash.desktopbrowser.ui.components.UserscriptsDialog
import com.akash.desktopbrowser.ui.components.ViewSourceDialog
import com.akash.desktopbrowser.ui.components.WebpageInfoDialog
import com.akash.desktopbrowser.ui.theme.AkashDesktopTheme
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import com.akash.desktopbrowser.viewmodel.BrowserModal
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import com.akash.desktopbrowser.viewmodel.WindowControlsStateHelper
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    isInPictureInPicture: Boolean,
    onVoiceSearch: () -> Unit,
    onMinimizeWindow: () -> Unit,
    onEnterPipMode: () -> Unit,
    onSetImmersiveFullscreen: (Boolean) -> Unit,
    onExitApp: () -> Unit,
    onEffectiveThemeChanged: (Boolean) -> Unit,
    onSharePage: (title: String, url: String) -> Unit = { _, _ -> },
    onCopyLink: (String) -> Unit = {},
    onPrintPage: (tabId: String, title: String) -> Unit = { _, _ -> },
    onOpenExternalApp: (String) -> Unit = {},
    onPickWallpaperImage: () -> Unit = {},
    onImportBookmarks: () -> Unit = {},
    onExportBookmarks: () -> Unit = {},
    onBackupSettings: () -> Unit = {},
    onRestoreSettings: () -> Unit = {},
    onImportUserscript: () -> Unit = {},
    onCaptureVisibleScreenshot: () -> Unit = {},
    onCaptureFullPageScreenshot: () -> Unit = {},
    onOpenAppSystemSettings: () -> Unit = {},
    onOpenAppNotificationSettings: () -> Unit = {},
    onRequestDefaultBrowser: () -> Unit = {},
    onOpenAutofillSettings: () -> Unit = {},
    onExportHudConfig: () -> Unit = {},
    onImportHudConfig: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val readLaterItems by viewModel.readLaterItems.collectAsStateWithLifecycle()
    val userscripts by viewModel.userscripts.collectAsStateWithLifecycle()
    val savedWebPages by viewModel.savedWebPages.collectAsStateWithLifecycle()
    val recentlyClosedTabs by viewModel.recentlyClosedTabs.collectAsStateWithLifecycle()
    val favicons by viewModel.favicons.collectAsStateWithLifecycle()
    val addressInput by viewModel.addressInput.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val showSuggestions by viewModel.showSuggestions.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val editingBookmark by viewModel.editingBookmark.collectAsStateWithLifecycle()
    val customBg by viewModel.customHomepageBg.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    val windowControls by viewModel.windowControls.collectAsStateWithLifecycle()
    val addressFocusTick by viewModel.addressFocusTick.collectAsStateWithLifecycle()
    val adBlockTabStats by viewModel.adBlockTabStats.collectAsStateWithLifecycle()
    val siteControls by viewModel.siteControls.collectAsStateWithLifecycle()
    val sitePermissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
    val knownSiteHosts by viewModel.knownSiteHosts.collectAsStateWithLifecycle()
    val filterLists by viewModel.filterLists.collectAsStateWithLifecycle()
    val isUpdatingFilters by viewModel.isUpdatingFilters.collectAsStateWithLifecycle()
    val loadedFilterRuleCount by viewModel.loadedFilterRuleCount.collectAsStateWithLifecycle()
    val findInPageState by viewModel.findInPageState.collectAsStateWithLifecycle()
    val pageSourceState by viewModel.pageSourceState.collectAsStateWithLifecycle()
    val webPageInfo by viewModel.webPageInfo.collectAsStateWithLifecycle()
    val linkLongPressTarget by viewModel.linkLongPressTarget.collectAsStateWithLifecycle()
    val translatedTabOriginalUrls by viewModel.translatedTabOriginalUrls.collectAsStateWithLifecycle()
    val screenshots by viewModel.screenshots.collectAsStateWithLifecycle()
    val latestScreenshot by viewModel.latestScreenshot.collectAsStateWithLifecycle()
    val isCapturingScreenshot by viewModel.isCapturingScreenshot.collectAsStateWithLifecycle()
    val storageUsage by viewModel.storageUsage.collectAsStateWithLifecycle()
    val isDefaultBrowser by viewModel.isDefaultBrowser.collectAsStateWithLifecycle()
    val permanentlyDeniedPermissions by viewModel.permanentlyDeniedPermissions.collectAsStateWithLifecycle()
    val pendingPermanentDeniedPrompt by viewModel.pendingPermanentDeniedPrompt.collectAsStateWithLifecycle()

    val pendingExternalScheme by viewModel.pendingExternalSchemePrompt.collectAsStateWithLifecycle()
    val pendingSitePermission by viewModel.pendingSitePermissionPrompt.collectAsStateWithLifecycle()
    val pendingRiskyDownload by viewModel.pendingRiskyDownload.collectAsStateWithLifecycle()
    val pendingApkInstall by viewModel.pendingApkInstall.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val requiresIncognitoUnlock by viewModel.requiresIncognitoUnlock.collectAsStateWithLifecycle()
    val hudWorkspace by viewModel.hudWorkspace.collectAsStateWithLifecycle()
    val canHudUndo by viewModel.canHudUndo.collectAsStateWithLifecycle()
    val canHudRedo by viewModel.canHudRedo.collectAsStateWithLifecycle()

    val isDesktopHudEffective = when (hudWorkspace.activeModeOverride) {
        HudProfileMode.MOBILE -> false
        HudProfileMode.DESKTOP -> true
        HudProfileMode.AUTO -> !windowControls.shouldUseCompactChrome
    }
    val activeHudProfile = remember(hudWorkspace, isDesktopHudEffective) {
        hudWorkspace.resolveProfile(isDesktopHudEffective)
    }

    val isIncognitoActive = activeTab?.isIncognito == true
    val isSystemDark = isSystemInDarkTheme()
    val effectiveDark = remember(settings, isSystemDark, isIncognitoActive) {
        WindowControlsStateHelper.isEffectiveDarkTheme(
            settings = settings,
            isSystemDark = isSystemDark,
            isIncognito = isIncognitoActive
        )
    }

    LaunchedEffect(effectiveDark) {
        onEffectiveThemeChanged(effectiveDark)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val addressFocusRequester = remember { FocusRequester() }
    var savedFullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (savedFullscreen && !windowControls.isFullscreen) {
            viewModel.toggleFullscreen()
        }
    }

    LaunchedEffect(windowControls.isFullscreen) {
        savedFullscreen = windowControls.isFullscreen
        onSetImmersiveFullscreen(windowControls.isFullscreen)
    }

    LaunchedEffect(windowControls.isFullscreen, windowControls.showExitFullscreenChip) {
        if (windowControls.isFullscreen && windowControls.showExitFullscreenChip) {
            delay(3000L)
            viewModel.setShowExitFullscreenChip(false)
        }
    }

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(addressFocusTick) {
        if (addressFocusTick > 0) {
            runCatching { addressFocusRequester.requestFocus() }
        }
    }

    BackHandler(
        enabled = windowControls.isFullscreen ||
            findInPageState.visible ||
            activeModal != BrowserModal.NONE ||
            (activeTab != null && activeTab!!.url != BrowserConstants.HOME_URL)
    ) {
        when {
            windowControls.isFullscreen -> viewModel.exitFullscreen()
            findInPageState.visible -> viewModel.closeFindInPage()
            activeModal != BrowserModal.NONE -> viewModel.openModal(BrowserModal.NONE)
            else -> viewModel.goBack()
        }
    }

    val currentHost = remember(activeTab?.url) {
        val url = activeTab?.url.orEmpty()
        if (url.isBlank() || url == BrowserConstants.HOME_URL) ""
        else Uri.parse(url).host?.lowercase().orEmpty()
    }
    val currentSiteControl = remember(siteControls, currentHost) {
        siteControls.firstOrNull { it.host.equals(currentHost, ignoreCase = true) }
    }
    val siteAdBlockEnabled = currentSiteControl?.adBlockEnabled ?: true
    val siteDarkOverride = currentSiteControl?.darkModeOverride ?: "AUTO"
    val siteAllowInsecureContent = currentSiteControl?.allowInsecureContent ?: false
    val siteDesktopOverride = currentSiteControl?.desktopModeOverride ?: "AUTO"
    val siteJsOverride = currentSiteControl?.javaScriptOverride ?: "AUTO"
    val siteImagesOverride = currentSiteControl?.loadImagesOverride ?: "AUTO"
    val sitePopupsOverride = currentSiteControl?.popupsOverride ?: "AUTO"
    val siteSoundOverride = currentSiteControl?.soundOverride ?: "AUTO"
    val siteAutoDownloadsOverride = currentSiteControl?.autoDownloadsOverride ?: "AUTO"
    val siteThirdPartyCookiesOverride = currentSiteControl?.thirdPartyCookiesOverride ?: "AUTO"
    val effectiveAdBlockOnSite = settings.adBlockEnabled && siteAdBlockEnabled
    val currentTabStats = activeTab?.id?.let { adBlockTabStats[it] } ?: TabAdBlockStats()

    val showChrome = !isInPictureInPicture && !windowControls.isFullscreen

    CompositionLocalProvider(
        LocalHudWorkspace provides hudWorkspace,
        LocalHudProfile provides activeHudProfile
    ) {
    AkashDesktopTheme(settings = settings, isIncognito = isIncognitoActive) {
        val palette = LocalChromePalette.current

        Scaffold(
            contentWindowInsets = if (isInPictureInPicture || windowControls.isFullscreen) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            snackbarHost = {
                if (!isInPictureInPicture) {
                    SnackbarHost(hostState = snackbarHostState)
                }
            },
            containerColor = palette.tabStripBackground
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            keyEvent.key == Key.F11 -> {
                                viewModel.toggleFullscreen()
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.isShiftPressed && keyEvent.key == Key.N -> {
                                viewModel.openNewTab(isIncognito = true)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.isShiftPressed && keyEvent.key == Key.D -> {
                                viewModel.openModal(BrowserModal.BOOKMARKS)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.T -> {
                                viewModel.openNewTab(isIncognito = isIncognitoActive)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.W -> {
                                activeTab?.let { viewModel.closeTab(it.id) }
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.L -> {
                                viewModel.requestFocusAddressBar()
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.F -> {
                                viewModel.openFindInPage()
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.D -> {
                                viewModel.toggleCurrentPageBookmark()
                                true
                            }
                            keyEvent.isAltPressed && keyEvent.key == Key.DirectionLeft -> {
                                viewModel.goBack()
                                true
                            }
                            keyEvent.isAltPressed && keyEvent.key == Key.DirectionRight -> {
                                viewModel.goForward()
                                true
                            }
                            else -> false
                        }
                    }
            ) {
                val widthDp = maxWidth.value.toInt()
                LaunchedEffect(widthDp, isInPictureInPicture) {
                    viewModel.onSystemWindowMetricsChanged(widthDp, isInPictureInPicture)
                }

                val isCurrentBookmarked = activeTab?.url?.let { currentUrl ->
                    bookmarks.any { it.url.equals(currentUrl, ignoreCase = true) }
                } == true
                val readLaterUnreadCount = remember(readLaterItems) {
                    readLaterItems.count { !it.isRead }
                }
                val isMiddleSearch = activeHudProfile.searchBar.positionSlot == HudPositionSlot.MIDDLE
                val isBottomAddressBar = !isMiddleSearch && (
                    settings.addressBarPosition == AddressBarPosition.BOTTOM ||
                        activeHudProfile.searchBar.positionSlot == HudPositionSlot.BOTTOM
                    )

                fun dispatchHudAction(actionId: HudActionId) {
                    when (actionId) {
                        HudActionId.BACK -> viewModel.goBack()
                        HudActionId.FORWARD -> viewModel.goForward()
                        HudActionId.RELOAD -> viewModel.refreshOrStop()
                        HudActionId.HOME -> viewModel.goHome()
                        HudActionId.SHIELD -> viewModel.openModal(BrowserModal.SITE_CONTROLS)
                        HudActionId.BOOKMARK_TOGGLE -> viewModel.toggleCurrentPageBookmark()
                        HudActionId.DESKTOP_MODE -> viewModel.toggleDesktopMode()
                        HudActionId.BOOKMARKS -> viewModel.openModal(BrowserModal.BOOKMARKS)
                        HudActionId.DOWNLOADS -> viewModel.openModal(BrowserModal.DOWNLOADS)
                        HudActionId.HISTORY -> viewModel.openModal(BrowserModal.HISTORY)
                        HudActionId.TAB_SWITCHER -> viewModel.openModal(BrowserModal.TAB_SEARCH)
                        HudActionId.NEW_TAB -> viewModel.openNewTab(isIncognito = isIncognitoActive)
                        HudActionId.NEW_INCOGNITO -> viewModel.openNewTab(isIncognito = true)
                        HudActionId.REOPEN_CLOSED -> viewModel.reopenClosedTab()
                        HudActionId.READ_LATER -> viewModel.openModal(BrowserModal.READ_LATER)
                        HudActionId.ADD_READ_LATER -> viewModel.addCurrentPageToReadLater()
                        HudActionId.SAVED_PAGES -> {
                            viewModel.refreshSavedPagesList()
                            viewModel.openModal(BrowserModal.SAVED_PAGES)
                        }
                        HudActionId.SAVE_OFFLINE -> viewModel.saveCurrentPageOffline()
                        HudActionId.USERSCRIPTS -> viewModel.openModal(BrowserModal.USERSCRIPTS)
                        HudActionId.FIND_IN_PAGE -> viewModel.openFindInPage()
                        HudActionId.TRANSLATE -> viewModel.openModal(BrowserModal.TRANSLATE_PAGE)
                        HudActionId.FONT_SIZE -> viewModel.adjustFontSize(+2)
                        HudActionId.ZOOM -> viewModel.adjustZoom(+10)
                        HudActionId.LOAD_IMAGES -> viewModel.toggleLoadImages()
                        HudActionId.VIEW_SOURCE -> viewModel.openViewPageSource()
                        HudActionId.PAGE_INFO -> viewModel.openWebpageInfo()
                        HudActionId.SCREENSHOT -> {
                            viewModel.refreshScreenshotsList()
                            viewModel.openModal(BrowserModal.SCREENSHOTS)
                        }
                        HudActionId.SHARE -> activeTab?.let { tab ->
                            if (tab.url != BrowserConstants.HOME_URL) onSharePage(tab.title.ifBlank { tab.url }, tab.url)
                        }
                        HudActionId.COPY_LINK -> activeTab?.url?.let { url ->
                            if (url.isNotBlank() && url != BrowserConstants.HOME_URL) {
                                onCopyLink(url)
                                viewModel.showToastMessage("Link copied to clipboard")
                            }
                        }
                        HudActionId.PRINT -> activeTab?.let { tab ->
                            if (tab.url != BrowserConstants.HOME_URL) onPrintPage(tab.id, tab.title.ifBlank { tab.url })
                        }
                        HudActionId.OPEN_EXTERNAL -> activeTab?.url?.let { url ->
                            if (url.isNotBlank() && url != BrowserConstants.HOME_URL) onOpenExternalApp(url)
                        }
                        HudActionId.FULLSCREEN -> viewModel.toggleFullscreen()
                        HudActionId.PIP -> onEnterPipMode()
                        HudActionId.THEME_CYCLE -> viewModel.cycleThemeMode()
                        HudActionId.CLEAR_CACHE -> viewModel.clearWebCacheAndCookies(false, true, false)
                        HudActionId.HUD_STUDIO -> viewModel.openModal(BrowserModal.HUD_EDITOR)
                        HudActionId.POPUP_EDITOR -> viewModel.openPopupVisualEditor(HudPopupId.MAIN_MENU)
                        HudActionId.SETTINGS -> viewModel.openModal(BrowserModal.SETTINGS)
                    }
                }

                @Composable
                fun RenderBrowserToolbar(isBottomBar: Boolean, hideAddressBar: Boolean = false) {
                    val targetId = if (isBottomBar) HudTargetId.BOTTOM_TOOLBAR else HudTargetId.TOP_TOOLBAR
                    HudInteractiveChromeWrapper(
                        targetId = targetId,
                        isLiveEditMode = hudWorkspace.isLiveVisualEditMode,
                        isSelected = hudWorkspace.selectedEditTarget == targetId,
                        onSelectTarget = viewModel::selectHudEditTarget,
                        onOpenInspector = { viewModel.openModal(BrowserModal.HUD_EDITOR) },
                        onDragOffset = { _, dy ->
                            if (dy > 28f && !isBottomBar) {
                                viewModel.updateHudWorkspace { w ->
                                    w.updateActiveProfile(isDesktopHudEffective) { p ->
                                        p.copy(searchBar = p.searchBar.copy(positionSlot = HudPositionSlot.BOTTOM))
                                    }
                                }
                            } else if (dy < -28f && isBottomBar) {
                                viewModel.updateHudWorkspace { w ->
                                    w.updateActiveProfile(isDesktopHudEffective) { p ->
                                        p.copy(searchBar = p.searchBar.copy(positionSlot = HudPositionSlot.TOP))
                                    }
                                }
                            }
                        },
                        onResizeDelta = { dw, dh ->
                            viewModel.updateHudWorkspace(recordHistory = false) { w ->
                                w.updateActiveProfile(isDesktopHudEffective) { p ->
                                    val tb = p.toolbar(targetId)
                                    val next = tb.copy(
                                        widthPercent = (tb.widthPercent + dw).coerceIn(45f, 100f),
                                        heightDp = (tb.heightDp + dh).coerceIn(38, 80)
                                    ).clamped()
                                    p.copy(toolbars = p.toolbars + (targetId to next))
                                }
                            }
                        }
                    ) {
                        BrowserToolbar(
                            activeTab = activeTab,
                            addressInput = addressInput,
                            searchEngineName = settings.searchEngine.displayName,
                            isBookmarked = isCurrentBookmarked,
                            isCompactChrome = !isDesktopHudEffective,
                            isFullscreen = windowControls.isFullscreen,
                            themeMode = settings.themeMode,
                            blockedCount = currentTabStats.blockedCount,
                            adBlockActiveForSite = effectiveAdBlockOnSite,
                            suggestions = suggestions,
                            showSuggestions = showSuggestions,
                            addressFocusRequester = addressFocusRequester,
                            settings = settings,
                            isBottomBar = isBottomBar,
                            hasRecentlyClosedTab = recentlyClosedTabs.isNotEmpty(),
                            readLaterUnreadCount = readLaterUnreadCount,
                            onSwipeNextTab = viewModel::switchToNextTab,
                            onSwipePrevTab = viewModel::switchToPreviousTab,
                            onBack = { viewModel.goBack() },
                            onForward = { viewModel.goForward() },
                            onRefreshOrStop = { viewModel.refreshOrStop() },
                            onHome = { viewModel.goHome() },
                            onAddressChange = viewModel::onAddressInputChanged,
                            onAddressSubmit = viewModel::navigateFromAddressBar,
                            onSuggestionSelected = { suggestion ->
                                val target = suggestion.url ?: suggestion.text
                                viewModel.navigateFromAddressBar(target)
                            },
                            onDismissSuggestions = viewModel::dismissSuggestions,
                            onToggleBookmark = viewModel::toggleCurrentPageBookmark,
                            onToggleDesktopMode = viewModel::toggleDesktopMode,
                            onZoomIn = { viewModel.adjustZoom(+10) },
                            onZoomOut = { viewModel.adjustZoom(-10) },
                            onNewTab = { viewModel.openNewTab(isIncognito = isIncognitoActive) },
                            onOpenIncognitoTab = { viewModel.openNewTab(isIncognito = true) },
                            onReopenClosedTab = { viewModel.reopenClosedTab() },
                            onOpenTabSwitcher = { viewModel.openModal(BrowserModal.TAB_SEARCH) },
                            onOpenSiteControls = { viewModel.openModal(BrowserModal.SITE_CONTROLS) },
                            onOpenBookmarks = { viewModel.openModal(BrowserModal.BOOKMARKS) },
                            onOpenReadLater = { viewModel.openModal(BrowserModal.READ_LATER) },
                            onAddToReadLater = viewModel::addCurrentPageToReadLater,
                            onOpenHistory = { viewModel.openModal(BrowserModal.HISTORY) },
                            onOpenDownloads = { viewModel.openModal(BrowserModal.DOWNLOADS) },
                            onOpenSavedPages = {
                                viewModel.refreshSavedPagesList()
                                viewModel.openModal(BrowserModal.SAVED_PAGES)
                            },
                            onSavePageOffline = viewModel::saveCurrentPageOffline,
                            onOpenFindInPage = viewModel::openFindInPage,
                            onOpenTranslatePage = { viewModel.openModal(BrowserModal.TRANSLATE_PAGE) },
                            onFontSizeSmaller = { viewModel.adjustFontSize(-2) },
                            onFontSizeLarger = { viewModel.adjustFontSize(+2) },
                            onToggleLoadImages = viewModel::toggleLoadImages,
                            onViewPageSource = viewModel::openViewPageSource,
                            onOpenWebpageInfo = viewModel::openWebpageInfo,
                            onOpenScreenshots = {
                                viewModel.refreshScreenshotsList()
                                viewModel.openModal(BrowserModal.SCREENSHOTS)
                            },
                            onOpenUserscripts = { viewModel.openModal(BrowserModal.USERSCRIPTS) },
                            onSharePage = {
                                val tab = activeTab
                                if (tab != null && tab.url != BrowserConstants.HOME_URL) {
                                    onSharePage(tab.title.ifBlank { tab.url }, tab.url)
                                } else {
                                    viewModel.showToastMessage("Open a webpage to share")
                                }
                            },
                            onCopyLink = {
                                val url = activeTab?.url.orEmpty()
                                if (url.isNotBlank() && url != BrowserConstants.HOME_URL) {
                                    onCopyLink(url)
                                    viewModel.showToastMessage("Link copied to clipboard")
                                } else {
                                    viewModel.showToastMessage("Open a webpage to copy its link")
                                }
                            },
                            onPrintPage = {
                                val tab = activeTab
                                if (tab != null && tab.url != BrowserConstants.HOME_URL) {
                                    onPrintPage(tab.id, tab.title.ifBlank { tab.url })
                                } else {
                                    viewModel.showToastMessage("Open a webpage to print")
                                }
                            },
                            onOpenExternalApp = {
                                val url = activeTab?.url.orEmpty()
                                if (url.isNotBlank() && url != BrowserConstants.HOME_URL) {
                                    onOpenExternalApp(url)
                                } else {
                                    viewModel.showToastMessage("Open a webpage first")
                                }
                            },
                            onClearCache = { viewModel.clearWebCacheAndCookies(clearCookies = false, clearCache = true, clearSiteData = false) },
                            onFullscreenToggle = viewModel::toggleFullscreen,
                            onEnterPipMode = onEnterPipMode,
                            onCycleTheme = viewModel::cycleThemeMode,
                            onOpenSettings = { viewModel.openModal(BrowserModal.SETTINGS) },
                            onSecurityBadgeClick = viewModel::openWebpageInfo,
                            onOpenHudStudio = { viewModel.openModal(BrowserModal.HUD_EDITOR) },
                            onOpenPopupEditor = { viewModel.openPopupVisualEditor(HudPopupId.MAIN_MENU) },
                            onVoiceSearch = onVoiceSearch,
                            onCycleSearchEngine = {
                                val all = SearchEngine.entries
                                val next = all[(all.indexOf(settings.searchEngine) + 1) % all.size]
                                viewModel.updateSettings { it.copy(searchEngine = next) }
                            },
                            hideIntegratedAddressBar = hideAddressBar,
                            onInvokeExtraAction = ::dispatchHudAction
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (showChrome) {
                        if (activeHudProfile.showTabBar) {
                            HudInteractiveChromeWrapper(
                                targetId = HudTargetId.TAB_BAR,
                                isLiveEditMode = hudWorkspace.isLiveVisualEditMode,
                                isSelected = hudWorkspace.selectedEditTarget == HudTargetId.TAB_BAR,
                                onSelectTarget = viewModel::selectHudEditTarget,
                                onOpenInspector = { viewModel.openModal(BrowserModal.HUD_EDITOR) },
                                onResizeDelta = { _, dh ->
                                    viewModel.updateHudWorkspace(recordHistory = false) { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p ->
                                            val c = p.component(HudTargetId.TAB_BAR)
                                            p.copy(components = p.components + (HudTargetId.TAB_BAR to c.copy(heightDp = (c.heightDp + dh).coerceIn(30, 64)).clamped()))
                                        }
                                    }
                                }
                            ) {
                                BrowserTabBar(
                                    tabs = tabs,
                                    activeTabId = activeTabId,
                                    favicons = favicons,
                                    isIncognitoSession = isIncognitoActive,
                                    themeMode = settings.themeMode,
                                    isCompactChrome = !isDesktopHudEffective,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::closeTab,
                                    onNewTab = { viewModel.openNewTab(isIncognito = isIncognitoActive) },
                                    onTabSearch = { viewModel.openModal(BrowserModal.TAB_SEARCH) },
                                    onCycleTheme = viewModel::cycleThemeMode,
                                    onMinimizeWindow = onMinimizeWindow,
                                    onSmallWindowPip = onEnterPipMode,
                                    onToggleBigRestore = viewModel::toggleCompactLayout,
                                    onFullscreenToggle = viewModel::toggleFullscreen,
                                    onCloseWindow = { viewModel.openModal(BrowserModal.CLOSE_CONFIRM) }
                                )
                            }
                        }

                        if (!isBottomAddressBar) {
                            RenderBrowserToolbar(
                                isBottomBar = false,
                                hideAddressBar = isMiddleSearch || activeHudProfile.searchBar.standaloneBar
                            )
                        }

                        if ((activeHudProfile.searchBar.standaloneBar && !isMiddleSearch && !isBottomAddressBar) &&
                            activeHudProfile.searchBar.visible
                        ) {
                            HudInteractiveChromeWrapper(
                                targetId = HudTargetId.SEARCH_BAR,
                                isLiveEditMode = hudWorkspace.isLiveVisualEditMode,
                                isSelected = hudWorkspace.selectedEditTarget == HudTargetId.SEARCH_BAR,
                                onSelectTarget = viewModel::selectHudEditTarget,
                                onOpenInspector = { viewModel.openModal(BrowserModal.HUD_EDITOR) }
                            ) {
                                Surface(color = palette.toolbarBackground, modifier = Modifier.fillMaxWidth()) {
                                    AddressBar(
                                        input = addressInput,
                                        currentUrl = activeTab?.url ?: "",
                                        searchEngineName = settings.searchEngine.displayName,
                                        isBookmarked = isCurrentBookmarked,
                                        isDesktopMode = activeTab?.isDesktopMode ?: true,
                                        isCompactChrome = !isDesktopHudEffective || !settings.toolbarShowDesktopToggle,
                                        zoomPercent = activeTab?.zoomPercent ?: 100,
                                        hasSslError = !activeTab?.sslErrorMessage.isNullOrBlank(),
                                        suggestions = suggestions,
                                        showSuggestions = showSuggestions,
                                        focusRequester = addressFocusRequester,
                                        isBottomBar = false,
                                        gestureSwipeTabSwitchEnabled = settings.gestureSwipeTabSwitchEnabled,
                                        onSwipeNextTab = viewModel::switchToNextTab,
                                        onSwipePrevTab = viewModel::switchToPreviousTab,
                                        onInputChange = viewModel::onAddressInputChanged,
                                        onSubmit = viewModel::navigateFromAddressBar,
                                        onSuggestionSelected = { s -> viewModel.navigateFromAddressBar(s.url ?: s.text) },
                                        onDismissSuggestions = viewModel::dismissSuggestions,
                                        onToggleBookmark = viewModel::toggleCurrentPageBookmark,
                                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                                        onZoomClick = { viewModel.adjustZoom(-10) },
                                        onSecurityBadgeClick = viewModel::openWebpageInfo,
                                        onVoiceSearch = onVoiceSearch,
                                        pageTitle = activeTab?.title ?: "",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (activeHudProfile.showQuickActionsBar) {
                            HudQuickActionsStrip(
                                profile = activeHudProfile,
                                onInvokeAction = ::dispatchHudAction
                            )
                        }

                        if (isDesktopHudEffective &&
                            activeHudProfile.showBookmarkBar &&
                            settings.showBookmarkBar &&
                            bookmarks.isNotEmpty() &&
                            !isIncognitoActive
                        ) {
                            DesktopBookmarkBar(
                                bookmarks = bookmarks,
                                onOpenBookmark = viewModel::navigateToUrl,
                                onManageBookmarks = { viewModel.openModal(BrowserModal.BOOKMARKS) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (showChrome && activeHudProfile.showSidePanel && !activeHudProfile.sidePanelOnRight) {
                            HudDesktopSidePanel(
                                profile = activeHudProfile,
                                bookmarks = bookmarks,
                                history = history,
                                downloads = downloads,
                                readLaterItems = readLaterItems,
                                onSelectTab = { nextTab ->
                                    viewModel.updateHudWorkspace(recordHistory = false) { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p -> p.copy(sidePanelTab = nextTab) }
                                    }
                                },
                                onOpenUrl = viewModel::navigateToUrl,
                                onCloseSidePanel = {
                                    viewModel.updateHudWorkspace { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p -> p.copy(showSidePanel = false) }
                                    }
                                }
                            )
                        }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(palette.activeTabBackground)
                    ) {
                        val current = activeTab
                        when {
                            current == null || current.url == BrowserConstants.HOME_URL -> {
                                DesktopHomepage(
                                    isIncognito = current?.isIncognito == true,
                                    settings = settings,
                                    shortcuts = shortcuts,
                                    bookmarks = bookmarks,
                                    recentHistory = history,
                                    customBackgroundBitmap = customBg,
                                    onSearchSubmit = viewModel::navigateFromAddressBar,
                                    onVoiceSearch = onVoiceSearch,
                                    onOpenUrl = viewModel::navigateToUrl,
                                    onAddShortcut = { viewModel.openModal(BrowserModal.ADD_SHORTCUT) },
                                    onDeleteShortcut = viewModel::deleteShortcut,
                                    onOpenCustomize = { viewModel.openModal(BrowserModal.CUSTOMIZE_HOMEPAGE) },
                                    onOpenDownloads = { viewModel.openModal(BrowserModal.DOWNLOADS) },
                                    onOpenGoogleApps = { viewModel.openModal(BrowserModal.GOOGLE_APPS) },
                                    onOpenIncognitoInfo = { viewModel.openModal(BrowserModal.INCOGNITO_INFO) }
                                )
                            }

                            !current.rendererTerminatedMessage.isNullOrBlank() -> {
                                RendererTerminatedPage(
                                    message = current.rendererTerminatedMessage,
                                    softwareRenderingEnabled = settings.webViewSoftwareRendering,
                                    onReload = { viewModel.reloadRecoveredTab(current.id) },
                                    onEnableCompatibilityRendering = {
                                        viewModel.enableCompatibilityRenderingAndReload(current.id)
                                    },
                                    onGoHome = viewModel::goHome
                                )
                            }

                            !current.safeBrowsingWarningUrl.isNullOrBlank() -> {
                                SafeBrowsingWarningPage(
                                    url = current.safeBrowsingWarningUrl,
                                    threatLabel = current.safeBrowsingThreatLabel ?: "Dangerous site warning",
                                    onBackToSafety = { viewModel.resolveSafeBrowsingWarning(current.id, proceed = false) },
                                    onIgnoreRisk = { viewModel.resolveSafeBrowsingWarning(current.id, proceed = true) }
                                )
                            }

                            !current.httpsUpgradeFailedUrl.isNullOrBlank() &&
                                !current.httpsFallbackOriginalUrl.isNullOrBlank() -> {
                                HttpsOnlyWarningPage(
                                    httpsUrl = current.httpsUpgradeFailedUrl,
                                    httpUrl = current.httpsFallbackOriginalUrl,
                                    onGoBack = { viewModel.goBackFromSecurityWarning(current.id) },
                                    onContinueHttp = { viewModel.allowHttpFallbackForCurrentTab(current.id) }
                                )
                            }

                            !current.sslErrorMessage.isNullOrBlank() -> {
                                SslErrorWarningPage(
                                    failingUrl = current.sslErrorFailingUrl.orEmpty(),
                                    message = current.sslErrorMessage,
                                    onBackToSafety = { viewModel.cancelPendingSslError(current.id) },
                                    onProceedTemporary = { viewModel.proceedPendingSslError(current.id) }
                                )
                            }

                            !current.errorMessage.isNullOrBlank() -> {
                                val targetUrl = current.failingUrl ?: current.url
                                when (current.networkErrorKind) {
                                    NetworkErrorKind.NO_INTERNET -> NoInternetPage(
                                        failingUrl = targetUrl,
                                        onRetry = viewModel::refreshOrStop,
                                        onGoHome = viewModel::goHome
                                    )
                                    NetworkErrorKind.TIMED_OUT -> TimeoutErrorPage(
                                        failingUrl = targetUrl,
                                        errorMessage = current.errorMessage,
                                        onRetry = viewModel::refreshOrStop,
                                        onGoHome = viewModel::goHome
                                    )
                                    else -> NetworkErrorPage(
                                        errorKind = current.networkErrorKind,
                                        failingUrl = targetUrl,
                                        errorMessage = current.errorMessage,
                                        errorCode = current.networkErrorCode,
                                        onRetry = viewModel::refreshOrStop,
                                        onSearchWeb = if (current.networkErrorKind == NetworkErrorKind.HOST_NOT_FOUND) {
                                            {
                                                val hostQuery = runCatching { Uri.parse(targetUrl).host }
                                                    .getOrNull()
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: targetUrl
                                                viewModel.navigateFromAddressBar(hostQuery)
                                            }
                                        } else {
                                            null
                                        },
                                        onGoHome = viewModel::goHome
                                    )
                                }
                            }

                            else -> {
                                key(current.id, current.webViewGeneration) {
                                    AndroidView(
                                        factory = { viewModel.getOrCreateActiveWebView(current) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                val showLoadingOverlay = current.isLoading &&
                                    !current.hasCommittedContent &&
                                    current.url != BrowserConstants.HOME_URL

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showLoadingOverlay,
                                    enter = fadeIn(tween(150)),
                                    exit = fadeOut(tween(220))
                                ) {
                                    PageLoadingOverlay(
                                        url = current.url,
                                        progress = current.progress,
                                        onCancel = viewModel::refreshOrStop
                                    )
                                }
                            }
                        }

                        val showUnresponsiveBanner = current != null &&
                            current.isRendererUnresponsive &&
                            current.rendererTerminatedMessage.isNullOrBlank() &&
                            !isInPictureInPicture

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showUnresponsiveBanner,
                            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(12.dp)
                        ) {
                            val bannerTabId = current?.id
                            if (bannerTabId != null) {
                                RendererUnresponsiveBanner(
                                    softwareRenderingEnabled = settings.webViewSoftwareRendering,
                                    onWait = { viewModel.dismissUnresponsiveWarning(bannerTabId) },
                                    onReload = { viewModel.reloadRecoveredTab(bannerTabId) },
                                    onEnableCompatibilityRendering = {
                                        viewModel.enableCompatibilityRenderingAndReload(bannerTabId)
                                    }
                                )
                            }
                        }

                        // Edge Swipe Back / Forward & Top Pull-to-Refresh Gestures
                        if (showChrome && !isInPictureInPicture && current != null && current.url != BrowserConstants.HOME_URL) {
                            if (settings.gestureSwipeNavEnabled) {
                                var leftDragAccum by remember(current.id) { mutableStateOf(0f) }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(20.dp)
                                        .height(220.dp)
                                        .pointerInput(current.id, settings.gestureSwipeNavEnabled) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { leftDragAccum = 0f },
                                                onHorizontalDrag = { _, dragAmount -> leftDragAccum += dragAmount },
                                                onDragEnd = {
                                                    if (leftDragAccum > 68f) {
                                                        viewModel.goBack()
                                                    }
                                                    leftDragAccum = 0f
                                                }
                                            )
                                        }
                                )
                                var rightDragAccum by remember(current.id) { mutableStateOf(0f) }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(20.dp)
                                        .height(220.dp)
                                        .pointerInput(current.id, settings.gestureSwipeNavEnabled) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { rightDragAccum = 0f },
                                                onHorizontalDrag = { _, dragAmount -> rightDragAccum += dragAmount },
                                                onDragEnd = {
                                                    if (rightDragAccum < -68f) {
                                                        viewModel.goForward()
                                                    }
                                                    rightDragAccum = 0f
                                                }
                                            )
                                        }
                                )
                            }
                            if (settings.gesturePullToRefreshEnabled) {
                                var pullDownAccum by remember(current.id) { mutableStateOf(0f) }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .height(16.dp)
                                        .pointerInput(current.id, settings.gesturePullToRefreshEnabled) {
                                            detectVerticalDragGestures(
                                                onDragStart = { pullDownAccum = 0f },
                                                onVerticalDrag = { _, dragAmount -> pullDownAccum += dragAmount },
                                                onDragEnd = {
                                                    if (pullDownAccum > 80f) {
                                                        viewModel.refreshOrStop()
                                                    }
                                                    pullDownAccum = 0f
                                                }
                                            )
                                        }
                                )
                            }
                        }

                        // Find in Page Bar
                        androidx.compose.animation.AnimatedVisibility(
                            visible = findInPageState.visible && !isInPictureInPicture,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                            modifier = Modifier
                                .align(if (isBottomAddressBar) Alignment.BottomCenter else Alignment.TopCenter)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            FindInPageBar(
                                state = findInPageState,
                                onQueryChange = viewModel::updateFindQuery,
                                onPrevious = viewModel::findPreviousMatch,
                                onNext = viewModel::findNextMatch,
                                onClose = viewModel::closeFindInPage
                            )
                        }

                        // Fullscreen floating reveal zone + auto-hiding Exit Full Screen pill
                        if (windowControls.isFullscreen && !isInPictureInPicture) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        viewModel.setShowExitFullscreenChip(true)
                                    }
                            )

                            androidx.compose.animation.AnimatedVisibility(
                                visible = windowControls.showExitFullscreenChip,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = palette.toolbarBackground.copy(alpha = 0.94f),
                                    shadowElevation = 6.dp,
                                    border = BorderStroke(1.dp, palette.dividerColor),
                                    modifier = Modifier
                                        .clickable { viewModel.exitFullscreen() }
                                        .testTag("exit_fullscreen_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.FullscreenExit(),
                                            contentDescription = stringResource(R.string.window_ctrl_exit_fullscreen),
                                            tint = palette.accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.window_ctrl_exit_fullscreen),
                                            color = palette.primaryText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        // Middle Standalone Search Bar Option
                        if (showChrome && isMiddleSearch && activeHudProfile.searchBar.visible) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.toolbarBackground.copy(alpha = 0.94f),
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth(0.92f)
                                    .testTag("middle_search_bar_container")
                            ) {
                                AddressBar(
                                    input = addressInput,
                                    currentUrl = activeTab?.url ?: "",
                                    searchEngineName = settings.searchEngine.displayName,
                                    isBookmarked = isCurrentBookmarked,
                                    isDesktopMode = activeTab?.isDesktopMode ?: true,
                                    isCompactChrome = !isDesktopHudEffective || !settings.toolbarShowDesktopToggle,
                                    zoomPercent = activeTab?.zoomPercent ?: 100,
                                    hasSslError = !activeTab?.sslErrorMessage.isNullOrBlank(),
                                    suggestions = suggestions,
                                    showSuggestions = showSuggestions,
                                    focusRequester = addressFocusRequester,
                                    isBottomBar = false,
                                    gestureSwipeTabSwitchEnabled = settings.gestureSwipeTabSwitchEnabled,
                                    onSwipeNextTab = viewModel::switchToNextTab,
                                    onSwipePrevTab = viewModel::switchToPreviousTab,
                                    onInputChange = viewModel::onAddressInputChanged,
                                    onSubmit = viewModel::navigateFromAddressBar,
                                    onSuggestionSelected = { s -> viewModel.navigateFromAddressBar(s.url ?: s.text) },
                                    onDismissSuggestions = viewModel::dismissSuggestions,
                                    onToggleBookmark = viewModel::toggleCurrentPageBookmark,
                                    onToggleDesktopMode = viewModel::toggleDesktopMode,
                                    onZoomClick = { viewModel.adjustZoom(-10) },
                                    onSecurityBadgeClick = viewModel::openWebpageInfo,
                                    onVoiceSearch = onVoiceSearch,
                                    pageTitle = activeTab?.title ?: "",
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        // Draggable Floating Toolbar Overlay
                        if (showChrome && activeHudProfile.showFloatingToolbar) {
                            HudFloatingToolbarOverlay(
                                profile = activeHudProfile,
                                onDragDelta = { dx, dy ->
                                    viewModel.updateHudWorkspace(recordHistory = false) { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p ->
                                            val tb = p.toolbar(HudTargetId.FLOATING_TOOLBAR)
                                            val snapped = HudLayoutGeometry.snapDragWithGuides(
                                                rawX = tb.xOffsetDp + dx,
                                                rawY = tb.yOffsetDp + dy,
                                                snapEnabled = p.gridSnapEnabled,
                                                gridDp = p.gridSizeDp,
                                                maxX = 160f,
                                                maxY = 220f
                                            )
                                            p.copy(toolbars = p.toolbars + (HudTargetId.FLOATING_TOOLBAR to tb.copy(xOffsetDp = snapped.xDp, yOffsetDp = snapped.yDp).clamped()))
                                        }
                                    }
                                },
                                onInvokeAction = ::dispatchHudAction,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                            )
                        }

                        // On-Screen Live Visual HUD Edit Banner
                        if (hudWorkspace.isLiveVisualEditMode) {
                            HudLiveEditFloatingBanner(
                                selectedTarget = hudWorkspace.selectedEditTarget,
                                canUndo = canHudUndo,
                                canRedo = canHudRedo,
                                onUndo = viewModel::undoHudChange,
                                onRedo = viewModel::redoHudChange,
                                onOpenStudio = { viewModel.openModal(BrowserModal.HUD_EDITOR) },
                                onResetProfile = viewModel::resetActiveHudProfileToDefault,
                                onAdjustHeight = { dh ->
                                    val target = hudWorkspace.selectedEditTarget ?: return@HudLiveEditFloatingBanner
                                    viewModel.updateHudWorkspace { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p ->
                                            if (target in p.toolbars) {
                                                val tb = p.toolbar(target)
                                                p.copy(toolbars = p.toolbars + (target to tb.copy(heightDp = tb.heightDp + dh).clamped()))
                                            } else {
                                                val c = p.component(target)
                                                p.copy(components = p.components + (target to c.copy(heightDp = c.heightDp + dh).clamped()))
                                            }
                                        }
                                    }
                                },
                                onAdjustWidth = { dw ->
                                    val target = hudWorkspace.selectedEditTarget ?: return@HudLiveEditFloatingBanner
                                    viewModel.updateHudWorkspace { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p ->
                                            if (target in p.toolbars) {
                                                val tb = p.toolbar(target)
                                                p.copy(toolbars = p.toolbars + (target to tb.copy(widthPercent = tb.widthPercent + dw).clamped()))
                                            } else {
                                                val c = p.component(target)
                                                p.copy(components = p.components + (target to c.copy(widthPercent = c.widthPercent + dw).clamped()))
                                            }
                                        }
                                    }
                                },
                                onToggleVisibility = {
                                    val target = hudWorkspace.selectedEditTarget ?: return@HudLiveEditFloatingBanner
                                    viewModel.updateHudWorkspace { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p ->
                                            val c = p.component(target)
                                            var updated = p.copy(components = p.components + (target to c.copy(visible = !c.visible)))
                                            if (target == HudTargetId.TAB_BAR) updated = updated.copy(showTabBar = !c.visible)
                                            if (target == HudTargetId.BOTTOM_NAV_BAR) updated = updated.copy(showBottomNavBar = !c.visible)
                                            updated
                                        }
                                    }
                                },
                                onDone = { viewModel.setLiveVisualEditMode(false) },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 10.dp)
                            )
                        }
                    }

                        if (showChrome && activeHudProfile.showSidePanel && activeHudProfile.sidePanelOnRight) {
                            HudDesktopSidePanel(
                                profile = activeHudProfile,
                                bookmarks = bookmarks,
                                history = history,
                                downloads = downloads,
                                readLaterItems = readLaterItems,
                                onSelectTab = { nextTab ->
                                    viewModel.updateHudWorkspace(recordHistory = false) { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p -> p.copy(sidePanelTab = nextTab) }
                                    }
                                },
                                onOpenUrl = viewModel::navigateToUrl,
                                onCloseSidePanel = {
                                    viewModel.updateHudWorkspace { w ->
                                        w.updateActiveProfile(isDesktopHudEffective) { p -> p.copy(showSidePanel = false) }
                                    }
                                }
                            )
                        }
                    }

                    if (showChrome && isBottomAddressBar) {
                        RenderBrowserToolbar(isBottomBar = true)
                    }

                    if (showChrome && !isDesktopHudEffective && activeHudProfile.showBottomNavBar) {
                        val bottomTab = activeTab
                        val canGoBack = bottomTab?.canGoBack == true ||
                            (bottomTab != null && bottomTab.url != BrowserConstants.HOME_URL)
                        HudInteractiveChromeWrapper(
                            targetId = HudTargetId.BOTTOM_NAV_BAR,
                            isLiveEditMode = hudWorkspace.isLiveVisualEditMode,
                            isSelected = hudWorkspace.selectedEditTarget == HudTargetId.BOTTOM_NAV_BAR,
                            onSelectTarget = viewModel::selectHudEditTarget,
                            onOpenInspector = { viewModel.openModal(BrowserModal.HUD_EDITOR) }
                        ) {
                            CompactBottomNavBar(
                                canGoBack = canGoBack,
                                canGoForward = bottomTab?.canGoForward == true,
                                tabCount = tabs.size,
                                onBack = { viewModel.goBack() },
                                onForward = { viewModel.goForward() },
                                onHome = { viewModel.goHome() },
                                onShowTabs = { viewModel.openModal(BrowserModal.TAB_SEARCH) },
                                onNewTab = { viewModel.openNewTab(isIncognito = isIncognitoActive) }
                            )
                        }
                    }
                }

                if (!isInPictureInPicture) {
                    if (activeModal == BrowserModal.SETTINGS) {
                        BrowserSettingsScreen(
                            settings = settings,
                            filterLists = filterLists,
                            isUpdatingFilters = isUpdatingFilters,
                            loadedFilterRuleCount = loadedFilterRuleCount,
                            storageUsage = storageUsage,
                            isDefaultBrowser = isDefaultBrowser,
                            onValidateCustomSearch = viewModel::validateCustomSearchTemplate,
                            onUpdateSettings = viewModel::updateSettings,
                            onUpdateFiltersNow = viewModel::updateAdBlockFiltersNow,
                            onApplyCustomAdBlockRules = viewModel::updateCustomAdBlockRules,
                            onClearSiteData = viewModel::clearWebCacheAndCookies,
                            onOpenClearBrowsingData = { viewModel.openModal(BrowserModal.CLEAR_BROWSING_DATA) },
                            onOpenSitePermissions = { viewModel.openModal(BrowserModal.SITE_PERMISSIONS) },
                            onOpenUserscripts = { viewModel.openModal(BrowserModal.USERSCRIPTS) },
                            onOpenCustomizeHomepage = { viewModel.openModal(BrowserModal.CUSTOMIZE_HOMEPAGE) },
                            onOpenDownloads = { viewModel.openModal(BrowserModal.DOWNLOADS) },
                            onRequestDefaultBrowser = onRequestDefaultBrowser,
                            onOpenAutofillSettings = onOpenAutofillSettings,
                            onOpenAppNotificationSettings = onOpenAppNotificationSettings,
                            onRefreshStorageUsage = viewModel::refreshStorageUsage,
                            onImportBookmarks = onImportBookmarks,
                            onExportBookmarks = onExportBookmarks,
                            onBackupSettings = onBackupSettings,
                            onRestoreSettings = onRestoreSettings,
                            onOpenHudStudio = { viewModel.openModal(BrowserModal.HUD_EDITOR) },
                            onOpenPopupEditor = { viewModel.openPopupVisualEditor(HudPopupId.MAIN_MENU) },
                            onTrimMemory = viewModel::onTrimMemory,
                            onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                        )
                    } else if (activeModal == BrowserModal.SITE_PERMISSIONS) {
                        SiteSettingsScreen(
                            settings = settings,
                            knownSiteHosts = knownSiteHosts,
                            siteControls = siteControls,
                            sitePermissions = sitePermissions,
                            permanentlyDeniedAndroidPerms = permanentlyDeniedPermissions,
                            onUpdateSettings = viewModel::updateSettings,
                            onSetSitePermission = viewModel::setSitePermission,
                            onRevokeSitePermission = viewModel::revokeSitePermission,
                            onSetSiteAdBlock = viewModel::setSiteAdBlockEnabled,
                            onSetSiteJsOverride = viewModel::setSiteJavaScriptOverride,
                            onSetSiteImagesOverride = viewModel::setSiteLoadImagesOverride,
                            onSetSitePopupsOverride = viewModel::setSitePopupsOverride,
                            onSetSiteSoundOverride = viewModel::setSiteSoundOverride,
                            onSetSiteAutoDownloadsOverride = viewModel::setSiteAutoDownloadsOverride,
                            onSetSiteThirdPartyCookiesOverride = viewModel::setSiteThirdPartyCookiesOverride,
                            onSetSiteDarkOverride = viewModel::setSiteDarkModeOverride,
                            onSetSiteDesktopOverride = viewModel::setSiteDesktopModeOverride,
                            onSetSiteInsecureOverride = viewModel::setSiteAllowInsecureContent,
                            onClearSiteCookies = viewModel::clearCookiesForSite,
                            onClearSiteData = viewModel::clearSiteDataForSite,
                            onClearBrowserCache = viewModel::clearBrowserCacheOnly,
                            onResetSite = viewModel::resetSiteSettingsAndPermissions,
                            onClearAllPermissions = viewModel::clearAllSitePermissions,
                            onOpenAppSystemSettings = onOpenAppSystemSettings,
                            onOpenAppNotificationSettings = onOpenAppNotificationSettings,
                            onDismiss = { viewModel.openModal(BrowserModal.SETTINGS) }
                        )
                    }
                }
            }
        }

        if (!isInPictureInPicture) {
            when (activeModal) {
                BrowserModal.SITE_CONTROLS -> SiteControlsBottomSheet(
                    pageHost = currentHost,
                    isIncognito = isIncognitoActive,
                    globalAdBlockEnabled = settings.adBlockEnabled,
                    siteAdBlockEnabled = siteAdBlockEnabled,
                    siteDarkModeOverride = siteDarkOverride,
                    siteAllowInsecureContent = siteAllowInsecureContent,
                    siteDesktopModeOverride = siteDesktopOverride,
                    siteJavaScriptOverride = siteJsOverride,
                    siteLoadImagesOverride = siteImagesOverride,
                    sitePopupsOverride = sitePopupsOverride,
                    siteSoundOverride = siteSoundOverride,
                    siteAutoDownloadsOverride = siteAutoDownloadsOverride,
                    siteThirdPartyCookiesOverride = siteThirdPartyCookiesOverride,
                    tabStats = currentTabStats,
                    onToggleSiteAdBlock = { enabled ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteAdBlockEnabled(currentHost, enabled)
                        }
                    },
                    onSelectSiteThemeOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteDarkModeOverride(currentHost, mode)
                        }
                    },
                    onToggleAllowInsecureContent = { allow ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteAllowInsecureContent(currentHost, allow)
                        }
                    },
                    onSelectSiteDesktopOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteDesktopModeOverride(currentHost, mode)
                        }
                    },
                    onSelectSiteJsOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteJavaScriptOverride(currentHost, mode)
                        }
                    },
                    onSelectSiteImagesOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteLoadImagesOverride(currentHost, mode)
                        }
                    },
                    onSelectSitePopupsOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSitePopupsOverride(currentHost, mode)
                        }
                    },
                    onSelectSiteSoundOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteSoundOverride(currentHost, mode)
                        }
                    },
                    onSelectSiteAutoDownloadsOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteAutoDownloadsOverride(currentHost, mode)
                        }
                    },
                    onSelectSiteThirdPartyCookiesOverride = { mode ->
                        if (currentHost.isNotBlank()) {
                            viewModel.setSiteThirdPartyCookiesOverride(currentHost, mode)
                        }
                    },
                    onOpenSitePermissions = { viewModel.openModal(BrowserModal.SITE_PERMISSIONS) },
                    onOpenSettings = { viewModel.openModal(BrowserModal.SETTINGS) },
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.CLOSE_CONFIRM -> CloseConfirmDialog(
                    tabCount = tabs.size,
                    onCloseThisTab = {
                        viewModel.openModal(BrowserModal.NONE)
                        activeTab?.let { viewModel.closeTab(it.id) }
                    },
                    onCloseAllTabs = {
                        viewModel.openModal(BrowserModal.NONE)
                        viewModel.closeAllTabs()
                    },
                    onExitApp = {
                        viewModel.openModal(BrowserModal.NONE)
                        onExitApp()
                    },
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.TAB_SEARCH -> TabSearchDialog(
                    tabs = tabs,
                    activeTabId = activeTabId,
                    recentlyClosedTabs = recentlyClosedTabs,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onReopenClosedTab = { recordId -> viewModel.reopenClosedTab(recordId) },
                    onNewTab = { viewModel.openNewTab(isIncognito = false) },
                    onNewIncognitoTab = { viewModel.openNewTab(isIncognito = true) },
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.BOOKMARKS -> BookmarksManagerDialog(
                    folders = folders,
                    bookmarks = bookmarks,
                    onOpenUrl = viewModel::navigateToUrl,
                    onEditBookmark = viewModel::openEditBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onCreateFolder = viewModel::createBookmarkFolder,
                    onDeleteFolder = viewModel::deleteBookmarkFolder,
                    onImportBookmarks = onImportBookmarks,
                    onExportBookmarks = onExportBookmarks,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.EDIT_BOOKMARK -> EditBookmarkDialog(
                    initial = editingBookmark,
                    defaultTitle = activeTab?.title ?: "",
                    defaultUrl = activeTab?.url?.takeIf { it != BrowserConstants.HOME_URL } ?: "https://",
                    folders = folders,
                    onSave = viewModel::saveBookmark,
                    onDismiss = { viewModel.openModal(BrowserModal.BOOKMARKS) }
                )

                BrowserModal.HISTORY -> HistoryManagerDialog(
                    history = history,
                    onOpenUrl = viewModel::navigateToUrl,
                    onDeleteItem = viewModel::deleteHistoryItem,
                    onClearRange = viewModel::clearHistory,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.DOWNLOADS -> DownloadsBottomSheet(
                    downloads = downloads,
                    onOpenFile = viewModel::requestOpenDownloadedFile,
                    onShareFile = viewModel::shareDownloadedFile,
                    onPauseDownload = viewModel::pauseDownload,
                    onResumeDownload = viewModel::resumeDownload,
                    onRetry = viewModel::retryDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onConfirmDelete = viewModel::confirmDeleteDownload,
                    onOpenSystemDownloads = viewModel::openSystemDownloads,
                    onClearCompleted = viewModel::clearDownloadHistory,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.SCREENSHOTS -> ScreenshotStudioBottomSheet(
                    canCaptureWebPage = activeTab?.url != null && activeTab?.url != BrowserConstants.HOME_URL,
                    isCapturing = isCapturingScreenshot,
                    latestScreenshot = latestScreenshot,
                    screenshots = screenshots,
                    onCaptureVisible = onCaptureVisibleScreenshot,
                    onCaptureFullPage = onCaptureFullPageScreenshot,
                    onShareScreenshot = viewModel::shareScreenshot,
                    onOpenScreenshot = viewModel::openScreenshot,
                    onDeleteScreenshot = viewModel::deleteScreenshot,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.ADD_SHORTCUT -> AddShortcutDialog(
                    onSave = viewModel::saveShortcut,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.CUSTOMIZE_HOMEPAGE -> CustomizeHomepageDialog(
                    settings = settings,
                    isWallpaperMissing = viewModel.isWallpaperMissing(),
                    onUpdateSettings = viewModel::updateSettings,
                    onPickWallpaperImage = onPickWallpaperImage,
                    onClearWallpaper = viewModel::clearLocalWallpaper,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.GOOGLE_APPS -> GoogleAppsLauncherDialog(
                    onOpenUrl = viewModel::navigateToUrl,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.INCOGNITO_INFO -> IncognitoDisclosureDialog(
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.SECURITY_INFO -> SecurityStatusDialog(
                    url = activeTab?.url ?: "",
                    sslErrorMessage = activeTab?.sslErrorMessage,
                    safeBrowsingEnabled = settings.safeBrowsingEnabled,
                    adBlockEnabled = settings.adBlockEnabled,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.CLEAR_BROWSING_DATA -> ClearBrowsingDataDialog(
                    onClear = viewModel::clearBrowsingData,
                    onDismiss = { viewModel.openModal(BrowserModal.SETTINGS) }
                )

                BrowserModal.READ_LATER -> ReadLaterDialog(
                    items = readLaterItems,
                    canAddCurrentPage = activeTab?.url != null && activeTab?.url != BrowserConstants.HOME_URL,
                    onAddCurrentPage = viewModel::addCurrentPageToReadLater,
                    onOpenUrl = viewModel::navigateToUrl,
                    onToggleRead = viewModel::toggleReadLaterDone,
                    onDelete = viewModel::deleteReadLater,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.SAVED_PAGES -> SavedPagesDialog(
                    items = savedWebPages,
                    canSaveCurrentPage = activeTab?.url != null && activeTab?.url != BrowserConstants.HOME_URL,
                    onSaveCurrentPage = viewModel::saveCurrentPageOffline,
                    onOpenSavedPage = viewModel::openSavedPage,
                    onDeleteSavedPage = viewModel::deleteSavedPage,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.USERSCRIPTS -> UserscriptsDialog(
                    scripts = userscripts,
                    onSaveScript = viewModel::saveUserscript,
                    onToggleEnabled = viewModel::toggleUserscriptEnabled,
                    onDeleteScript = viewModel::deleteUserscript,
                    onImportScriptFile = onImportUserscript,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.TRANSLATE_PAGE -> TranslatePageDialog(
                    currentUrl = activeTab?.url ?: "",
                    isTranslated = activeTab?.id?.let { translatedTabOriginalUrls.containsKey(it) } == true,
                    onTranslateLanguage = viewModel::translateCurrentPage,
                    onRestoreOriginal = viewModel::restoreOriginalUntranslatedPage,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.WEB_PAGE_INFO -> webPageInfo?.let { info ->
                    WebpageInfoDialog(
                        info = info,
                        onCopyUrl = { url ->
                            onCopyLink(url)
                            viewModel.showToastMessage("URL copied to clipboard")
                        },
                        onOpenSiteControls = { viewModel.openModal(BrowserModal.SITE_CONTROLS) },
                        onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                    )
                }

                BrowserModal.HUD_EDITOR -> HudStudioModal(
                    workspace = hudWorkspace,
                    isDesktopEffective = isDesktopHudEffective,
                    canUndo = canHudUndo,
                    canRedo = canHudRedo,
                    onUndo = viewModel::undoHudChange,
                    onRedo = viewModel::redoHudChange,
                    onSetProfileMode = viewModel::setHudProfileMode,
                    onApplyPreset = viewModel::applyHudPreset,
                    onUpdateProfile = { isDesktopTarget, transform ->
                        viewModel.updateHudWorkspace { w ->
                            if (isDesktopTarget) {
                                w.copy(desktopProfile = transform(w.desktopProfile))
                            } else {
                                w.copy(mobileProfile = transform(w.mobileProfile))
                            }
                        }
                    },
                    onUpdateThemeVars = { vars ->
                        viewModel.updateHudWorkspace { it.copy(themeVariables = vars) }
                    },
                    onApplyCode = viewModel::applyHudCode,
                    onSaveLayoutProfile = viewModel::saveCurrentHudLayout,
                    onLoadLayoutProfile = viewModel::loadSavedHudLayout,
                    onDeleteLayoutProfile = viewModel::deleteSavedHudLayout,
                    onResetProfile = viewModel::resetActiveHudProfileToDefault,
                    onEnterLiveDragMode = {
                        viewModel.setLiveVisualEditMode(true, HudTargetId.TOP_TOOLBAR)
                    },
                    onOpenPopupEditor = { pid -> viewModel.openPopupVisualEditor(pid) },
                    onExportConfigJson = onExportHudConfig,
                    onImportConfigJson = onImportHudConfig,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.POPUP_EDITOR -> LivePopupEditorModal(
                    workspace = hudWorkspace,
                    initialPopupId = hudWorkspace.livePopupEditId ?: HudPopupId.MAIN_MENU,
                    isDesktopEffective = isDesktopHudEffective,
                    onApplyPopupConfig = viewModel::updatePopupConfig,
                    onUpdateMenuActions = { transform ->
                        viewModel.updateHudWorkspace { w ->
                            w.updateActiveProfile(isDesktopHudEffective, transform)
                        }
                    },
                    onRestorePopupDefault = viewModel::restorePopupDefault,
                    onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                )

                BrowserModal.NONE,
                BrowserModal.SETTINGS,
                BrowserModal.SITE_PERMISSIONS -> Unit
            }

            pageSourceState?.let { srcState ->
                ViewSourceDialog(
                    state = srcState,
                    onCopySource = { html ->
                        onCopyLink(html)
                        viewModel.showToastMessage("HTML source copied to clipboard")
                    },
                    onDismiss = viewModel::closeViewPageSource
                )
            }

            linkLongPressTarget?.let { target ->
                LinkContextMenuDialog(
                    target = target,
                    onOpenNewTab = { url ->
                        viewModel.openNewTab(url = url, isIncognito = isIncognitoActive)
                    },
                    onOpenBackgroundTab = { url ->
                        viewModel.openLinkInBackgroundTab(url = url, isIncognito = isIncognitoActive)
                    },
                    onOpenIncognitoTab = { url ->
                        viewModel.openNewTab(url = url, isIncognito = true)
                    },
                    onCopyLink = { url ->
                        onCopyLink(url)
                        viewModel.showToastMessage("Link copied to clipboard")
                    },
                    onShareLink = { url -> onSharePage(url, url) },
                    onDownloadUrl = viewModel::downloadResourceUrl,
                    onDismiss = viewModel::dismissLinkContextTarget
                )
            }

            pendingExternalScheme?.let { prompt ->
                ExternalSchemeConfirmDialog(
                    scheme = prompt.scheme,
                    url = prompt.url,
                    onConfirm = viewModel::confirmExternalScheme,
                    onDismiss = viewModel::dismissExternalScheme
                )
            }

            pendingSitePermission?.let { prompt ->
                SitePermissionPromptDialog(
                    prompt = prompt,
                    onDecision = viewModel::resolveSitePermissionPrompt
                )
            }

            pendingRiskyDownload?.let { prompt ->
                RiskyDownloadConfirmDialog(
                    prompt = prompt,
                    onConfirm = viewModel::confirmRiskyDownload,
                    onDismiss = viewModel::dismissRiskyDownload
                )
            }

            pendingApkInstall?.let { apkItem ->
                ApkInstallConfirmDialog(
                    item = apkItem,
                    onConfirm = viewModel::confirmApkInstall,
                    onDismiss = viewModel::dismissApkInstall
                )
            }

            pendingPermanentDeniedPrompt?.let { permLabel ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissPermanentPermissionSettings,
                    title = { Text("Permission Disabled in Android") },
                    text = {
                        Text(
                            "$permLabel permission is permanently denied at the Android system level. " +
                                "Open Android App Settings to allow it before granting access to websites."
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.dismissPermanentPermissionSettings()
                                onOpenAppSystemSettings()
                            },
                            modifier = Modifier.testTag("open_app_settings_confirm_button")
                        ) {
                            Text("Open App Settings")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissPermanentPermissionSettings) {
                            Text("Not now")
                        }
                    }
                )
            }
        }

        if (isAppLocked) {
            AppLockOverlay(
                isIncognitoOnly = false,
                onUnlock = viewModel::unlockAppWithBiometric
            )
        } else if (requiresIncognitoUnlock && isIncognitoActive) {
            AppLockOverlay(
                isIncognitoOnly = true,
                onUnlock = viewModel::unlockIncognitoWithBiometric
            )
        }
    }
    }
}

@Composable
private fun PageLoadingOverlay(
    url: String,
    progress: Int,
    onCancel: () -> Unit
) {
    val palette = LocalChromePalette.current
    val hostLabel = remember(url) {
        runCatching { Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: url
    }
    val pulseTransition = rememberInfiniteTransition(label = "loading_skeleton")
    val shimmerAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.activeTabBackground)
            .padding(24.dp)
            .testTag("page_loading_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.accentBlue.copy(alpha = 0.12f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.6.dp,
                        color = palette.accentBlue
                    )
                }
            }

            Text(
                text = stringResource(R.string.page_loading_title),
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = palette.primaryText,
                textAlign = TextAlign.Center
            )

            Text(
                text = hostLabel,
                fontSize = 13.sp,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            LinearProgressIndicator(
                progress = { (progress.coerceIn(8, 100) / 100f) },
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(4.dp),
                color = palette.accentBlue,
                trackColor = palette.dividerColor.copy(alpha = 0.4f)
            )

            // Subtle skeleton preview bars so screen never looks blank or broken
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceCard.copy(alpha = shimmerAlpha),
                border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(10.dp)
                            .background(palette.dividerColor.copy(alpha = shimmerAlpha), RoundedCornerShape(5.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(palette.dividerColor.copy(alpha = shimmerAlpha * 0.85f), RoundedCornerShape(4.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .height(8.dp)
                            .background(palette.dividerColor.copy(alpha = shimmerAlpha * 0.7f), RoundedCornerShape(4.dp))
                    )
                }
            }

            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("loading_stop_button")
            ) {
                Text(stringResource(R.string.page_loading_cancel), color = palette.secondaryText)
            }
        }
    }
}

@Composable
private fun NoInternetPage(
    failingUrl: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    val palette = LocalChromePalette.current
    ErrorScaffoldCard(
        icon = AppIcons.WifiOff(),
        iconTint = palette.accentBlue,
        title = stringResource(R.string.error_no_internet_title),
        subtitle = stringResource(R.string.error_no_internet_subtitle),
        detailText = stringResource(R.string.error_no_internet_tips),
        urlPreview = failingUrl,
        badgeText = "OFFLINE",
        onRetry = onRetry,
        onGoHome = onGoHome,
        cardTestTag = "error_no_internet_page"
    )
}

@Composable
private fun TimeoutErrorPage(
    failingUrl: String,
    errorMessage: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    val palette = LocalChromePalette.current
    ErrorScaffoldCard(
        icon = AppIcons.Timer(),
        iconTint = palette.dangerRed,
        title = stringResource(R.string.error_timeout_title),
        subtitle = stringResource(R.string.error_timeout_subtitle),
        detailText = errorMessage,
        urlPreview = failingUrl,
        badgeText = "net::ERR_TIMED_OUT",
        onRetry = onRetry,
        onGoHome = onGoHome,
        cardTestTag = "error_timeout_page"
    )
}

@Composable
private fun NetworkErrorPage(
    errorKind: NetworkErrorKind,
    failingUrl: String,
    errorMessage: String,
    errorCode: Int?,
    onRetry: () -> Unit,
    onSearchWeb: (() -> Unit)?,
    onGoHome: () -> Unit
) {
    val palette = LocalChromePalette.current
    val titleRes = if (errorKind == NetworkErrorKind.HOST_NOT_FOUND) {
        R.string.error_host_title
    } else {
        R.string.error_network_title
    }
    val codeLabel = when (errorKind) {
        NetworkErrorKind.HOST_NOT_FOUND -> "net::ERR_NAME_NOT_RESOLVED"
        NetworkErrorKind.CONNECTION_FAILED -> "net::ERR_CONNECTION_FAILED"
        else -> errorCode?.let { "ERROR ($it)" }
    }
    ErrorScaffoldCard(
        icon = AppIcons.ErrorOutline(),
        iconTint = palette.dangerRed,
        title = stringResource(titleRes),
        subtitle = errorMessage,
        detailText = null,
        urlPreview = failingUrl,
        badgeText = codeLabel,
        onRetry = onRetry,
        onSearchWeb = onSearchWeb,
        onGoHome = onGoHome,
        cardTestTag = "error_network_page"
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorScaffoldCard(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
    detailText: String?,
    urlPreview: String,
    badgeText: String?,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    cardTestTag: String,
    onSearchWeb: (() -> Unit)? = null
) {
    val palette = LocalChromePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.activeTabBackground)
            .padding(24.dp)
            .testTag(cardTestTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.toolbarBackground,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.7f)),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconTint.copy(alpha = 0.12f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconTint,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = palette.primaryText,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subtitle,
                    fontSize = 13.5.sp,
                    color = palette.secondaryText,
                    textAlign = TextAlign.Center
                )

                if (urlPreview.isNotBlank() && urlPreview != BrowserConstants.HOME_URL) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.surfaceCard,
                        border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = urlPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = palette.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!badgeText.isNullOrBlank()) {
                                Text(
                                    text = badgeText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = iconTint
                                )
                            }
                        }
                    }
                }

                if (!detailText.isNullOrBlank() && detailText != subtitle) {
                    Text(
                        text = detailText,
                        fontSize = 12.sp,
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(4.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("error_retry_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.error_action_retry))
                    }

                    if (onSearchWeb != null) {
                        OutlinedButton(
                            onClick = onSearchWeb,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("error_search_web_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.error_action_search_web))
                        }
                    }

                    OutlinedButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("error_home_button")
                    ) {
                        Text(stringResource(R.string.error_action_home))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RendererTerminatedPage(
    message: String,
    softwareRenderingEnabled: Boolean,
    onReload: () -> Unit,
    onEnableCompatibilityRendering: () -> Unit,
    onGoHome: () -> Unit
) {
    val palette = LocalChromePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.toolbarBackground,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, palette.dividerColor),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.renderer_crashed_title),
                    tint = palette.dangerRed,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = stringResource(R.string.renderer_crashed_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = palette.primaryText,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    fontSize = 13.sp,
                    color = palette.secondaryText,
                    textAlign = TextAlign.Center
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onReload,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("renderer_recover_reload_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.renderer_action_reload))
                    }
                    if (!softwareRenderingEnabled) {
                        OutlinedButton(
                            onClick = onEnableCompatibilityRendering,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("renderer_enable_compat_button")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.renderer_action_enable_compat))
                        }
                    }
                    OutlinedButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("renderer_go_home_button")
                    ) {
                        Text(stringResource(R.string.error_action_home))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RendererUnresponsiveBanner(
    softwareRenderingEnabled: Boolean,
    onWait: () -> Unit,
    onReload: () -> Unit,
    onEnableCompatibilityRendering: () -> Unit
) {
    val palette = LocalChromePalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.toolbarBackground,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, palette.dividerColor),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("renderer_unresponsive_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.renderer_unresponsive_msg),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.renderer_unresponsive_msg),
                    color = palette.primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onWait,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("renderer_wait_button")
                ) {
                    Text(stringResource(R.string.renderer_action_wait))
                }
                Button(
                    onClick = onReload,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("renderer_unresponsive_reload_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.renderer_action_reload))
                }
                if (!softwareRenderingEnabled) {
                    OutlinedButton(
                        onClick = onEnableCompatibilityRendering,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("renderer_unresponsive_compat_button")
                    ) {
                        Text(stringResource(R.string.renderer_action_enable_compat))
                    }
                }
            }
        }
    }
}
