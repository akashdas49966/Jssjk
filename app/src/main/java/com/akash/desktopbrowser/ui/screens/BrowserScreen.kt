package com.akash.desktopbrowser.ui.screens

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.ui.components.AddShortcutDialog
import com.akash.desktopbrowser.ui.components.BookmarksManagerDialog
import com.akash.desktopbrowser.ui.components.BrowserSettingsDialog
import com.akash.desktopbrowser.ui.components.BrowserTabBar
import com.akash.desktopbrowser.ui.components.BrowserToolbar
import com.akash.desktopbrowser.ui.components.CustomizeHomepageDialog
import com.akash.desktopbrowser.ui.components.DesktopBookmarkBar
import com.akash.desktopbrowser.ui.components.DesktopHomepage
import com.akash.desktopbrowser.ui.components.DownloadsManagerDialog
import com.akash.desktopbrowser.ui.components.EditBookmarkDialog
import com.akash.desktopbrowser.ui.components.GoogleAppsLauncherDialog
import com.akash.desktopbrowser.ui.components.HistoryManagerDialog
import com.akash.desktopbrowser.ui.components.IncognitoDisclosureDialog
import com.akash.desktopbrowser.ui.components.ProjectExportStudio
import com.akash.desktopbrowser.ui.components.SecurityStatusDialog
import com.akash.desktopbrowser.ui.components.TabSearchDialog
import com.akash.desktopbrowser.ui.theme.AkashDesktopTheme
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import com.akash.desktopbrowser.viewmodel.BrowserModal
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import com.akash.desktopbrowser.viewmodel.StudioPanel
import java.io.File

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    onVoiceSearch: () -> Unit,
    onRequestExportZip: () -> Unit,
    onShareExportZip: (File) -> Unit,
    onOpenCompiledApk: (File) -> Unit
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
    val favicons by viewModel.favicons.collectAsStateWithLifecycle()
    val addressInput by viewModel.addressInput.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val showSuggestions by viewModel.showSuggestions.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val editingBookmark by viewModel.editingBookmark.collectAsStateWithLifecycle()
    val customBg by viewModel.customHomepageBg.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val minimized by viewModel.isWindowMinimized.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()

    val isIncognitoActive = activeTab?.isIncognito == true
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler(enabled = activeModal != BrowserModal.NONE || (activeTab != null && activeTab!!.url != BrowserConstants.HOME_URL)) {
        if (activeModal != BrowserModal.NONE) {
            viewModel.openModal(BrowserModal.NONE)
        } else {
            viewModel.goBack()
        }
    }

    AkashDesktopTheme(themeMode = settings.themeMode, isIncognito = isIncognitoActive) {
        val palette = LocalChromePalette.current

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = palette.tabStripBackground
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (minimized) {
                    MinimizedWindowShell(
                        activeTab = activeTab,
                        onRestore = { viewModel.toggleMinimizeWindow() }
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        BrowserTabBar(
                            tabs = tabs,
                            activeTabId = activeTabId,
                            favicons = favicons,
                            isIncognitoSession = isIncognitoActive,
                            onSelectTab = viewModel::selectTab,
                            onCloseTab = viewModel::closeTab,
                            onNewTab = { viewModel.openNewTab(isIncognito = isIncognitoActive) },
                            onTabSearch = { viewModel.openModal(BrowserModal.TAB_SEARCH) },
                            onMinimizeWindow = viewModel::toggleMinimizeWindow,
                            onMaximizeWindow = viewModel::toggleMaximizeWindow,
                            onCloseWindow = {
                                activeTab?.let { viewModel.closeTab(it.id) }
                            }
                        )

                        val isCurrentBookmarked = activeTab?.url?.let { currentUrl ->
                            bookmarks.any { it.url.equals(currentUrl, ignoreCase = true) }
                        } == true

                        BrowserToolbar(
                            activeTab = activeTab,
                            addressInput = addressInput,
                            isBookmarked = isCurrentBookmarked,
                            suggestions = suggestions,
                            showSuggestions = showSuggestions,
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
                            onOpenBookmarks = { viewModel.openModal(BrowserModal.BOOKMARKS) },
                            onOpenHistory = { viewModel.openModal(BrowserModal.HISTORY) },
                            onOpenDownloads = { viewModel.openModal(BrowserModal.DOWNLOADS) },
                            onOpenIncognitoTab = { viewModel.openNewTab(isIncognito = true) },
                            onOpenSettings = { viewModel.openModal(BrowserModal.SETTINGS) },
                            onOpenProjectStudio = { viewModel.openProjectStudio(StudioPanel.OVERVIEW) },
                            onSecurityBadgeClick = { viewModel.openModal(BrowserModal.SECURITY_INFO) }
                        )

                        if (settings.showBookmarkBar && bookmarks.isNotEmpty() && !isIncognitoActive) {
                            DesktopBookmarkBar(
                                bookmarks = bookmarks,
                                onOpenBookmark = viewModel::navigateToUrl,
                                onManageBookmarks = { viewModel.openModal(BrowserModal.BOOKMARKS) }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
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
                                        onOpenGoogleApps = { viewModel.openModal(BrowserModal.GOOGLE_APPS) },
                                        onOpenIncognitoInfo = { viewModel.openModal(BrowserModal.INCOGNITO_INFO) },
                                        onOpenProjectStudio = { viewModel.openProjectStudio(StudioPanel.OVERVIEW) }
                                    )
                                }

                                !current.sslErrorMessage.isNullOrBlank() -> {
                                    BlockedErrorPage(
                                        title = "Connection Not Private (SSL Blocked)",
                                        message = current.sslErrorMessage,
                                        onGoHome = viewModel::goHome,
                                        onReload = viewModel::refreshOrStop
                                    )
                                }

                                !current.errorMessage.isNullOrBlank() -> {
                                    BlockedErrorPage(
                                        title = "Unable to Load Webpage",
                                        message = current.errorMessage,
                                        onGoHome = viewModel::goHome,
                                        onReload = viewModel::refreshOrStop
                                    )
                                }

                                else -> {
                                    key(current.id) {
                                        AndroidView(
                                            factory = { viewModel.getOrCreateActiveWebView(current) },
                                            update = { webView ->
                                                if (webView.parent != null && webView.parent !is ViewGroup) {
                                                    (webView.parent as? ViewGroup)?.removeView(webView)
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeModal == BrowserModal.PROJECT_STUDIO) {
                    ProjectExportStudio(
                        state = studioState,
                        onPreviewProject = { viewModel.previewProjectFiles(openPanel = true) },
                        onSelectFile = viewModel::selectPreviewFile,
                        onValidateProject = viewModel::validateProjectArchive,
                        onExportProjectZip = onRequestExportZip,
                        onShareProjectZip = {
                            viewModel.prepareShareableZip(onShareExportZip)
                        },
                        onBuildDebugApk = { viewModel.runApkBuildAction(isRelease = false) },
                        onBuildReleaseApk = { viewModel.runApkBuildAction(isRelease = true) },
                        onDownloadApk = { viewModel.checkApkDownloadAction(onOpenCompiledApk) },
                        onViewBuildLogs = { viewModel.setStudioPanel(StudioPanel.LOGS) },
                        onSelectPanel = viewModel::setStudioPanel,
                        onDismiss = { viewModel.openModal(BrowserModal.NONE) }
                    )
                }
            }
        }

        when (activeModal) {
            BrowserModal.TAB_SEARCH -> TabSearchDialog(
                tabs = tabs,
                activeTabId = activeTabId,
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab,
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

            BrowserModal.DOWNLOADS -> DownloadsManagerDialog(
                downloads = downloads,
                onOpenFile = viewModel::openDownloadedFile,
                onRetry = viewModel::retryDownload,
                onCancelOrDelete = viewModel::cancelDownload,
                onOpenSystemDownloads = viewModel::openSystemDownloads,
                onClearHistory = viewModel::clearDownloadHistory,
                onDismiss = { viewModel.openModal(BrowserModal.NONE) }
            )

            BrowserModal.SETTINGS -> BrowserSettingsDialog(
                settings = settings,
                onUpdateSettings = viewModel::updateSettings,
                onClearSiteData = viewModel::clearWebCacheAndCookies,
                onTrimMemory = viewModel::onTrimMemory,
                onOpenProjectStudio = { viewModel.openProjectStudio(StudioPanel.OVERVIEW) },
                onDismiss = { viewModel.openModal(BrowserModal.NONE) }
            )

            BrowserModal.ADD_SHORTCUT -> AddShortcutDialog(
                onSave = viewModel::saveShortcut,
                onDismiss = { viewModel.openModal(BrowserModal.NONE) }
            )

            BrowserModal.CUSTOMIZE_HOMEPAGE -> CustomizeHomepageDialog(
                settings = settings,
                onUpdateSettings = viewModel::updateSettings,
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

            BrowserModal.NONE, BrowserModal.PROJECT_STUDIO -> Unit
        }
    }
}

@Composable
private fun MinimizedWindowShell(
    activeTab: BrowserTab?,
    onRestore: () -> Unit
) {
    val palette = LocalChromePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.tabStripBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.toolbarBackground,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, palette.dividerColor),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clickable(onClick = onRestore)
                .testTag("restore_minimized_window_card")
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.DesktopWindows,
                    contentDescription = "Minimized browser window",
                    tint = palette.accentBlue,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AKASH Desktop Browser (Minimized)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.primaryText
                    )
                    Text(
                        text = activeTab?.title ?: "Tap to restore workspace",
                        fontSize = 12.sp,
                        color = palette.secondaryText
                    )
                }
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = "Restore window",
                    tint = palette.accentBlue
                )
            }
        }
    }
}

@Composable
private fun BlockedErrorPage(
    title: String,
    message: String,
    onGoHome: () -> Unit,
    onReload: () -> Unit
) {
    val palette = LocalChromePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = title,
                tint = palette.dangerRed,
                modifier = Modifier.size(48.dp)
            )
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = palette.primaryText)
            Text(
                text = message,
                fontSize = 13.sp,
                color = palette.secondaryText,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onGoHome) { Text("Back to Homepage") }
                Button(onClick = onReload) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            }
        }
    }
}
