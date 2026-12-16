package com.akash.desktopbrowser.viewmodel

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akash.desktopbrowser.adblock.AdBlockFilterUpdateWorker
import com.akash.desktopbrowser.adblock.AdBlockManager
import com.akash.desktopbrowser.adblock.TabAdBlockStats
import com.akash.desktopbrowser.data.BookmarkImportExportHelper
import com.akash.desktopbrowser.data.BrowserRepository
import com.akash.desktopbrowser.data.CustomSearchValidation
import com.akash.desktopbrowser.data.FilterListEntity
import com.akash.desktopbrowser.data.SiteControlEntity
import com.akash.desktopbrowser.data.SitePermissionEntity
import com.akash.desktopbrowser.data.StorageUsageSummary
import com.akash.desktopbrowser.data.UserscriptParser
import com.akash.desktopbrowser.engine.BrowserWebViewPool
import com.akash.desktopbrowser.engine.WebEngineCallbacks
import com.akash.desktopbrowser.engine.WebErrorClassifier
import com.akash.desktopbrowser.manager.BookmarkManager
import com.akash.desktopbrowser.manager.BrowserDownloadManager
import com.akash.desktopbrowser.manager.BrowserTabManager
import com.akash.desktopbrowser.manager.HistoryManager
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.manager.ScreenshotManager
import com.akash.desktopbrowser.model.AddressBarPosition
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.ClosedTabRecord
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.model.HistoryClearRange
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.LinkContextTarget
import com.akash.desktopbrowser.model.NetworkErrorKind
import com.akash.desktopbrowser.model.PageSourceState
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SavedWebPageItem
import com.akash.desktopbrowser.model.ScreenshotItem
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.model.WebPageInfo
import com.akash.desktopbrowser.model.WebsiteDarkMode
import com.akash.desktopbrowser.navigation.NavigationController
import com.akash.desktopbrowser.hud.ActionPlacement
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudActionItemConfig
import com.akash.desktopbrowser.hud.HudCodeApplyResult
import com.akash.desktopbrowser.hud.HudCodeEngine
import com.akash.desktopbrowser.hud.HudHistoryController
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudPresetFactory
import com.akash.desktopbrowser.hud.HudPresetType
import com.akash.desktopbrowser.hud.HudProfileMode
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.HudWorkspaceState
import com.akash.desktopbrowser.hud.PopupHudConfig
import com.akash.desktopbrowser.hud.SavedCustomLayout
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.security.UrlNavigationPolicy
import com.example.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class BrowserModal {
    NONE,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SETTINGS,
    SITE_CONTROLS,
    CLOSE_CONFIRM,
    TAB_SEARCH,
    ADD_SHORTCUT,
    EDIT_BOOKMARK,
    CUSTOMIZE_HOMEPAGE,
    GOOGLE_APPS,
    INCOGNITO_INFO,
    SECURITY_INFO,
    CLEAR_BROWSING_DATA,
    SITE_PERMISSIONS,
    READ_LATER,
    SAVED_PAGES,
    USERSCRIPTS,
    TRANSLATE_PAGE,
    WEB_PAGE_INFO,
    SCREENSHOTS,
    HUD_EDITOR,
    POPUP_EDITOR
}

data class FindInPageState(
    val visible: Boolean = false,
    val query: String = "",
    val activeMatch: Int = 0,
    val totalMatches: Int = 0
)

data class ExternalSchemePrompt(
    val tabId: String,
    val scheme: String,
    val url: String
)

data class SitePermissionPrompt(
    val id: String = UUID.randomUUID().toString(),
    val tabId: String,
    val host: String,
    val origin: String?,
    val permissions: List<String>,
    val isGeolocation: Boolean,
    val webPermissionRequest: PermissionRequest? = null,
    val geoCallback: GeolocationPermissions.Callback? = null
)

data class RiskyDownloadPrompt(
    val url: String,
    val userAgent: String,
    val fileName: String,
    val mimeType: String,
    val contentLength: Long,
    val sourceHost: String,
    val isIncognito: Boolean
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BrowserRepository(application)
    private val tabManager = BrowserTabManager()
    private val bookmarkManager = BookmarkManager(repository)
    private val historyManager = HistoryManager(repository)
    private val downloadManager = BrowserDownloadManager(application, repository)
    private val screenshotManager = ScreenshotManager(application)
    private val incognitoManager = IncognitoManager()
    val adBlockManager = AdBlockManager(application)
    private val windowHelper = WindowControlsStateHelper()

    val settings: StateFlow<BrowserSettings> = repository.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        BrowserSettings()
    )

    val tabs: StateFlow<List<BrowserTab>> = tabManager.tabs
    val activeTabId: StateFlow<String> = tabManager.activeTabId

    val activeTab: StateFlow<BrowserTab?> = combine(tabs, activeTabId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasIncognitoTabs: StateFlow<Boolean> = tabs
        .map { list -> list.any { it.isIncognito } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val folders = bookmarkManager.foldersFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bookmarks = bookmarkManager.bookmarksFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = historyManager.historyFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val shortcuts = repository.shortcutsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val readLaterItems: StateFlow<List<ReadLaterItem>> =
        repository.readLaterFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val userscripts: StateFlow<List<UserscriptItem>> =
        repository.userscriptsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val siteControls: StateFlow<List<SiteControlEntity>> =
        repository.siteControlsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sitePermissions: StateFlow<List<SitePermissionEntity>> =
        repository.sitePermissionsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val knownSiteHosts: StateFlow<List<String>> =
        repository.knownSiteHostsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filterLists: StateFlow<List<FilterListEntity>> =
        repository.filterListsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val adBlockTabStats: StateFlow<Map<String, TabAdBlockStats>> = adBlockManager.tabStats
    val isUpdatingFilters: StateFlow<Boolean> = adBlockManager.isUpdatingFilters
    val loadedFilterRuleCount: StateFlow<Int> = adBlockManager.loadedRuleCount

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private val _favicons = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val favicons: StateFlow<Map<String, Bitmap>> = _favicons.asStateFlow()

    private val _addressInput = MutableStateFlow("")
    val addressInput: StateFlow<String> = _addressInput.asStateFlow()

    private val _suggestions = MutableStateFlow<List<SuggestionItem>>(emptyList())
    val suggestions: StateFlow<List<SuggestionItem>> = _suggestions.asStateFlow()

    private val _showSuggestions = MutableStateFlow(false)
    val showSuggestions: StateFlow<Boolean> = _showSuggestions.asStateFlow()

    private val _activeModal = MutableStateFlow(BrowserModal.NONE)
    val activeModal: StateFlow<BrowserModal> = _activeModal.asStateFlow()

    private val _editingBookmark = MutableStateFlow<BookmarkItem?>(null)
    val editingBookmark: StateFlow<BookmarkItem?> = _editingBookmark.asStateFlow()

    private val _customHomepageBg = MutableStateFlow<ImageBitmap?>(null)
    val customHomepageBg: StateFlow<ImageBitmap?> = _customHomepageBg.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _windowControls = MutableStateFlow(WindowControlsUiState())
    val windowControls: StateFlow<WindowControlsUiState> = _windowControls.asStateFlow()

    private val _isWindowMaximized = MutableStateFlow(false)
    val isWindowMaximized: StateFlow<Boolean> = _isWindowMaximized.asStateFlow()

    private val _addressFocusTick = MutableStateFlow(0)
    val addressFocusTick: StateFlow<Int> = _addressFocusTick.asStateFlow()

    // Phase 7 Security Prompts & App Lock States
    private val _pendingExternalSchemePrompt = MutableStateFlow<ExternalSchemePrompt?>(null)
    val pendingExternalSchemePrompt: StateFlow<ExternalSchemePrompt?> = _pendingExternalSchemePrompt.asStateFlow()

    private val _pendingSitePermissionPrompt = MutableStateFlow<SitePermissionPrompt?>(null)
    val pendingSitePermissionPrompt: StateFlow<SitePermissionPrompt?> = _pendingSitePermissionPrompt.asStateFlow()

    private val permissionPromptQueue = ArrayDeque<Pair<SitePermissionPrompt, PendingPermissionHandle>>()
    private val activePermissionHandles = mutableListOf<PendingPermissionHandle>()

    private class PendingPermissionHandle(
        val tabId: String,
        val isGeolocation: Boolean,
        val webRequest: PermissionRequest? = null,
        val geoCallback: GeolocationPermissions.Callback? = null,
        val origin: String? = null
    ) {
        private val settled = java.util.concurrent.atomic.AtomicBoolean(false)

        fun isSettled(): Boolean = settled.get()

        fun cancelSilently() {
            settled.set(true)
        }

        private inline fun runOnMain(crossinline action: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                action()
            } else {
                Handler(Looper.getMainLooper()).post { action() }
            }
        }

        fun grant(approvedPerms: List<String>, retainGeo: Boolean = false) {
            if (!settled.compareAndSet(false, true)) return
            runOnMain {
                if (isGeolocation) {
                    runCatching { geoCallback?.invoke(origin.orEmpty(), true, retainGeo) }
                } else {
                    val req = webRequest ?: return@runOnMain
                    val allowedResources = SitePermissionLifecycleHelper.filterSupportedWebResources(
                        req.resources,
                        approvedPerms
                    )
                    if (allowedResources.isNotEmpty()) {
                        runCatching { req.grant(allowedResources.toTypedArray()) }
                    } else {
                        runCatching { req.deny() }
                    }
                }
            }
        }

        fun deny(retainGeo: Boolean = false) {
            if (!settled.compareAndSet(false, true)) return
            runOnMain {
                if (isGeolocation) {
                    runCatching { geoCallback?.invoke(origin.orEmpty(), false, retainGeo) }
                } else {
                    runCatching { webRequest?.deny() }
                }
            }
        }
    }

    private val _pendingRiskyDownload = MutableStateFlow<RiskyDownloadPrompt?>(null)
    val pendingRiskyDownload: StateFlow<RiskyDownloadPrompt?> = _pendingRiskyDownload.asStateFlow()

    private val _pendingApkInstall = MutableStateFlow<DownloadItem?>(null)
    val pendingApkInstall: StateFlow<DownloadItem?> = _pendingApkInstall.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _requiresIncognitoUnlock = MutableStateFlow(false)
    val requiresIncognitoUnlock: StateFlow<Boolean> = _requiresIncognitoUnlock.asStateFlow()

    private val _savedWebPages = MutableStateFlow<List<SavedWebPageItem>>(emptyList())
    val savedWebPages: StateFlow<List<SavedWebPageItem>> = _savedWebPages.asStateFlow()

    private val _recentlyClosedTabs = MutableStateFlow<List<ClosedTabRecord>>(emptyList())
    val recentlyClosedTabs: StateFlow<List<ClosedTabRecord>> = _recentlyClosedTabs.asStateFlow()

    private val _findInPageState = MutableStateFlow(FindInPageState())
    val findInPageState: StateFlow<FindInPageState> = _findInPageState.asStateFlow()

    private val _pageSourceState = MutableStateFlow<PageSourceState?>(null)
    val pageSourceState: StateFlow<PageSourceState?> = _pageSourceState.asStateFlow()

    private val _webPageInfo = MutableStateFlow<WebPageInfo?>(null)
    val webPageInfo: StateFlow<WebPageInfo?> = _webPageInfo.asStateFlow()

    private val _linkLongPressTarget = MutableStateFlow<LinkContextTarget?>(null)
    val linkLongPressTarget: StateFlow<LinkContextTarget?> = _linkLongPressTarget.asStateFlow()

    private val _translatedTabOriginalUrls = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedTabOriginalUrls: StateFlow<Map<String, String>> = _translatedTabOriginalUrls.asStateFlow()

    private val _screenshots = MutableStateFlow<List<ScreenshotItem>>(emptyList())
    val screenshots: StateFlow<List<ScreenshotItem>> = _screenshots.asStateFlow()

    private val _latestScreenshot = MutableStateFlow<ScreenshotItem?>(null)
    val latestScreenshot: StateFlow<ScreenshotItem?> = _latestScreenshot.asStateFlow()

    private val _isCapturingScreenshot = MutableStateFlow(false)
    val isCapturingScreenshot: StateFlow<Boolean> = _isCapturingScreenshot.asStateFlow()

    private val _storageUsage = MutableStateFlow(StorageUsageSummary())
    val storageUsage: StateFlow<StorageUsageSummary> = _storageUsage.asStateFlow()

    private val _isDefaultBrowser = MutableStateFlow(false)
    val isDefaultBrowser: StateFlow<Boolean> = _isDefaultBrowser.asStateFlow()

    private val _permanentlyDeniedPermissions = MutableStateFlow<Set<String>>(emptySet())
    val permanentlyDeniedPermissions: StateFlow<Set<String>> = _permanentlyDeniedPermissions.asStateFlow()

    private val _pendingPermanentDeniedPrompt = MutableStateFlow<String?>(null)
    val pendingPermanentDeniedPrompt: StateFlow<String?> = _pendingPermanentDeniedPrompt.asStateFlow()

    private val hudHistory = HudHistoryController()
    private val _hudWorkspace = MutableStateFlow(
        HudPresetFactory.createPresetWorkspace(HudPresetType.STANDARD)
    )
    val hudWorkspace: StateFlow<HudWorkspaceState> = _hudWorkspace.asStateFlow()

    private val _canHudUndo = MutableStateFlow(false)
    val canHudUndo: StateFlow<Boolean> = _canHudUndo.asStateFlow()

    private val _canHudRedo = MutableStateFlow(false)
    val canHudRedo: StateFlow<Boolean> = _canHudRedo.asStateFlow()

    private val recentDownloadHostTimestamps = ConcurrentHashMap<String, Long>()
    private var requestedNotificationPermissionOnce = false

    var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null
    var pendingFileChooserAction: ((ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean)? = null
    var onEnterFullscreenAction: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onExitFullscreenAction: (() -> Unit)? = null
    var onRequestAndroidPermissions: ((permissions: List<String>, onResult: (Boolean) -> Unit) -> Unit)? = null
    var onRequestBiometricUnlock: ((title: String, subtitle: String, onResult: (Boolean) -> Unit) -> Unit)? = null

    private var suggestJob: Job? = null
    private val loadTimeoutJobs = ConcurrentHashMap<String, Job>()
    private var lastLoadedCustomBgUrl: String = ""
    private var lastBackgroundedAtMs: Long = 0L

    @Volatile
    private var isActivityForeground: Boolean = true

    private val rendererMessages by lazy {
        val app = getApplication<Application>()
        RendererTerminationMessages(
            crashedMessage = app.getString(R.string.renderer_crashed_msg),
            oomKilledMessage = app.getString(R.string.renderer_killed_oom_msg),
            crashLoopMessage = app.getString(R.string.renderer_crash_loop_msg)
        )
    }

    private val webCallbacks = object : WebEngineCallbacks {
        override fun onPageStarted(tabId: String, url: String) {
            tabManager.updateTab(tabId) {
                it.copy(
                    url = url,
                    isLoading = true,
                    hasCommittedContent = false,
                    progress = 15,
                    errorMessage = null,
                    networkErrorKind = NetworkErrorKind.NONE,
                    networkErrorCode = null,
                    failingUrl = url,
                    sslErrorMessage = null,
                    sslErrorFailingUrl = null,
                    httpsUpgradeFailedUrl = null,
                    httpsFallbackOriginalUrl = null,
                    safeBrowsingWarningUrl = null,
                    safeBrowsingThreatLabel = null,
                    isRendererUnresponsive = false,
                    rendererTerminatedMessage = null,
                    pendingRendererRecovery = false
                )
            }
            if (url != BrowserConstants.HOME_URL && !url.startsWith("data:text/html", ignoreCase = true)) {
                startLoadTimeout(tabId, url)
            }
            if (tabId == activeTabId.value) {
                _addressInput.value = if (url == BrowserConstants.HOME_URL) "" else url
            }
        }

        override fun onPageCommitVisible(tabId: String, url: String) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                it.copy(
                    hasCommittedContent = true,
                    errorMessage = null,
                    networkErrorKind = NetworkErrorKind.NONE,
                    networkErrorCode = null
                )
            }
        }

        override fun onPageFinished(tabId: String, url: String, title: String) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                RendererRecoveryStateHelper.onPageFinishedSuccessfully(
                    it.copy(
                        url = url,
                        title = title.ifBlank { url },
                        isLoading = false,
                        progress = 100
                    )
                )
            }
            if (tabId == activeTabId.value) {
                _addressInput.value = if (url == BrowserConstants.HOME_URL) "" else url
            }
            val tab = tabs.value.firstOrNull { it.id == tabId }
            if (tab != null) {
                viewModelScope.launch {
                    historyManager.recordVisit(title, url, tab.isIncognito)
                    persistSession()
                }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int) {
            tabManager.updateTab(tabId) { current ->
                if (current.errorMessage != null) current
                else current.copy(progress = progress, isLoading = progress in 1..99)
            }
        }

        override fun onTitleChanged(tabId: String, title: String) {
            tabManager.updateTab(tabId) { it.copy(title = title) }
        }

        override fun onFaviconReceived(tabId: String, favicon: Bitmap) {
            val bounded = if (favicon.width > 64 || favicon.height > 64) {
                val ratio = 64f / maxOf(favicon.width, favicon.height).toFloat()
                val w = (favicon.width * ratio).toInt().coerceAtLeast(1)
                val h = (favicon.height * ratio).toInt().coerceAtLeast(1)
                runCatching { Bitmap.createScaledBitmap(favicon, w, h, true) }.getOrDefault(favicon)
            } else {
                favicon
            }
            _favicons.value = _favicons.value + (tabId to bounded)
        }

        override fun onNavStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
            tabManager.updateTab(tabId) { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
        }

        override fun onNetworkError(
            tabId: String,
            kind: NetworkErrorKind,
            errorCode: Int?,
            failingUrl: String,
            message: String
        ) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    progress = 0,
                    hasCommittedContent = false,
                    networkErrorKind = kind,
                    networkErrorCode = errorCode,
                    failingUrl = failingUrl.ifBlank { it.url },
                    errorMessage = message
                )
            }
        }

        override fun onSslError(tabId: String, message: String, failingUrl: String) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    sslErrorMessage = message,
                    sslErrorFailingUrl = failingUrl
                )
            }
        }

        override fun onHttpsUpgradeFailed(tabId: String, upgradedHttpsUrl: String, originalHttpUrl: String) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    httpsUpgradeFailedUrl = upgradedHttpsUrl,
                    httpsFallbackOriginalUrl = originalHttpUrl
                )
            }
        }

        override fun onSafeBrowsingHit(tabId: String, url: String, threatLabel: String) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    safeBrowsingWarningUrl = url,
                    safeBrowsingThreatLabel = threatLabel
                )
            }
        }

        override fun onConfirmExternalScheme(tabId: String, scheme: String, url: String) {
            _pendingExternalSchemePrompt.value = ExternalSchemePrompt(tabId = tabId, scheme = scheme, url = url)
        }

        override fun onNavigationBlocked(tabId: String, reason: String) {
            _toastMessage.value = reason
        }

        override fun onSitePermissionRequest(
            tabId: String,
            originHost: String,
            permissions: List<String>,
            request: PermissionRequest
        ) {
            val handle = PendingPermissionHandle(
                tabId = tabId,
                isGeolocation = false,
                webRequest = request
            )
            activePermissionHandles.add(handle)
            viewModelScope.launch {
                if (handle.isSettled() || tabs.value.none { it.id == tabId }) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                val decisions = permissions.map { perm ->
                    perm to repository.getSitePermission(originHost, perm)
                }
                if (decisions.any { it.second?.granted == false }) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                if (decisions.all { it.second?.granted == true }) {
                    val androidPerms = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(permissions)
                    val dispatcher = onRequestAndroidPermissions
                    if (androidPerms.isNotEmpty() && dispatcher != null) {
                        dispatcher(androidPerms) { granted ->
                            if (!handle.isSettled()) {
                                if (granted) handle.grant(permissions) else handle.deny(false)
                            }
                            activePermissionHandles.remove(handle)
                        }
                    } else {
                        handle.grant(permissions)
                        activePermissionHandles.remove(handle)
                    }
                    return@launch
                }
                val fallbackPolicies = decisions.filter { it.second == null }.map { (perm, _) ->
                    SitePermissionLifecycleHelper.globalPolicyForPermissionKey(perm, settings.value)
                }
                if (fallbackPolicies.any { it == SitePermissionPolicy.BLOCK }) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                if (fallbackPolicies.isNotEmpty() && fallbackPolicies.all { it == SitePermissionPolicy.ALLOW }) {
                    val androidPerms = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(permissions)
                    val dispatcher = onRequestAndroidPermissions
                    if (androidPerms.isNotEmpty() && dispatcher != null) {
                        dispatcher(androidPerms) { granted ->
                            if (!handle.isSettled()) {
                                if (granted) handle.grant(permissions) else handle.deny(false)
                            }
                            activePermissionHandles.remove(handle)
                        }
                    } else {
                        handle.grant(permissions)
                        activePermissionHandles.remove(handle)
                    }
                    return@launch
                }
                enqueueSitePermissionPrompt(
                    SitePermissionPrompt(
                        tabId = tabId,
                        host = originHost,
                        origin = request.origin?.toString(),
                        permissions = permissions,
                        isGeolocation = false,
                        webPermissionRequest = request
                    ),
                    handle
                )
            }
        }

        override fun onSitePermissionCanceled(tabId: String, request: PermissionRequest) {
            activePermissionHandles.filter { it.webRequest === request }.forEach {
                it.cancelSilently()
                activePermissionHandles.remove(it)
            }
            permissionPromptQueue.removeAll { it.second.webRequest === request }
            _pendingSitePermissionPrompt.value = permissionPromptQueue.firstOrNull()?.first
        }

        override fun onGeolocationPermissionRequest(
            tabId: String,
            origin: String,
            originHost: String,
            callback: GeolocationPermissions.Callback
        ) {
            val handle = PendingPermissionHandle(
                tabId = tabId,
                isGeolocation = true,
                geoCallback = callback,
                origin = origin
            )
            activePermissionHandles.add(handle)
            viewModelScope.launch {
                if (handle.isSettled() || tabs.value.none { it.id == tabId }) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                val stored = repository.getSitePermission(originHost, "LOCATION")
                if (stored?.granted == false) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                if (stored?.granted == true) {
                    val androidPerms = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(listOf("LOCATION"))
                    val dispatcher = onRequestAndroidPermissions
                    if (dispatcher != null) {
                        dispatcher(androidPerms) { granted ->
                            if (!handle.isSettled()) {
                                if (granted) handle.grant(listOf("LOCATION"), retainGeo = true)
                                else handle.deny(false)
                            }
                            activePermissionHandles.remove(handle)
                        }
                    } else {
                        handle.grant(listOf("LOCATION"), retainGeo = true)
                        activePermissionHandles.remove(handle)
                    }
                    return@launch
                }
                val globalLocPolicy = settings.value.locationPermissionPolicy
                if (globalLocPolicy == SitePermissionPolicy.BLOCK) {
                    handle.deny(false)
                    activePermissionHandles.remove(handle)
                    return@launch
                }
                if (globalLocPolicy == SitePermissionPolicy.ALLOW) {
                    val androidPerms = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(listOf("LOCATION"))
                    val dispatcher = onRequestAndroidPermissions
                    if (dispatcher != null) {
                        dispatcher(androidPerms) { granted ->
                            if (!handle.isSettled()) {
                                if (granted) handle.grant(listOf("LOCATION"), retainGeo = false)
                                else handle.deny(false)
                            }
                            activePermissionHandles.remove(handle)
                        }
                    } else {
                        handle.grant(listOf("LOCATION"), retainGeo = false)
                        activePermissionHandles.remove(handle)
                    }
                    return@launch
                }
                enqueueSitePermissionPrompt(
                    SitePermissionPrompt(
                        tabId = tabId,
                        host = originHost,
                        origin = origin,
                        permissions = listOf("LOCATION"),
                        isGeolocation = true,
                        geoCallback = callback
                    ),
                    handle
                )
            }
        }

        override fun onGeolocationPermissionCanceled(tabId: String) {
            activePermissionHandles.filter { it.tabId == tabId && it.isGeolocation }.forEach {
                it.cancelSilently()
                activePermissionHandles.remove(it)
            }
            permissionPromptQueue.removeAll { it.first.tabId == tabId && it.first.isGeolocation }
            _pendingSitePermissionPrompt.value = permissionPromptQueue.firstOrNull()?.first
        }

        override fun onWebViewPermissionContextCleared(tabId: String) {
            cancelPendingPermissionsForTab(tabId)
        }

        override fun onRendererTerminated(tabId: String, didCrash: Boolean) {
            cancelLoadTimeout(tabId)
            cancelPendingPermissionsForTab(tabId)
            tabManager.updateTab(tabId) { current ->
                RendererRecoveryStateHelper.onRendererTerminated(
                    tab = current,
                    didCrash = didCrash,
                    isActivityForeground = isActivityForeground,
                    messages = rendererMessages
                )
            }
        }

        override fun onRendererResponsiveStateChanged(tabId: String, isUnresponsive: Boolean) {
            tabManager.updateTab(tabId) { current ->
                RendererRecoveryStateHelper.onRendererResponsiveChanged(current, isUnresponsive)
            }
        }

        override fun onDownloadRequested(
            url: String,
            userAgent: String,
            fileName: String,
            mimeType: String,
            contentLength: Long,
            sourceHost: String,
            isIncognito: Boolean
        ) {
            val safeName = SecurityUtils.sanitizeFileName(fileName)
            val resolvedHost = sourceHost.ifBlank { SecurityUtils.extractHost(url) }.lowercase()
            val curSettings = settings.value

            val siteAutoOverride = siteControls.value
                .firstOrNull { it.host.equals(resolvedHost, ignoreCase = true) }
                ?.autoDownloadsOverride
            val effectiveAutoPolicy = when (siteAutoOverride) {
                "ALLOW" -> SitePermissionPolicy.ALLOW
                "BLOCK" -> SitePermissionPolicy.BLOCK
                "ASK" -> SitePermissionPolicy.ASK
                else -> curSettings.automaticDownloadsPolicy
            }
            if (effectiveAutoPolicy == SitePermissionPolicy.BLOCK) {
                _toastMessage.value = "Downloads blocked for ${resolvedHost.ifBlank { "this site" }}"
                return
            }

            if (curSettings.downloadOverWifiOnly && !downloadManager.isUnmeteredWifiConnected()) {
                _toastMessage.value = "Wi-Fi only downloads enabled. Connect to Wi-Fi to download."
                return
            }

            val now = System.currentTimeMillis()
            val lastHostDownload = recentDownloadHostTimestamps[resolvedHost] ?: 0L
            recentDownloadHostTimestamps[resolvedHost] = now
            val isRapidRepeat = effectiveAutoPolicy == SitePermissionPolicy.ASK && (now - lastHostDownload) < 10_000L

            val isRisky = SecurityUtils.isRiskyDownloadFile(safeName, mimeType) ||
                contentLength >= 50L * 1024L * 1024L ||
                curSettings.askBeforeDownloading ||
                isRapidRepeat
            if (isRisky) {
                viewModelScope.launch {
                    val resolvedLength = if (contentLength > 0L) {
                        contentLength
                    } else {
                        downloadManager.probeContentLength(url, userAgent)
                    }
                    _pendingRiskyDownload.value = RiskyDownloadPrompt(
                        url = url,
                        userAgent = userAgent,
                        fileName = safeName,
                        mimeType = mimeType,
                        contentLength = resolvedLength,
                        sourceHost = resolvedHost,
                        isIncognito = isIncognito
                    )
                }
            } else {
                startEnqueuedDownload(url, safeName, userAgent, mimeType, isIncognito)
            }
        }

        override fun onDataUrlDownloadRequested(
            dataUrl: String,
            fileName: String,
            mimeType: String,
            sourceHost: String,
            isIncognito: Boolean
        ) {
            val safeName = SecurityUtils.sanitizeFileName(fileName)
            val resolvedHost = sourceHost.lowercase()
            val curSettings = settings.value
            val siteAutoOverride = siteControls.value
                .firstOrNull { it.host.equals(resolvedHost, ignoreCase = true) }
                ?.autoDownloadsOverride
            val effectiveAutoPolicy = when (siteAutoOverride) {
                "ALLOW" -> SitePermissionPolicy.ALLOW
                "BLOCK" -> SitePermissionPolicy.BLOCK
                "ASK" -> SitePermissionPolicy.ASK
                else -> curSettings.automaticDownloadsPolicy
            }
            if (effectiveAutoPolicy == SitePermissionPolicy.BLOCK) {
                _toastMessage.value = "Downloads blocked for ${resolvedHost.ifBlank { "this site" }}"
                return
            }
            val now = System.currentTimeMillis()
            val lastHostDownload = recentDownloadHostTimestamps[resolvedHost] ?: 0L
            recentDownloadHostTimestamps[resolvedHost] = now
            val isRapidRepeat = effectiveAutoPolicy == SitePermissionPolicy.ASK && (now - lastHostDownload) < 10_000L

            val isRisky = SecurityUtils.isRiskyDownloadFile(safeName, mimeType) ||
                curSettings.askBeforeDownloading ||
                isRapidRepeat
            if (isRisky) {
                _pendingRiskyDownload.value = RiskyDownloadPrompt(
                    url = dataUrl,
                    userAgent = BrowserConstants.DESKTOP_USER_AGENT,
                    fileName = safeName,
                    mimeType = mimeType,
                    contentLength = -1L,
                    sourceHost = resolvedHost,
                    isIncognito = isIncognito
                )
            } else {
                startDataUrlDownload(dataUrl, safeName, mimeType, resolvedHost)
            }
        }

        override fun onOpenNewTab(url: String, isIncognito: Boolean) {
            openNewTab(url = url, isIncognito = isIncognito)
        }

        override fun onPopupBlocked(tabId: String) {
            _toastMessage.value = "Blocked unrequested pop-up window"
        }

        override fun onRedirectBlocked(tabId: String, targetUrl: String) {
            _toastMessage.value = "Blocked forced background redirect"
        }

        override fun onShowFileChooser(
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: WebChromeClient.FileChooserParams?
        ): Boolean {
            return pendingFileChooserAction?.invoke(filePathCallback, fileChooserParams) ?: false
        }

        override fun onEnterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
            onEnterFullscreenAction?.invoke(view, callback)
        }

        override fun onExitVideoFullscreen() {
            onExitFullscreenAction?.invoke()
        }

        override fun onFindResults(
            tabId: String,
            activeMatchOrdinal: Int,
            numberOfMatches: Int,
            isDoneCounting: Boolean
        ) {
            if (tabId == activeTabId.value) {
                _findInPageState.value = _findInPageState.value.copy(
                    activeMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                    totalMatches = numberOfMatches
                )
            }
        }

        override fun onLinkLongPressed(tabId: String, target: LinkContextTarget) {
            if (tabId == activeTabId.value) {
                _linkLongPressTarget.value = target
            }
        }
    }

    val webViewPool = BrowserWebViewPool(
        context = application,
        incognitoManager = incognitoManager,
        adBlockManager = adBlockManager,
        callbacks = webCallbacks
    )

    init {
        AdBlockFilterUpdateWorker.schedulePeriodic(application)

        viewModelScope.launch {
            repository.seedDefaultsIfNeeded()
            val initialSettings = repository.settingsFlow.first()
            val initialHud = repository.hudWorkspaceFlow.first()
            _hudWorkspace.value = initialHud
            if (initialSettings.appLockEnabled) {
                _isAppLocked.value = true
            }
            _windowControls.value = _windowControls.value.copy(
                isCompactLayout = initialSettings.isCompactWindowLayout
            )
            val (savedTabs, activeId) = repository.loadSavedTabs()
            tabManager.restoreTabs(
                savedTabs = savedTabs,
                activeId = activeId,
                desktopDefault = initialSettings.desktopModeDefault,
                zoomPercent = initialSettings.defaultZoomPercent
            )
            syncAddressToActiveTab()
        }

        viewModelScope.launch {
            _savedWebPages.value = repository.listSavedWebPages()
            downloadManager.recoverOrphanedDownloads()
        }

        viewModelScope.launch {
            val activeTabIncognito = activeTab
                .map { it?.isIncognito == true }
                .distinctUntilChanged()
            combine(settings, siteControls, sitePermissions, activeTabIncognito, userscripts) { current, controls, perms, isIncognito, scripts ->
                listOf(current, controls, perms, isIncognito, scripts)
            }.collect { values ->
                val current = values[0] as BrowserSettings
                @Suppress("UNCHECKED_CAST")
                val controls = values[1] as List<SiteControlEntity>
                @Suppress("UNCHECKED_CAST")
                val perms = values[2] as List<SitePermissionEntity>
                val isIncognito = values[3] as Boolean
                @Suppress("UNCHECKED_CAST")
                val scripts = values[4] as List<UserscriptItem>

                val uiMode = getApplication<Application>().resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK
                val isSystemDark = uiMode == Configuration.UI_MODE_NIGHT_YES
                val isAppDark = WindowControlsStateHelper.isEffectiveDarkTheme(
                    settings = current,
                    isSystemDark = isSystemDark,
                    isIncognito = isIncognito
                )
                val darkMap = controls.associate { it.host.lowercase() to it.darkModeOverride }
                val insecureMap = controls.associate { it.host.lowercase() to it.allowInsecureContent }
                val jsMap = controls.associate { it.host.lowercase() to it.javaScriptOverride }
                val imagesMap = controls.associate { it.host.lowercase() to it.loadImagesOverride }
                val desktopMap = controls.associate { it.host.lowercase() to it.desktopModeOverride }
                val popupMap = controls.associate { it.host.lowercase() to it.popupsOverride }
                val soundMap = controls.associate { it.host.lowercase() to it.soundOverride }
                val thirdPartyCookieMap = controls.associate { it.host.lowercase() to it.thirdPartyCookiesOverride }
                val locationAllowedMap = perms
                    .filter { it.permission == "LOCATION" }
                    .associate { it.host.lowercase() to it.granted }
                webViewPool.updateGlobalSettings(
                    settings = current,
                    appDarkEffective = isAppDark,
                    siteDarkMap = darkMap,
                    siteInsecureMap = insecureMap,
                    siteJsMap = jsMap,
                    siteImagesMap = imagesMap,
                    siteDesktopMap = desktopMap,
                    sitePopupMap = popupMap,
                    siteSoundMap = soundMap,
                    siteThirdPartyCookieMap = thirdPartyCookieMap,
                    siteLocationAllowedMap = locationAllowedMap,
                    userscripts = scripts
                )

                if (current.homepageBackground == HomepageBackground.CUSTOM_IMAGE &&
                    current.customBackgroundUrl.isNotBlank() &&
                    current.customBackgroundUrl != lastLoadedCustomBgUrl
                ) {
                    lastLoadedCustomBgUrl = current.customBackgroundUrl
                    _customHomepageBg.value = repository.loadBitmapFromUrl(current.customBackgroundUrl)
                } else if (current.homepageBackground != HomepageBackground.CUSTOM_IMAGE) {
                    lastLoadedCustomBgUrl = ""
                    _customHomepageBg.value = null
                }
            }
        }

        viewModelScope.launch {
            downloadManager.downloadsFlow.collect { records ->
                _downloads.value = downloadManager.refreshStatus(records)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(1500L)
                val current = _downloads.value
                if (current.any {
                        it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PENDING
                    }
                ) {
                    _downloads.value = downloadManager.refreshStatus(current)
                }
            }
        }
    }

    fun getOrCreateActiveWebView(tab: BrowserTab): WebView {
        return webViewPool.getOrCreateWebView(tab, settings.value)
    }

    fun selectTab(tabId: String) {
        tabManager.selectTab(tabId)
        webViewPool.setActiveTab(tabManager.activeTabId.value)
        _showSuggestions.value = false
        syncAddressToActiveTab()
        val selected = tabs.value.firstOrNull { it.id == tabId }
        if (selected != null &&
            selected.pendingRendererRecovery &&
            selected.consecutiveRendererCrashes < RendererRecoveryStateHelper.MAX_CONSECUTIVE_AUTO_CRASHES &&
            isActivityForeground
        ) {
            reloadRecoveredTab(selected.id)
        }
        viewModelScope.launch { persistSession() }
    }

    fun openNewTab(url: String = BrowserConstants.HOME_URL, isIncognito: Boolean = false) {
        val currentSettings = settings.value
        val tab = tabManager.openTab(
            url = url,
            isIncognito = isIncognito,
            isDesktopMode = currentSettings.desktopModeDefault,
            zoomPercent = currentSettings.defaultZoomPercent,
            maxTabs = currentSettings.maxTabCount
        )
        if (tab == null) {
            _toastMessage.value = "Tab limit reached (${currentSettings.maxTabCount} tabs)."
            return
        }
        if (url != BrowserConstants.HOME_URL && url.isNotBlank()) {
            webViewPool.registerPendingNavigationUrl(tab.id, url)
        }
        webViewPool.setActiveTab(tab.id)
        syncAddressToActiveTab()
        viewModelScope.launch { persistSession() }
    }

    fun openLinkInBackgroundTab(url: String, isIncognito: Boolean = activeTab.value?.isIncognito == true) {
        val currentSettings = settings.value
        val tab = tabManager.openTab(
            url = url,
            isIncognito = isIncognito,
            isDesktopMode = currentSettings.desktopModeDefault,
            zoomPercent = currentSettings.defaultZoomPercent,
            maxTabs = currentSettings.maxTabCount,
            select = false
        )
        if (tab == null) {
            _toastMessage.value = "Tab limit reached (${currentSettings.maxTabCount} tabs)."
            return
        }
        if (url != BrowserConstants.HOME_URL && url.isNotBlank()) {
            webViewPool.registerPendingNavigationUrl(tab.id, url)
        }
        _toastMessage.value = "Opened in background tab"
        viewModelScope.launch { persistSession() }
    }

    fun switchToNextTab() {
        val list = tabs.value
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.id == activeTabId.value }.coerceAtLeast(0)
        val nextIdx = (idx + 1) % list.size
        selectTab(list[nextIdx].id)
    }

    fun switchToPreviousTab() {
        val list = tabs.value
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.id == activeTabId.value }.coerceAtLeast(0)
        val prevIdx = if (idx == 0) list.lastIndex else idx - 1
        selectTab(list[prevIdx].id)
    }

    fun closeTab(tabId: String) {
        cancelLoadTimeout(tabId)
        cancelPendingPermissionsForTab(tabId)
        val currentSettings = settings.value
        val (closing, remainingIncognito) = tabManager.closeTab(
            tabId = tabId,
            desktopDefault = currentSettings.desktopModeDefault,
            zoomPercent = currentSettings.defaultZoomPercent
        )
        if (closing != null) {
            recordClosedTab(closing)
            _translatedTabOriginalUrls.value = _translatedTabOriginalUrls.value - closing.id
            webViewPool.destroyTab(closing.id, closing.isIncognito, remainingIncognito)
            _favicons.value = _favicons.value - closing.id
        }
        webViewPool.setActiveTab(tabManager.activeTabId.value)
        syncAddressToActiveTab()
        viewModelScope.launch { persistSession() }
    }

    fun closeAllTabs() {
        val allIds = tabs.value.map { it.id }
        allIds.forEach { id ->
            cancelLoadTimeout(id)
            val currentSettings = settings.value
            val (closing, remainingIncognito) = tabManager.closeTab(
                tabId = id,
                desktopDefault = currentSettings.desktopModeDefault,
                zoomPercent = currentSettings.defaultZoomPercent
            )
            if (closing != null) {
                recordClosedTab(closing)
                _translatedTabOriginalUrls.value = _translatedTabOriginalUrls.value - closing.id
                webViewPool.destroyTab(closing.id, closing.isIncognito, remainingIncognito)
                _favicons.value = _favicons.value - closing.id
            }
        }
        syncAddressToActiveTab()
        viewModelScope.launch { persistSession() }
    }

    private fun recordClosedTab(tab: BrowserTab) {
        if (tab.isIncognito) return
        if (tab.url == BrowserConstants.HOME_URL || tab.url.isBlank()) return
        val record = ClosedTabRecord(
            url = tab.url,
            title = tab.title.ifBlank { tab.url },
            isDesktopMode = tab.isDesktopMode,
            zoomPercent = tab.zoomPercent
        )
        _recentlyClosedTabs.value = (listOf(record) + _recentlyClosedTabs.value)
            .distinctBy { it.url }
            .take(20)
    }

    fun reopenClosedTab(recordId: String? = null) {
        val list = _recentlyClosedTabs.value
        val target = if (recordId != null) list.firstOrNull { it.id == recordId } else list.firstOrNull()
        if (target == null) {
            _toastMessage.value = "No recently closed tabs"
            return
        }
        _recentlyClosedTabs.value = list.filterNot { it.id == target.id }
        val currentSettings = settings.value
        val reopened = tabManager.openTab(
            url = target.url,
            isIncognito = false,
            isDesktopMode = target.isDesktopMode,
            zoomPercent = target.zoomPercent,
            maxTabs = currentSettings.maxTabCount,
            select = true
        )
        if (reopened == null) {
            _toastMessage.value = "Tab limit reached (${currentSettings.maxTabCount} tabs)."
            return
        }
        webViewPool.setActiveTab(reopened.id)
        syncAddressToActiveTab()
        viewModelScope.launch { persistSession() }
    }

    fun onAddressInputChanged(input: String) {
        _addressInput.value = input
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            _suggestions.value = emptyList()
            _showSuggestions.value = false
            return
        }
        val isIncognito = activeTab.value?.isIncognito == true
        suggestJob?.cancel()
        if (isIncognito) {
            _suggestions.value = emptyList()
            _showSuggestions.value = false
            return
        }
        suggestJob = viewModelScope.launch {
            delay(250L)
            val list = repository.fetchSearchSuggestions(
                query = trimmed,
                engine = settings.value.searchEngine,
                isIncognito = false,
                bookmarks = bookmarks.value,
                history = history.value
            )
            _suggestions.value = list
            _showSuggestions.value = list.isNotEmpty()
        }
    }

    fun dismissSuggestions() {
        _showSuggestions.value = false
    }

    fun navigateFromAddressBar(rawInput: String) {
        _showSuggestions.value = false
        val trimmed = rawInput.trim()
        val typedScheme = SecurityUtils.extractScheme(trimmed)
        if (typedScheme in SecurityUtils.BLOCKED_DANGEROUS_SCHEMES) {
            _toastMessage.value = "Blocked '$typedScheme:' URL from address bar for security"
            return
        }
        val target = NavigationController.resolveInputToUrl(trimmed, settings.value)
        navigateToUrl(target)
    }

    fun searchSelectedText(selectedText: String) {
        val trimmed = selectedText.trim()
        if (trimmed.isEmpty()) return
        val searchUrl = NavigationController.buildQuerySearchUrl(
            query = trimmed,
            engine = settings.value.searchEngine,
            customSearchUrlTemplate = settings.value.customSearchUrlTemplate
        )
        openNewTab(url = searchUrl, isIncognito = activeTab.value?.isIncognito == true)
    }

    fun searchCurrentWebViewSelection() {
        val tab = activeTab.value ?: return
        webViewPool.evaluateInTab(tab.id, "(window.getSelection() || '').toString()") { raw ->
            val unquoted = raw?.trim()?.removeSurrounding("\"")?.replace("\\n", " ")?.trim().orEmpty()
            if (unquoted.isNotBlank() && unquoted != "null") {
                searchSelectedText(unquoted)
            }
        }
    }

    fun navigateToUrl(url: String) {
        _showSuggestions.value = false
        val tab = activeTab.value ?: return
        val policy = SecurityUtils.evaluateNavigationUrl(
            rawUrl = url,
            httpsOnlyModeEnabled = settings.value.httpsOnlyModeEnabled,
            isAppAssetHost = true
        )
        when (policy) {
            is UrlNavigationPolicy.Block -> {
                _toastMessage.value = policy.reason
                return
            }
            is UrlNavigationPolicy.ConfirmExternalScheme -> {
                _pendingExternalSchemePrompt.value = ExternalSchemePrompt(tab.id, policy.scheme, policy.url)
                return
            }
            is UrlNavigationPolicy.AllowWeb -> {
                val finalUrl = policy.normalizedUrl
                val isHome = finalUrl == BrowserConstants.HOME_URL
                if (isHome) {
                    cancelLoadTimeout(tab.id)
                }
                tabManager.updateTab(tab.id) {
                    it.copy(
                        url = finalUrl,
                        isLoading = !isHome,
                        hasCommittedContent = false,
                        progress = if (isHome) 0 else 12,
                        errorMessage = null,
                        networkErrorKind = NetworkErrorKind.NONE,
                        networkErrorCode = null,
                        failingUrl = if (isHome) null else finalUrl,
                        sslErrorMessage = null,
                        sslErrorFailingUrl = null,
                        httpsUpgradeFailedUrl = null,
                        httpsFallbackOriginalUrl = null,
                        safeBrowsingWarningUrl = null,
                        safeBrowsingThreatLabel = null,
                        isRendererUnresponsive = false,
                        rendererTerminatedMessage = null,
                        pendingRendererRecovery = false
                    )
                }
                _addressInput.value = if (isHome) "" else finalUrl
                if (!isHome) {
                    cancelPendingPermissionsForTab(tab.id)
                    startLoadTimeout(tab.id, finalUrl)
                    val liveWv = webViewPool.findWebView(tab.id)
                    if (liveWv != null) {
                        webViewPool.loadTabUrl(liveWv, tab.id, url)
                    } else {
                        webViewPool.registerPendingNavigationUrl(tab.id, url)
                    }
                } else {
                    cancelPendingPermissionsForTab(tab.id)
                    webViewPool.registerPendingNavigationUrl(tab.id, BrowserConstants.HOME_URL)
                }
                viewModelScope.launch { persistSession() }
            }
        }
    }

    fun goHome() {
        val home = settings.value.homepageUrl.ifBlank { BrowserConstants.HOME_URL }
        navigateToUrl(home)
    }

    fun goBack(): Boolean {
        val tab = activeTab.value ?: return false
        if (!tab.httpsUpgradeFailedUrl.isNullOrBlank() ||
            !tab.sslErrorMessage.isNullOrBlank() ||
            !tab.safeBrowsingWarningUrl.isNullOrBlank()
        ) {
            goBackFromSecurityWarning(tab.id)
            return true
        }
        if (tab.url == BrowserConstants.HOME_URL) return false
        val wv = webViewPool.findWebView(tab.id)
        return if (wv != null && wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            navigateToUrl(BrowserConstants.HOME_URL)
            true
        }
    }

    fun goForward() {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            val wv = webViewPool.findWebView(tab.id)
            val forwardUrl = wv?.url
            if (wv != null && !forwardUrl.isNullOrBlank() && forwardUrl != BrowserConstants.HOME_URL) {
                tabManager.updateTab(tab.id) { it.copy(url = forwardUrl) }
                _addressInput.value = forwardUrl
            }
            return
        }
        val wv = webViewPool.findWebView(tab.id)
        if (wv != null && wv.canGoForward()) {
            wv.goForward()
        }
    }

    fun refreshOrStop() {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) return
        val wv = webViewPool.findWebView(tab.id)
        if (tab.isLoading) {
            cancelLoadTimeout(tab.id)
            wv?.stopLoading()
            tabManager.updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else if (tab.errorMessage != null || !tab.hasCommittedContent || wv == null) {
            navigateToUrl(tab.failingUrl ?: tab.url)
        } else {
            tabManager.updateTab(tab.id) {
                it.copy(
                    isLoading = true,
                    progress = 12,
                    errorMessage = null,
                    networkErrorKind = NetworkErrorKind.NONE,
                    networkErrorCode = null
                )
            }
            startLoadTimeout(tab.id, tab.url)
            webViewPool.markUserInitiatedNavigation(tab.id)
            wv.reload()
        }
    }

    fun toggleDesktopMode() {
        val tab = activeTab.value ?: return
        val next = !tab.isDesktopMode
        tabManager.updateTab(tab.id) { it.copy(isDesktopMode = next) }
        webViewPool.findWebView(tab.id)?.let { wv ->
            webViewPool.applySettings(wv, tab.copy(isDesktopMode = next), settings.value)
            if (tab.url != BrowserConstants.HOME_URL) wv.reload()
        }
        _toastMessage.value = if (next) "Desktop User-Agent enabled" else "Mobile User-Agent enabled"
        viewModelScope.launch { persistSession() }
    }

    fun adjustZoom(deltaPercent: Int) {
        val tab = activeTab.value ?: return
        val updated = (tab.zoomPercent + deltaPercent).coerceIn(50, 200)
        tabManager.updateTab(tab.id) { it.copy(zoomPercent = updated) }
        webViewPool.findWebView(tab.id)?.let { wv ->
            webViewPool.applySettings(wv, tab.copy(zoomPercent = updated), settings.value)
        }
    }

    fun toggleCurrentPageBookmark() {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            _toastMessage.value = "Open a webpage to bookmark it."
            return
        }
        viewModelScope.launch {
            val added = bookmarkManager.toggleBookmark(tab.title, tab.url, bookmarks.value)
            _toastMessage.value = if (added) "Bookmark saved" else "Bookmark removed"
        }
    }

    fun saveBookmark(id: String?, title: String, url: String, folderId: String) {
        viewModelScope.launch {
            bookmarkManager.addOrUpdateBookmark(id, title, url, folderId)
            _editingBookmark.value = null
            _activeModal.value = BrowserModal.BOOKMARKS
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { bookmarkManager.removeBookmarkById(id) }
    }

    fun createBookmarkFolder(name: String) {
        viewModelScope.launch { bookmarkManager.createFolder(name) }
    }

    fun deleteBookmarkFolder(folderId: String) {
        viewModelScope.launch { bookmarkManager.deleteFolder(folderId) }
    }

    fun openEditBookmark(item: BookmarkItem?) {
        _editingBookmark.value = item
        _activeModal.value = BrowserModal.EDIT_BOOKMARK
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch { historyManager.deleteEntry(id) }
    }

    fun clearHistory(range: HistoryClearRange) {
        viewModelScope.launch {
            historyManager.clearByRange(range)
            _toastMessage.value = "History cleared (${range.label})"
        }
    }

    fun clearWebCacheAndCookies(clearCookies: Boolean, clearCache: Boolean, clearSiteData: Boolean) {
        webViewPool.clearBrowsingData(clearCookies, clearCache, clearSiteData)
        _toastMessage.value = "Selected site data cleared"
    }

    fun clearBrowsingData(
        clearHistory: Boolean,
        clearCookies: Boolean,
        clearCache: Boolean,
        clearSiteData: Boolean,
        clearDownloads: Boolean,
        clearSitePermissions: Boolean,
        range: HistoryClearRange
    ) {
        viewModelScope.launch {
            if (clearHistory) {
                historyManager.clearByRange(range)
            }
            if (clearCookies || clearCache || clearSiteData) {
                webViewPool.clearBrowsingData(clearCookies, clearCache, clearSiteData)
            }
            if (clearDownloads) {
                val cutoff = if (range.durationMs == null) null else System.currentTimeMillis() - range.durationMs
                repository.deleteDownloadsSince(cutoff)
            }
            if (clearSitePermissions) {
                val cutoff = if (range.durationMs == null) null else System.currentTimeMillis() - range.durationMs
                repository.clearSitePermissionsSince(cutoff)
            }
            _toastMessage.value = "Cleared selected browsing data (${range.label})"
        }
    }

    fun performClearOnExitIfEnabled() {
        if (!settings.value.clearDataOnExit) return
        webViewPool.clearBrowsingData(clearCookies = true, clearCache = true, clearSiteData = true)
        viewModelScope.launch {
            historyManager.clearByRange(HistoryClearRange.ALL_TIME)
        }
    }

    fun saveShortcut(title: String, url: String) {
        val cleanUrl = NavigationController.resolveInputToUrl(url, settings.value)
        viewModelScope.launch {
            repository.saveShortcut(
                ShortcutItem(
                    id = "sc_${UUID.randomUUID()}",
                    title = title.ifBlank { cleanUrl },
                    url = cleanUrl,
                    iconType = "web",
                    sortOrder = shortcuts.value.size
                )
            )
            _activeModal.value = BrowserModal.NONE
        }
    }

    fun deleteShortcut(id: String) {
        viewModelScope.launch { repository.deleteShortcut(id) }
    }

    // --- Downloads & APK confirmation ---

    private fun startEnqueuedDownload(
        url: String,
        fileName: String,
        userAgent: String,
        mimeType: String,
        isIncognito: Boolean
    ) {
        val curSettings = settings.value
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            curSettings.downloadNotificationsEnabled &&
            !requestedNotificationPermissionOnce
        ) {
            requestedNotificationPermissionOnce = true
            onRequestAndroidPermissions?.invoke(listOf(Manifest.permission.POST_NOTIFICATIONS)) { }
        }
        val referer = activeTab.value?.url?.takeIf { SecurityUtils.isHttpOrHttpsUrl(it) }
        viewModelScope.launch {
            val res = downloadManager.enqueueDownload(
                url = url,
                fileName = fileName,
                userAgent = userAgent,
                mimeType = mimeType,
                isIncognito = isIncognito,
                refererUrl = referer,
                wifiOnly = curSettings.downloadOverWifiOnly,
                notificationsEnabled = curSettings.downloadNotificationsEnabled
            )
            res.onSuccess {
                _toastMessage.value = "Downloading ${it.fileName}"
                _activeModal.value = BrowserModal.DOWNLOADS
            }.onFailure { err ->
                _toastMessage.value = "Download failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    private fun startDataUrlDownload(
        dataUrl: String,
        fileName: String,
        mimeType: String,
        sourceHost: String
    ) {
        val curSettings = settings.value
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            curSettings.downloadNotificationsEnabled &&
            !requestedNotificationPermissionOnce
        ) {
            requestedNotificationPermissionOnce = true
            onRequestAndroidPermissions?.invoke(listOf(Manifest.permission.POST_NOTIFICATIONS)) { }
        }
        viewModelScope.launch {
            val res = downloadManager.enqueueDataUrlDownload(
                dataUrl = dataUrl,
                fileName = fileName,
                mimeType = mimeType,
                sourceHost = sourceHost,
                wifiOnly = curSettings.downloadOverWifiOnly,
                notificationsEnabled = curSettings.downloadNotificationsEnabled
            )
            res.onSuccess {
                _toastMessage.value = "Saved ${it.fileName}"
                _activeModal.value = BrowserModal.DOWNLOADS
            }.onFailure { err ->
                _toastMessage.value = "Download failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun confirmRiskyDownload() {
        val pending = _pendingRiskyDownload.value ?: return
        _pendingRiskyDownload.value = null
        if (pending.url.startsWith("data:", ignoreCase = true)) {
            startDataUrlDownload(
                dataUrl = pending.url,
                fileName = pending.fileName,
                mimeType = pending.mimeType,
                sourceHost = pending.sourceHost
            )
        } else {
            startEnqueuedDownload(
                url = pending.url,
                fileName = pending.fileName,
                userAgent = pending.userAgent,
                mimeType = pending.mimeType,
                isIncognito = pending.isIncognito
            )
        }
    }

    fun dismissRiskyDownload() {
        _pendingRiskyDownload.value = null
        _toastMessage.value = "Download cancelled"
    }

    fun requestOpenDownloadedFile(item: DownloadItem) {
        if (SecurityUtils.isApkFile(item.fileName, item.mimeType)) {
            _pendingApkInstall.value = item
        } else {
            openDownloadedFile(item)
        }
    }

    fun confirmApkInstall() {
        val item = _pendingApkInstall.value ?: return
        _pendingApkInstall.value = null
        openDownloadedFile(item)
    }

    fun dismissApkInstall() {
        _pendingApkInstall.value = null
    }

    fun openDownloadedFile(item: DownloadItem) {
        if (!downloadManager.openDownloadedFile(item)) {
            _toastMessage.value = "No viewer available for ${item.fileName}"
        }
    }

    fun shareDownloadedFile(item: DownloadItem) {
        if (!downloadManager.shareDownloadedFile(item)) {
            _toastMessage.value = "Unable to share ${item.fileName}"
        }
    }

    fun pauseDownload(item: DownloadItem) {
        viewModelScope.launch { downloadManager.pauseDownload(item) }
    }

    fun resumeDownload(item: DownloadItem) {
        val cur = settings.value
        viewModelScope.launch {
            val res = downloadManager.resumeDownload(
                item = item,
                userAgent = BrowserConstants.DESKTOP_USER_AGENT,
                wifiOnly = cur.downloadOverWifiOnly,
                notificationsEnabled = cur.downloadNotificationsEnabled
            )
            res.onFailure { err ->
                _toastMessage.value = err.message ?: "Could not resume download"
            }
        }
    }

    fun confirmDeleteDownload(item: DownloadItem, deleteLocalFile: Boolean) {
        viewModelScope.launch {
            downloadManager.deleteDownloadConfirmed(item, deleteLocalFile)
            _toastMessage.value = "Deleted ${item.fileName}"
        }
    }

    fun openSystemDownloads() {
        if (!downloadManager.openSystemDownloadsApp()) {
            _toastMessage.value = "Downloads app unavailable"
        }
    }

    fun cancelDownload(item: DownloadItem) {
        viewModelScope.launch { downloadManager.cancelDownload(item) }
    }

    fun retryDownload(item: DownloadItem) {
        val cur = settings.value
        viewModelScope.launch {
            val res = downloadManager.retryDownload(
                item = item,
                userAgent = BrowserConstants.DESKTOP_USER_AGENT,
                wifiOnly = cur.downloadOverWifiOnly,
                notificationsEnabled = cur.downloadNotificationsEnabled
            )
            res.onFailure { err ->
                _toastMessage.value = "Retry failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun clearDownloadHistory() {
        viewModelScope.launch { downloadManager.clearAllRecords() }
    }

    // --- Phase 7 Security Warnings & Site Permissions ---

    fun allowHttpFallbackForCurrentTab(tabId: String) {
        val tab = tabs.value.firstOrNull { it.id == tabId } ?: return
        val httpUrl = tab.httpsFallbackOriginalUrl ?: return
        tabManager.updateTab(tabId) {
            it.copy(
                httpsUpgradeFailedUrl = null,
                httpsFallbackOriginalUrl = null,
                url = httpUrl
            )
        }
        _addressInput.value = httpUrl
        webViewPool.allowHttpFallbackForSessionAndLoad(tabId, httpUrl)
    }

    fun proceedPendingSslError(tabId: String) {
        tabManager.updateTab(tabId) {
            it.copy(sslErrorMessage = null, sslErrorFailingUrl = null, isLoading = true)
        }
        webViewPool.proceedPendingSslError(tabId)
    }

    fun cancelPendingSslError(tabId: String) {
        webViewPool.cancelPendingSslError(tabId)
        goBackFromSecurityWarning(tabId)
    }

    fun resolveSafeBrowsingWarning(tabId: String, proceed: Boolean) {
        tabManager.updateTab(tabId) {
            it.copy(safeBrowsingWarningUrl = null, safeBrowsingThreatLabel = null)
        }
        webViewPool.resolveSafeBrowsingHit(tabId, proceed)
        if (!proceed) {
            val wv = webViewPool.findWebView(tabId)
            if (wv == null || !wv.canGoBack()) {
                navigateToUrl(BrowserConstants.HOME_URL)
            }
        }
    }

    fun goBackFromSecurityWarning(tabId: String) {
        webViewPool.cancelPendingSslError(tabId)
        webViewPool.resolveSafeBrowsingHit(tabId, proceed = false)
        tabManager.updateTab(tabId) {
            it.copy(
                sslErrorMessage = null,
                sslErrorFailingUrl = null,
                httpsUpgradeFailedUrl = null,
                httpsFallbackOriginalUrl = null,
                safeBrowsingWarningUrl = null,
                safeBrowsingThreatLabel = null
            )
        }
        val wv = webViewPool.findWebView(tabId)
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            navigateToUrl(BrowserConstants.HOME_URL)
        }
    }

    fun confirmExternalScheme() {
        val prompt = _pendingExternalSchemePrompt.value ?: return
        _pendingExternalSchemePrompt.value = null
        webViewPool.launchConfirmedExternalUri(prompt.tabId, prompt.url)
    }

    fun dismissExternalScheme() {
        _pendingExternalSchemePrompt.value = null
    }

    private fun enqueueSitePermissionPrompt(
        prompt: SitePermissionPrompt,
        handle: PendingPermissionHandle
    ) {
        if (handle.isSettled() || tabs.value.none { it.id == prompt.tabId }) {
            handle.deny(false)
            activePermissionHandles.remove(handle)
            return
        }
        permissionPromptQueue.addLast(prompt to handle)
        _pendingSitePermissionPrompt.value = permissionPromptQueue.firstOrNull()?.first
    }

    private fun cancelPendingPermissionsForTab(tabId: String) {
        activePermissionHandles.filter { it.tabId == tabId }.forEach {
            it.deny(false)
            activePermissionHandles.remove(it)
        }
        permissionPromptQueue.removeAll { it.first.tabId == tabId }
        _pendingSitePermissionPrompt.value = permissionPromptQueue.firstOrNull()?.first
    }

    fun resolveSitePermissionPrompt(allow: Boolean, rememberDecision: Boolean) {
        val entry = permissionPromptQueue.removeFirstOrNull()
        _pendingSitePermissionPrompt.value = permissionPromptQueue.firstOrNull()?.first
        val (prompt, handle) = entry ?: return

        if (handle.isSettled()) {
            activePermissionHandles.remove(handle)
            return
        }

        if (!allow) {
            if (rememberDecision) {
                viewModelScope.launch {
                    prompt.permissions.forEach { perm ->
                        repository.setSitePermission(prompt.host, perm, granted = false)
                    }
                }
            }
            handle.deny(retainGeo = rememberDecision)
            activePermissionHandles.remove(handle)
            return
        }

        val androidPerms = SitePermissionLifecycleHelper.mapSitePermsToAndroidPerms(prompt.permissions)
        val finishAllow: (Boolean) -> Unit = { sysGranted ->
            if (!handle.isSettled()) {
                if (sysGranted) {
                    if (rememberDecision) {
                        viewModelScope.launch {
                            prompt.permissions.forEach { perm ->
                                repository.setSitePermission(prompt.host, perm, granted = true)
                            }
                        }
                    }
                    handle.grant(prompt.permissions, retainGeo = rememberDecision)
                } else {
                    handle.deny(retainGeo = false)
                    _toastMessage.value = "System permission denied by user"
                }
            }
            activePermissionHandles.remove(handle)
        }

        val dispatcher = onRequestAndroidPermissions
        if (androidPerms.isNotEmpty() && dispatcher != null) {
            dispatcher(androidPerms, finishAllow)
        } else {
            finishAllow(true)
        }
    }

    fun setSitePermission(host: String, permission: String, granted: Boolean) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSitePermission(host, permission, granted)
        }
    }

    fun revokeSitePermission(host: String, permission: String) {
        viewModelScope.launch {
            repository.revokeSitePermission(host, permission)
        }
    }

    fun clearAllSitePermissions() {
        viewModelScope.launch {
            repository.clearSitePermissionsSince(null)
            _toastMessage.value = "All remembered site permissions cleared"
        }
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val prev = settings.value
        val next = transform(prev)
        viewModelScope.launch { repository.updateSettings(next) }
        if (next.addressBarPosition != prev.addressBarPosition) {
            val targetSlot = if (next.addressBarPosition == AddressBarPosition.BOTTOM) {
                HudPositionSlot.BOTTOM
            } else {
                HudPositionSlot.TOP
            }
            updateHudWorkspace(recordHistory = false) { w ->
                w.copy(
                    mobileProfile = w.mobileProfile.copy(
                        searchBar = w.mobileProfile.searchBar.copy(positionSlot = targetSlot)
                    ),
                    desktopProfile = w.desktopProfile.copy(
                        searchBar = w.desktopProfile.searchBar.copy(positionSlot = targetSlot)
                    )
                )
            }
        }
    }

    fun validateCustomSearchTemplate(template: String): CustomSearchValidation =
        repository.searchEngineRepository.validateCustomTemplate(template)

    // --- Phase 2 Ad Blocker actions ---

    fun updateAdBlockFiltersNow() {
        viewModelScope.launch {
            val res = adBlockManager.refreshAllFilterLists()
            res.onSuccess { count ->
                _toastMessage.value = "Updated filter lists ($count active rules)"
            }.onFailure { err ->
                _toastMessage.value = "Filter update failed: ${err.message ?: "Network error"}"
            }
        }
    }

    fun updateCustomAdBlockRules(rulesText: String) {
        updateSettings { it.copy(customAdBlockRules = rulesText) }
        viewModelScope.launch {
            adBlockManager.reloadCustomRules(rulesText)
            _toastMessage.value = "Custom ad-block rules applied"
        }
    }

    fun setSiteAdBlockEnabled(host: String, enabled: Boolean) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteAdBlockEnabled(host, enabled)
            _toastMessage.value = if (enabled) "Ads blocked on $host" else "Ads allowed on $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteDarkModeOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteDarkModeOverride(host, mode)
            _toastMessage.value = "Site theme set to $mode for $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteAllowInsecureContent(host: String, allow: Boolean) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteAllowInsecureContent(host, allow)
            _toastMessage.value = if (allow) {
                "Mixed insecure content allowed for $host"
            } else {
                "Mixed insecure content blocked on $host"
            }
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteDesktopModeOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteDesktopModeOverride(host, mode)
            _toastMessage.value = "Desktop view override ($mode) saved for $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteJavaScriptOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteJavaScriptOverride(host, mode)
            _toastMessage.value = "JavaScript setting ($mode) saved for $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteLoadImagesOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteLoadImagesOverride(host, mode)
            _toastMessage.value = "Images setting ($mode) saved for $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSitePopupsOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSitePopupsOverride(host, mode)
            _toastMessage.value = "Pop-ups setting ($mode) saved for $host"
        }
    }

    fun setSiteSoundOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteSoundOverride(host, mode)
            _toastMessage.value = "Sound setting ($mode) saved for $host"
            activeTab.value?.let { tab ->
                if (tab.url != BrowserConstants.HOME_URL) {
                    webViewPool.findWebView(tab.id)?.reload()
                }
            }
        }
    }

    fun setSiteAutoDownloadsOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteAutoDownloadsOverride(host, mode)
            _toastMessage.value = "Automatic downloads ($mode) saved for $host"
        }
    }

    fun setSiteThirdPartyCookiesOverride(host: String, mode: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.setSiteThirdPartyCookiesOverride(host, mode)
            _toastMessage.value = "Third-party cookies ($mode) saved for $host"
        }
    }

    fun clearCookiesForSite(host: String) {
        if (host.isBlank()) return
        webViewPool.clearCookiesForHost(host)
        _toastMessage.value = "Cleared cookies for $host"
    }

    fun clearSiteDataForSite(host: String) {
        if (host.isBlank()) return
        webViewPool.clearSiteDataForHost(host)
        _toastMessage.value = "Cleared cookies, storage & location data for $host"
    }

    fun clearBrowserCacheOnly() {
        webViewPool.clearBrowsingData(clearCookies = false, clearCache = true, clearSiteData = false)
        _toastMessage.value = "Cleared shared browser WebView cache"
    }

    fun resetSiteSettingsAndPermissions(host: String) {
        if (host.isBlank()) return
        viewModelScope.launch {
            repository.resetSiteSettingsAndPermissions(host)
            webViewPool.clearSiteDataForHost(host)
            _toastMessage.value = "Reset all permissions, site data & settings for $host"
        }
    }

    // --- Screenshots, Storage & System Integration Helpers ---

    fun refreshScreenshotsList() {
        viewModelScope.launch {
            _screenshots.value = screenshotManager.listScreenshots()
        }
    }

    fun captureVisibleScreenshot(activity: Activity) {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            _toastMessage.value = "Open a webpage to capture a screenshot"
            return
        }
        if (shouldUseSecureWindow(_isAppLocked.value, _requiresIncognitoUnlock.value, tab.isIncognito)) {
            _toastMessage.value = "Screenshots are blocked in protected Incognito or locked mode"
            return
        }
        val webView = webViewPool.findWebView(tab.id) ?: run {
            _toastMessage.value = "Webpage view is not ready yet"
            return
        }
        if (_isCapturingScreenshot.value) return
        viewModelScope.launch {
            _isCapturingScreenshot.value = true
            val res = screenshotManager.captureVisibleWebView(activity, webView, tab.title)
            _isCapturingScreenshot.value = false
            res.onSuccess { item ->
                _latestScreenshot.value = item
                _screenshots.value = screenshotManager.listScreenshots()
                _activeModal.value = BrowserModal.SCREENSHOTS
                _toastMessage.value = "Saved screenshot to Pictures/AKASH Browser"
            }.onFailure { err ->
                _toastMessage.value = "Screenshot failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun captureFullPageScreenshot(activity: Activity) {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            _toastMessage.value = "Open a webpage to capture a screenshot"
            return
        }
        if (shouldUseSecureWindow(_isAppLocked.value, _requiresIncognitoUnlock.value, tab.isIncognito)) {
            _toastMessage.value = "Screenshots are blocked in protected Incognito or locked mode"
            return
        }
        val webView = webViewPool.findWebView(tab.id) ?: run {
            _toastMessage.value = "Webpage view is not ready yet"
            return
        }
        if (_isCapturingScreenshot.value) return
        viewModelScope.launch {
            _isCapturingScreenshot.value = true
            val res = screenshotManager.captureFullPageWebView(activity, webView, tab.title)
            _isCapturingScreenshot.value = false
            res.onSuccess { item ->
                _latestScreenshot.value = item
                _screenshots.value = screenshotManager.listScreenshots()
                _activeModal.value = BrowserModal.SCREENSHOTS
                _toastMessage.value = "Saved full-page screenshot to Pictures/AKASH Browser"
            }.onFailure { err ->
                _toastMessage.value = "Full-page capture failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun shareScreenshot(item: ScreenshotItem) {
        if (!screenshotManager.shareScreenshot(item)) {
            _toastMessage.value = "Unable to share screenshot"
        }
    }

    fun openScreenshot(item: ScreenshotItem) {
        if (!screenshotManager.openScreenshotInGallery(item)) {
            _toastMessage.value = "No image viewer available"
        }
    }

    fun deleteScreenshot(item: ScreenshotItem) {
        viewModelScope.launch {
            val ok = screenshotManager.deleteScreenshot(item.uriString)
            if (_latestScreenshot.value?.uriString == item.uriString) {
                _latestScreenshot.value = null
            }
            _screenshots.value = screenshotManager.listScreenshots()
            _toastMessage.value = if (ok) "Screenshot deleted" else "Could not delete screenshot"
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageUsage.value = repository.computeStorageUsageSummary()
        }
    }

    fun isWallpaperMissing(): Boolean {
        val s = settings.value
        if (s.homepageBackground != HomepageBackground.CUSTOM_IMAGE) return false
        val url = s.customBackgroundUrl
        return url.startsWith(BrowserRepository.LOCAL_WALLPAPER_URI) && !repository.isLocalWallpaperAvailable()
    }

    fun updateDefaultBrowserStatus(isDefault: Boolean) {
        _isDefaultBrowser.value = isDefault
    }

    fun updatePermanentlyDeniedPermissions(perms: Set<String>) {
        _permanentlyDeniedPermissions.value = perms
    }

    fun promptPermanentPermissionSettings(permLabel: String) {
        _pendingPermanentDeniedPrompt.value = permLabel
    }

    fun dismissPermanentPermissionSettings() {
        _pendingPermanentDeniedPrompt.value = null
    }

    // --- Link Context Menu & Quick Download ---

    fun dismissLinkContextTarget() {
        _linkLongPressTarget.value = null
    }

    fun downloadResourceUrl(url: String) {
        val cleanUrl = url.trim()
        if (!SecurityUtils.isHttpOrHttpsUrl(cleanUrl)) {
            _toastMessage.value = "Only HTTP/HTTPS downloads are supported"
            return
        }
        val guessed = SecurityUtils.sanitizeFileName(
            cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "download_${System.currentTimeMillis()}" }
        )
        startEnqueuedDownload(
            url = cleanUrl,
            fileName = guessed,
            userAgent = BrowserConstants.DESKTOP_USER_AGENT,
            mimeType = "application/octet-stream",
            isIncognito = activeTab.value?.isIncognito == true
        )
    }

    // --- Find in Page ---

    fun openFindInPage() {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            _toastMessage.value = "Open a webpage to search inside it"
            return
        }
        _findInPageState.value = FindInPageState(visible = true)
    }

    fun closeFindInPage() {
        activeTab.value?.let { webViewPool.clearFindMatches(it.id) }
        _findInPageState.value = FindInPageState()
    }

    fun updateFindQuery(query: String) {
        _findInPageState.value = _findInPageState.value.copy(query = query)
        val tabId = activeTab.value?.id ?: return
        webViewPool.findInPage(tabId, query)
    }

    fun findNextMatch() {
        val tabId = activeTab.value?.id ?: return
        webViewPool.findNext(tabId, forward = true)
    }

    fun findPreviousMatch() {
        val tabId = activeTab.value?.id ?: return
        webViewPool.findNext(tabId, forward = false)
    }

    // --- Reading & Web Tools (Translate, Font Size, Images, Save Page, Read Later, Source, Info) ---

    fun translateCurrentPage(targetLangCode: String) {
        val tab = activeTab.value ?: return
        if (!SecurityUtils.isHttpOrHttpsUrl(tab.url)) {
            _toastMessage.value = "Open a web page to translate"
            return
        }
        val originalUrl = _translatedTabOriginalUrls.value[tab.id] ?: tab.url
        _translatedTabOriginalUrls.value = _translatedTabOriginalUrls.value + (tab.id to originalUrl)
        val encoded = URLEncoder.encode(originalUrl, "UTF-8")
        val translateUrl = "https://translate.google.com/translate?sl=auto&tl=$targetLangCode&u=$encoded"
        _activeModal.value = BrowserModal.NONE
        navigateToUrl(translateUrl)
    }

    fun restoreOriginalUntranslatedPage() {
        val tab = activeTab.value ?: return
        val originalUrl = _translatedTabOriginalUrls.value[tab.id] ?: return
        _translatedTabOriginalUrls.value = _translatedTabOriginalUrls.value - tab.id
        _activeModal.value = BrowserModal.NONE
        navigateToUrl(originalUrl)
    }

    fun adjustFontSize(deltaSp: Int) {
        val updated = (settings.value.fontSizeSp + deltaSp).coerceIn(12, 24)
        updateSettings { it.copy(fontSizeSp = updated) }
        _toastMessage.value = "Default text size: ${updated}sp"
    }

    fun toggleLoadImages() {
        val next = !settings.value.loadImages
        updateSettings { it.copy(loadImages = next) }
        _toastMessage.value = if (next) "Page images enabled" else "Page images paused (data saver)"
    }

    fun saveCurrentPageOffline() {
        val tab = activeTab.value ?: return
        if (!SecurityUtils.isHttpOrHttpsUrl(tab.url)) {
            _toastMessage.value = "Open a web page to save it offline"
            return
        }
        val safeTitle = SecurityUtils.sanitizeFileName(tab.title.ifBlank { SecurityUtils.extractHost(tab.url) }, "page")
            .take(48)
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.html"
        val destFile = File(repository.getSavedPagesDir(), fileName)
        webViewPool.captureOfflineHtmlSnapshot(tab.id, tab.url, destFile) { ok ->
            viewModelScope.launch {
                if (ok) {
                    _savedWebPages.value = repository.listSavedWebPages()
                    _toastMessage.value = "Saved page for offline reading"
                } else {
                    _toastMessage.value = "Could not save webpage snapshot"
                }
            }
        }
    }

    fun refreshSavedPagesList() {
        viewModelScope.launch {
            _savedWebPages.value = repository.listSavedWebPages()
        }
    }

    fun openSavedPage(item: SavedWebPageItem) {
        _activeModal.value = BrowserModal.NONE
        navigateToUrl("https://appassets.androidplatform.net/saved/${item.fileName}")
    }

    fun deleteSavedPage(item: SavedWebPageItem) {
        viewModelScope.launch {
            repository.deleteSavedWebPage(item.filePath)
            _savedWebPages.value = repository.listSavedWebPages()
            _toastMessage.value = "Deleted saved page"
        }
    }

    fun addCurrentPageToReadLater() {
        val tab = activeTab.value ?: return
        if (!SecurityUtils.isHttpOrHttpsUrl(tab.url)) {
            _toastMessage.value = "Open a webpage to save for later"
            return
        }
        viewModelScope.launch {
            val existing = readLaterItems.value.firstOrNull { it.url == tab.url }
            if (existing != null) {
                _toastMessage.value = "Already in Read Later"
                return@launch
            }
            repository.saveReadLater(
                ReadLaterItem(
                    title = tab.title.ifBlank { tab.url },
                    url = tab.url
                )
            )
            _toastMessage.value = "Added to Read Later"
        }
    }

    fun toggleReadLaterDone(item: ReadLaterItem) {
        viewModelScope.launch {
            repository.saveReadLater(item.copy(isRead = !item.isRead))
        }
    }

    fun deleteReadLater(id: String) {
        viewModelScope.launch { repository.deleteReadLater(id) }
    }

    fun openViewPageSource() {
        val tab = activeTab.value ?: return
        if (tab.url == BrowserConstants.HOME_URL) {
            _toastMessage.value = "Open a webpage to view its HTML source"
            return
        }
        webViewPool.extractPageSource(tab.id) { html ->
            _pageSourceState.value = PageSourceState(
                url = tab.url,
                title = tab.title.ifBlank { tab.url },
                htmlSource = html.ifBlank { "<!-- No HTML source available -->" }
            )
        }
    }

    fun closeViewPageSource() {
        _pageSourceState.value = null
    }

    fun openWebpageInfo() {
        val tab = activeTab.value ?: return
        val host = SecurityUtils.extractHost(tab.url)
        val blocked = adBlockTabStats.value[tab.id]?.blockedCount ?: 0
        val currentSettings = settings.value
        val controls = siteControls.value.firstOrNull { it.host.equals(host, ignoreCase = true) }
        val effectiveJs = when (controls?.javaScriptOverride) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> currentSettings.javaScriptEnabled
        }
        val effectiveImages = when (controls?.loadImagesOverride) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> currentSettings.loadImages
        }
        val effectiveDesktop = when (controls?.desktopModeOverride) {
            "DESKTOP" -> true
            "MOBILE" -> false
            else -> tab.isDesktopMode
        }
        if (tab.url == BrowserConstants.HOME_URL) {
            _webPageInfo.value = WebPageInfo(
                title = "Home",
                url = tab.url,
                host = "Internal",
                isHttps = true,
                sslErrorMessage = null,
                isDesktopMode = effectiveDesktop,
                blockedCount = blocked,
                adBlockEnabled = currentSettings.adBlockEnabled,
                safeBrowsingEnabled = currentSettings.safeBrowsingEnabled,
                cookiesEnabled = currentSettings.cookiesEnabled,
                javaScriptEnabled = effectiveJs,
                imagesEnabled = effectiveImages
            )
            _activeModal.value = BrowserModal.WEB_PAGE_INFO
            return
        }
        webViewPool.extractPageMetaInfo(tab.id) { charset, description ->
            _webPageInfo.value = WebPageInfo(
                title = tab.title.ifBlank { tab.url },
                url = tab.url,
                host = host,
                isHttps = SecurityUtils.isHttpsUrl(tab.url),
                sslErrorMessage = tab.sslErrorMessage,
                isDesktopMode = effectiveDesktop,
                charset = charset,
                description = description,
                blockedCount = blocked,
                adBlockEnabled = currentSettings.adBlockEnabled && (controls?.adBlockEnabled ?: true),
                safeBrowsingEnabled = currentSettings.safeBrowsingEnabled,
                cookiesEnabled = currentSettings.cookiesEnabled,
                javaScriptEnabled = effectiveJs,
                imagesEnabled = effectiveImages
            )
            _activeModal.value = BrowserModal.WEB_PAGE_INFO
        }
    }

    // --- UserScripts ---

    fun saveUserscript(existingId: String?, rawSource: String, enabled: Boolean = true) {
        val trimmed = rawSource.trim()
        if (trimmed.isEmpty()) {
            _toastMessage.value = "Script source cannot be empty"
            return
        }
        if (trimmed.toByteArray(Charsets.UTF_8).size > SecurityUtils.MAX_USERSCRIPT_BYTES) {
            _toastMessage.value = "UserScript exceeds 2 MB safety limit"
            return
        }
        val meta = UserscriptParser.parse(trimmed)
        viewModelScope.launch {
            repository.saveUserscript(
                UserscriptItem(
                    id = existingId ?: UUID.randomUUID().toString(),
                    name = meta.name,
                    version = meta.version,
                    description = meta.description,
                    matchPatterns = meta.matches.joinToString(", "),
                    excludePatterns = meta.excludes.joinToString(", "),
                    runAt = meta.runAt,
                    source = trimmed,
                    enabled = enabled
                )
            )
            _toastMessage.value = "Saved UserScript: ${meta.name}"
        }
    }

    fun toggleUserscriptEnabled(item: UserscriptItem) {
        viewModelScope.launch {
            repository.saveUserscript(item.copy(enabled = !item.enabled))
        }
    }

    fun deleteUserscript(id: String) {
        viewModelScope.launch {
            repository.deleteUserscript(id)
            _toastMessage.value = "UserScript deleted"
        }
    }

    // --- Bookmark Import/Export, Backup/Restore & Local Wallpaper ---

    fun exportBookmarksHtml(): String =
        BookmarkImportExportHelper.exportBookmarksToHtml(bookmarks.value, folders.value)

    fun importBookmarksFromText(rawContent: String) {
        val parsed = BookmarkImportExportHelper.parseImportedBookmarks(rawContent)
        if (parsed.isEmpty()) {
            _toastMessage.value = "No valid HTTP/HTTPS bookmarks found in file"
            return
        }
        val existingUrls = bookmarks.value.map { it.url.lowercase() }.toSet()
        val toAdd = parsed.filter { it.url.lowercase() !in existingUrls }
        viewModelScope.launch {
            if (toAdd.isNotEmpty()) {
                repository.saveBookmarks(toAdd)
            }
            _toastMessage.value = if (toAdd.isNotEmpty()) {
                "Imported ${toAdd.size} new bookmarks"
            } else {
                "All bookmarks in file already exist"
            }
        }
    }

    fun exportSettingsBackupJson(): String =
        BookmarkImportExportHelper.exportBackupToJson(
            settings = settings.value,
            folders = folders.value,
            bookmarks = bookmarks.value,
            shortcuts = shortcuts.value,
            readLater = readLaterItems.value,
            userscripts = userscripts.value
        )

    fun restoreSettingsFromJson(rawJson: String) {
        val bundle = BookmarkImportExportHelper.parseBackupFromJson(rawJson, settings.value)
        if (bundle == null) {
            _toastMessage.value = "Invalid backup file"
            return
        }
        viewModelScope.launch {
            repository.restoreBackupBundle(bundle)
            _toastMessage.value = "Settings & browser data restored"
        }
    }

    fun applyLocalWallpaperUri(uri: Uri) {
        viewModelScope.launch {
            val savedToken = repository.saveLocalWallpaperFromUri(uri)
            if (savedToken == null) {
                _toastMessage.value = "Could not load selected image"
                return@launch
            }
            lastLoadedCustomBgUrl = ""
            updateSettings {
                it.copy(
                    homepageBackground = HomepageBackground.CUSTOM_IMAGE,
                    customBackgroundUrl = savedToken
                )
            }
            _toastMessage.value = "Custom homepage wallpaper applied"
        }
    }

    fun clearLocalWallpaper() {
        viewModelScope.launch {
            repository.clearLocalWallpaper()
            lastLoadedCustomBgUrl = ""
            _customHomepageBg.value = null
            updateSettings {
                it.copy(
                    homepageBackground = HomepageBackground.CLEAN_WHITE,
                    customBackgroundUrl = ""
                )
            }
            _toastMessage.value = "Wallpaper reset to Clean White"
        }
    }

    fun showToastMessage(message: String) {
        _toastMessage.value = message
    }

    // --- Phase 6 Theme & Window Controls ---

    fun cycleThemeMode() {
        val next = WindowControlsStateHelper.nextThemeMode(settings.value.themeMode)
        updateSettings { it.copy(themeMode = next) }
        _toastMessage.value = "Theme: ${next.label}"
    }

    fun setThemeMode(mode: AppThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun setWebsiteDarkMode(mode: WebsiteDarkMode) = updateSettings { it.copy(websiteDarkMode = mode) }

    fun toggleFullscreen() {
        _windowControls.value = windowHelper.toggleFullscreen(_windowControls.value)
    }

    fun exitFullscreen() {
        _windowControls.value = windowHelper.exitFullscreen(_windowControls.value)
    }

    fun setShowExitFullscreenChip(show: Boolean) {
        _windowControls.value = _windowControls.value.copy(showExitFullscreenChip = show)
    }

    fun toggleCompactLayout() {
        val updated = windowHelper.toggleCompactLayout(_windowControls.value)
        _windowControls.value = updated
        updateSettings { it.copy(isCompactWindowLayout = updated.isCompactLayout) }
        _isWindowMaximized.value = !updated.isCompactLayout
    }

    fun onSystemWindowMetricsChanged(widthDp: Int, inPip: Boolean) {
        _windowControls.value = windowHelper.onSystemWindowWidthChanged(
            current = _windowControls.value,
            widthDp = widthDp,
            inPictureInPicture = inPip
        )
    }

    fun requestFocusAddressBar() {
        _addressFocusTick.value += 1
    }

    fun openModal(modal: BrowserModal) {
        _showSuggestions.value = false
        _activeModal.value = modal
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // --- Advanced HUD & UI Builder Actions ---

    fun updateHudWorkspace(
        recordHistory: Boolean = true,
        transform: (HudWorkspaceState) -> HudWorkspaceState
    ) {
        val current = _hudWorkspace.value
        val next = transform(current)
        if (next == current) return
        if (recordHistory) {
            hudHistory.pushSnapshot(current)
            syncUndoRedoFlags()
        }
        _hudWorkspace.value = next
        viewModelScope.launch { repository.updateHudWorkspace(next) }
    }

    fun undoHudChange() {
        val prev = hudHistory.undo(_hudWorkspace.value) ?: return
        _hudWorkspace.value = prev
        syncUndoRedoFlags()
        viewModelScope.launch { repository.updateHudWorkspace(prev) }
    }

    fun redoHudChange() {
        val next = hudHistory.redo(_hudWorkspace.value) ?: return
        _hudWorkspace.value = next
        syncUndoRedoFlags()
        viewModelScope.launch { repository.updateHudWorkspace(next) }
    }

    fun applyHudPreset(preset: HudPresetType) {
        updateHudWorkspace { cur ->
            val fresh = HudPresetFactory.createPresetWorkspace(preset)
            fresh.copy(
                activeModeOverride = cur.activeModeOverride,
                savedLayouts = cur.savedLayouts,
                themeVariables = cur.themeVariables,
                isLiveVisualEditMode = cur.isLiveVisualEditMode,
                selectedEditTarget = cur.selectedEditTarget
            )
        }
        _toastMessage.value = "Applied ${preset.label} layout preset"
    }

    fun resetActiveHudProfileToDefault() {
        val isDesktopTarget = resolveEffectiveHudDesktop()
        updateHudWorkspace { cur ->
            val std = HudPresetFactory.createPresetProfile(HudPresetType.STANDARD, isDesktopTarget)
            if (isDesktopTarget) cur.copy(desktopProfile = std) else cur.copy(mobileProfile = std)
        }
        _toastMessage.value = "Layout profile reset to Standard"
    }

    fun setHudProfileMode(mode: HudProfileMode) {
        updateHudWorkspace(recordHistory = false) { it.copy(activeModeOverride = mode) }
    }

    fun setLiveVisualEditMode(enabled: Boolean, selectedTarget: HudTargetId? = null) {
        _hudWorkspace.value = _hudWorkspace.value.copy(
            isLiveVisualEditMode = enabled,
            selectedEditTarget = if (enabled) selectedTarget else null
        )
        if (enabled) {
            _activeModal.value = BrowserModal.NONE
        }
    }

    fun selectHudEditTarget(target: HudTargetId?) {
        _hudWorkspace.value = _hudWorkspace.value.copy(selectedEditTarget = target)
    }

    fun saveCurrentHudLayout(name: String) {
        val trimmed = name.trim().ifBlank { "Custom Layout ${System.currentTimeMillis() % 1000}" }
        updateHudWorkspace(recordHistory = false) { cur ->
            val item = SavedCustomLayout(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                createdAtMs = System.currentTimeMillis(),
                mobileProfile = cur.mobileProfile,
                desktopProfile = cur.desktopProfile,
                themeVariables = cur.themeVariables
            )
            cur.copy(savedLayouts = listOf(item) + cur.savedLayouts.take(19))
        }
        _toastMessage.value = "Saved layout \"$trimmed\""
    }

    fun loadSavedHudLayout(id: String) {
        val match = _hudWorkspace.value.savedLayouts.firstOrNull { it.id == id } ?: return
        updateHudWorkspace { cur ->
            cur.copy(
                selectedPreset = HudPresetType.CUSTOM,
                mobileProfile = match.mobileProfile,
                desktopProfile = match.desktopProfile,
                themeVariables = match.themeVariables.ifEmpty { cur.themeVariables }
            )
        }
        _toastMessage.value = "Loaded \"${match.name}\""
    }

    fun deleteSavedHudLayout(id: String) {
        updateHudWorkspace(recordHistory = false) { cur ->
            cur.copy(savedLayouts = cur.savedLayouts.filterNot { it.id == id })
        }
    }

    fun updatePopupConfig(popupId: HudPopupId, isDesktopTarget: Boolean, config: PopupHudConfig) {
        val clamped = config.clamped()
        updateHudWorkspace { cur ->
            if (isDesktopTarget) {
                cur.copy(
                    selectedPreset = HudPresetType.CUSTOM,
                    desktopProfile = cur.desktopProfile.copy(
                        popups = cur.desktopProfile.popups + (popupId to clamped)
                    )
                )
            } else {
                cur.copy(
                    selectedPreset = HudPresetType.CUSTOM,
                    mobileProfile = cur.mobileProfile.copy(
                        popups = cur.mobileProfile.popups + (popupId to clamped)
                    )
                )
            }
        }
    }

    fun restorePopupDefault(popupId: HudPopupId, isDesktopTarget: Boolean) {
        val defaults = HudPresetFactory.defaultPopups(isDesktopTarget, HudPresetType.STANDARD)
        val defaultPopup = defaults[popupId] ?: PopupHudConfig(id = popupId)
        updatePopupConfig(popupId, isDesktopTarget, defaultPopup)
        _toastMessage.value = "Restored default style for ${popupId.label}"
    }

    fun openPopupVisualEditor(popupId: HudPopupId = HudPopupId.MAIN_MENU) {
        _hudWorkspace.value = _hudWorkspace.value.copy(livePopupEditId = popupId)
        openModal(BrowserModal.POPUP_EDITOR)
    }

    fun applyHudCode(rawCode: String, isDesktopTarget: Boolean): HudCodeApplyResult {
        val result = HudCodeEngine.applyCodeToWorkspace(
            rawCode = rawCode,
            currentWorkspace = _hudWorkspace.value,
            isDesktopTarget = isDesktopTarget
        )
        if (result.success && result.workspace != null) {
            updateHudWorkspace { result.workspace }
            _toastMessage.value = "Custom HUD design applied"
        }
        return result
    }

    fun exportHudConfigJson(): String = HudCodeEngine.exportWorkspaceToJson(_hudWorkspace.value, pretty = true)

    fun importHudConfigJson(rawJson: String) {
        val res = applyHudCode(rawJson, isDesktopTarget = resolveEffectiveHudDesktop())
        if (!res.success) {
            _toastMessage.value = res.errors.firstOrNull()?.message ?: "Invalid HUD configuration JSON"
        } else {
            _toastMessage.value = "HUD configuration imported"
        }
    }

    private fun resolveEffectiveHudDesktop(): Boolean = when (_hudWorkspace.value.activeModeOverride) {
        HudProfileMode.MOBILE -> false
        HudProfileMode.DESKTOP -> true
        HudProfileMode.AUTO -> !_windowControls.value.shouldUseCompactChrome
    }

    private fun syncUndoRedoFlags() {
        _canHudUndo.value = hudHistory.canUndo
        _canHudRedo.value = hudHistory.canRedo
    }

    fun onTrimMemory() {
        webViewPool.trimMemory(activeTabId.value)
    }

    fun warmUpWebView() {
        webViewPool.warmUpWebViewAsync()
    }

    fun dismissUnresponsiveWarning(tabId: String) {
        tabManager.updateTab(tabId) {
            RendererRecoveryStateHelper.onRendererResponsiveChanged(it, false)
        }
    }

    fun reloadRecoveredTab(tabId: String) {
        val target = tabs.value.firstOrNull { it.id == tabId } ?: return
        webViewPool.evictTabForRecovery(tabId)
        if (target.url == BrowserConstants.HOME_URL || target.url.isBlank()) {
            cancelLoadTimeout(tabId)
            tabManager.updateTab(tabId) {
                RendererRecoveryStateHelper.onPageFinishedSuccessfully(it)
            }
            return
        }
        webViewPool.registerPendingNavigationUrl(tabId, target.url)
        tabManager.updateTab(tabId) {
            RendererRecoveryStateHelper.clearForManualReload(it)
        }
        startLoadTimeout(tabId, target.url)
    }

    fun enableCompatibilityRenderingAndReload(tabId: String?) {
        val next = settings.value.copy(webViewSoftwareRendering = true)
        viewModelScope.launch {
            repository.updateSettings(next)
            _toastMessage.value = getApplication<Application>().getString(R.string.settings_webview_compat_title) + " enabled"
            if (tabId != null) {
                reloadRecoveredTab(tabId)
            }
        }
    }

    // --- App Lock & Incognito Lock ---

    fun unlockAppWithBiometric() {
        val dispatcher = onRequestBiometricUnlock ?: run {
            _isAppLocked.value = false
            return
        }
        dispatcher(
            "Unlock AKASH Desktop Browser",
            "Authenticate with biometric or device screen lock"
        ) { success ->
            if (success) {
                _isAppLocked.value = false
                _requiresIncognitoUnlock.value = false
            }
        }
    }

    fun unlockIncognitoWithBiometric() {
        val dispatcher = onRequestBiometricUnlock ?: run {
            _requiresIncognitoUnlock.value = false
            return
        }
        dispatcher(
            "Unlock Incognito Tabs",
            "Authenticate to view private Incognito tabs"
        ) { success ->
            if (success) {
                _requiresIncognitoUnlock.value = false
            } else {
                // Switch back to first standard tab if user cancels incognito unlock
                val normalTab = tabs.value.firstOrNull { !it.isIncognito }
                if (normalTab != null) {
                    selectTab(normalTab.id)
                    _requiresIncognitoUnlock.value = false
                }
            }
        }
    }

    fun onActivityPaused() {
        isActivityForeground = false
        lastBackgroundedAtMs = System.currentTimeMillis()
        webViewPool.onPause()
    }

    fun onActivityResumed() {
        isActivityForeground = true
        webViewPool.onResume()

        val curSettings = settings.value
        if (lastBackgroundedAtMs > 0L) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundedAtMs
            if (curSettings.appLockEnabled && elapsedMs >= curSettings.appLockTimeoutSeconds * 1000L) {
                _isAppLocked.value = true
            } else if (curSettings.incognitoLockEnabled && activeTab.value?.isIncognito == true) {
                _requiresIncognitoUnlock.value = true
            }
        }

        val current = activeTab.value
        if (current != null &&
            current.pendingRendererRecovery &&
            current.consecutiveRendererCrashes < RendererRecoveryStateHelper.MAX_CONSECUTIVE_AUTO_CRASHES
        ) {
            reloadRecoveredTab(current.id)
        }
    }

    private fun startLoadTimeout(tabId: String, targetUrl: String) {
        cancelLoadTimeout(tabId)
        loadTimeoutJobs[tabId] = viewModelScope.launch {
            delay(25_000L)
            val current = tabs.value.firstOrNull { it.id == tabId } ?: return@launch
            if (current.isLoading &&
                !current.hasCommittedContent &&
                current.errorMessage == null &&
                current.sslErrorMessage == null &&
                current.httpsUpgradeFailedUrl == null &&
                current.safeBrowsingWarningUrl == null &&
                current.rendererTerminatedMessage == null &&
                current.url != BrowserConstants.HOME_URL
            ) {
                webViewPool.findWebView(tabId)?.stopLoading()
                tabManager.updateTab(tabId) {
                    it.copy(
                        isLoading = false,
                        progress = 0,
                        hasCommittedContent = false,
                        networkErrorKind = NetworkErrorKind.TIMED_OUT,
                        networkErrorCode = -8,
                        failingUrl = targetUrl,
                        errorMessage = WebErrorClassifier.friendlyMessage(
                            NetworkErrorKind.TIMED_OUT,
                            "ERR_TIMED_OUT"
                        )
                    )
                }
            }
        }
    }

    private fun cancelLoadTimeout(tabId: String) {
        loadTimeoutJobs.remove(tabId)?.cancel()
    }

    private fun syncAddressToActiveTab() {
        val current = activeTab.value
        _addressInput.value = when {
            current == null || current.url == BrowserConstants.HOME_URL -> ""
            else -> current.url
        }
    }

    private suspend fun persistSession() {
        repository.saveTabSession(tabs.value, activeTabId.value)
    }

    override fun onCleared() {
        activePermissionHandles.toList().forEach { it.deny(false) }
        activePermissionHandles.clear()
        permissionPromptQueue.clear()
        _pendingSitePermissionPrompt.value = null
        loadTimeoutJobs.values.forEach { it.cancel() }
        loadTimeoutJobs.clear()
        webViewPool.destroyAll()
        super.onCleared()
    }

    companion object {
        fun shouldUseSecureWindow(
            isAppLocked: Boolean,
            requiresIncognitoUnlock: Boolean,
            activeTabIsIncognito: Boolean
        ): Boolean = isAppLocked || requiresIncognitoUnlock || activeTabIsIncognito
    }
}
