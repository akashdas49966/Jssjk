package com.akash.desktopbrowser.viewmodel

import android.Manifest
import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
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
import com.akash.desktopbrowser.data.BrowserRepository
import com.akash.desktopbrowser.data.CustomSearchValidation
import com.akash.desktopbrowser.data.FilterListEntity
import com.akash.desktopbrowser.data.SiteControlEntity
import com.akash.desktopbrowser.data.SitePermissionEntity
import com.akash.desktopbrowser.engine.BrowserWebViewPool
import com.akash.desktopbrowser.engine.WebEngineCallbacks
import com.akash.desktopbrowser.engine.WebErrorClassifier
import com.akash.desktopbrowser.manager.BookmarkManager
import com.akash.desktopbrowser.manager.BrowserDownloadManager
import com.akash.desktopbrowser.manager.BrowserTabManager
import com.akash.desktopbrowser.manager.HistoryManager
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.model.HistoryClearRange
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.NetworkErrorKind
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.model.WebsiteDarkMode
import com.akash.desktopbrowser.navigation.NavigationController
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
    SITE_PERMISSIONS
}

data class ExternalSchemePrompt(
    val tabId: String,
    val scheme: String,
    val url: String
)

data class SitePermissionPrompt(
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

    val siteControls: StateFlow<List<SiteControlEntity>> =
        repository.siteControlsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sitePermissions: StateFlow<List<SitePermissionEntity>> =
        repository.sitePermissionsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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

    private val _pendingRiskyDownload = MutableStateFlow<RiskyDownloadPrompt?>(null)
    val pendingRiskyDownload: StateFlow<RiskyDownloadPrompt?> = _pendingRiskyDownload.asStateFlow()

    private val _pendingApkInstall = MutableStateFlow<DownloadItem?>(null)
    val pendingApkInstall: StateFlow<DownloadItem?> = _pendingApkInstall.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _requiresIncognitoUnlock = MutableStateFlow(false)
    val requiresIncognitoUnlock: StateFlow<Boolean> = _requiresIncognitoUnlock.asStateFlow()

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
            _favicons.value = _favicons.value + (tabId to favicon)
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
            viewModelScope.launch {
                val decisions = permissions.map { perm ->
                    perm to repository.getSitePermission(originHost, perm)
                }
                if (decisions.any { it.second?.granted == false }) {
                    request.deny()
                    return@launch
                }
                if (decisions.all { it.second?.granted == true }) {
                    val androidPerms = mapSitePermsToAndroidPerms(permissions)
                    val dispatcher = onRequestAndroidPermissions
                    if (androidPerms.isNotEmpty() && dispatcher != null) {
                        dispatcher(androidPerms) { granted ->
                            if (granted) request.grant(request.resources) else request.deny()
                        }
                    } else {
                        request.grant(request.resources)
                    }
                    return@launch
                }
                _pendingSitePermissionPrompt.value = SitePermissionPrompt(
                    tabId = tabId,
                    host = originHost,
                    origin = request.origin?.toString(),
                    permissions = permissions,
                    isGeolocation = false,
                    webPermissionRequest = request
                )
            }
        }

        override fun onGeolocationPermissionRequest(
            tabId: String,
            origin: String,
            originHost: String,
            callback: GeolocationPermissions.Callback
        ) {
            viewModelScope.launch {
                val stored = repository.getSitePermission(originHost, "LOCATION")
                if (stored?.granted == false) {
                    callback.invoke(origin, false, false)
                    return@launch
                }
                if (stored?.granted == true) {
                    val dispatcher = onRequestAndroidPermissions
                    if (dispatcher != null) {
                        dispatcher(listOf(Manifest.permission.ACCESS_FINE_LOCATION)) { granted ->
                            callback.invoke(origin, granted, true)
                        }
                    } else {
                        callback.invoke(origin, true, true)
                    }
                    return@launch
                }
                _pendingSitePermissionPrompt.value = SitePermissionPrompt(
                    tabId = tabId,
                    host = originHost,
                    origin = origin,
                    permissions = listOf("LOCATION"),
                    isGeolocation = true,
                    geoCallback = callback
                )
            }
        }

        override fun onRendererTerminated(tabId: String, didCrash: Boolean) {
            cancelLoadTimeout(tabId)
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
            val isRisky = SecurityUtils.isRiskyDownloadFile(safeName, mimeType) ||
                contentLength >= 50L * 1024L * 1024L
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
                        sourceHost = sourceHost.ifBlank { SecurityUtils.extractHost(url) },
                        isIncognito = isIncognito
                    )
                }
            } else {
                startEnqueuedDownload(url, safeName, userAgent, mimeType, isIncognito)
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
            combine(settings, siteControls, activeTab) { current, controls, tab ->
                Triple(current, controls, tab)
            }.collect { (current, controls, tab) ->
                val uiMode = getApplication<Application>().resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK
                val isSystemDark = uiMode == Configuration.UI_MODE_NIGHT_YES
                val isAppDark = WindowControlsStateHelper.isEffectiveDarkTheme(
                    settings = current,
                    isSystemDark = isSystemDark,
                    isIncognito = tab?.isIncognito == true
                )
                val darkMap = controls.associate { it.host.lowercase() to it.darkModeOverride }
                val insecureMap = controls.associate { it.host.lowercase() to it.allowInsecureContent }
                webViewPool.updateGlobalSettings(current, isAppDark, darkMap, insecureMap)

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
        syncAddressToActiveTab()
        viewModelScope.launch { persistSession() }
    }

    fun closeTab(tabId: String) {
        cancelLoadTimeout(tabId)
        val currentSettings = settings.value
        val (closing, remainingIncognito) = tabManager.closeTab(
            tabId = tabId,
            desktopDefault = currentSettings.desktopModeDefault,
            zoomPercent = currentSettings.defaultZoomPercent
        )
        if (closing != null) {
            webViewPool.destroyTab(closing.id, closing.isIncognito, remainingIncognito)
            _favicons.value = _favicons.value - closing.id
        }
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
                webViewPool.destroyTab(closing.id, closing.isIncognito, remainingIncognito)
                _favicons.value = _favicons.value - closing.id
            }
        }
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
                    startLoadTimeout(tab.id, finalUrl)
                    webViewPool.findWebView(tab.id)?.let { wv ->
                        webViewPool.loadTabUrl(wv, tab.id, url)
                    }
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
        viewModelScope.launch {
            val res = downloadManager.enqueueDownload(url, fileName, userAgent, mimeType, isIncognito)
            res.onSuccess {
                _toastMessage.value = "Downloading ${it.fileName}"
                _activeModal.value = BrowserModal.DOWNLOADS
            }.onFailure { err ->
                _toastMessage.value = "Download failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun confirmRiskyDownload() {
        val pending = _pendingRiskyDownload.value ?: return
        _pendingRiskyDownload.value = null
        startEnqueuedDownload(
            url = pending.url,
            fileName = pending.fileName,
            userAgent = pending.userAgent,
            mimeType = pending.mimeType,
            isIncognito = pending.isIncognito
        )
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

    fun openSystemDownloads() {
        if (!downloadManager.openSystemDownloadsApp()) {
            _toastMessage.value = "Downloads app unavailable"
        }
    }

    fun cancelDownload(item: DownloadItem) {
        viewModelScope.launch { downloadManager.cancelDownload(item) }
    }

    fun retryDownload(item: DownloadItem) {
        viewModelScope.launch { downloadManager.retryDownload(item) }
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

    fun resolveSitePermissionPrompt(allow: Boolean, rememberDecision: Boolean) {
        val prompt = _pendingSitePermissionPrompt.value ?: return
        _pendingSitePermissionPrompt.value = null

        if (!allow) {
            if (rememberDecision) {
                viewModelScope.launch {
                    prompt.permissions.forEach { perm ->
                        repository.setSitePermission(prompt.host, perm, granted = false)
                    }
                }
            }
            if (prompt.isGeolocation) {
                prompt.geoCallback?.invoke(prompt.origin.orEmpty(), false, rememberDecision)
            } else {
                prompt.webPermissionRequest?.deny()
            }
            return
        }

        val androidPerms = mapSitePermsToAndroidPerms(prompt.permissions)
        val finishAllow: (Boolean) -> Unit = { sysGranted ->
            if (sysGranted) {
                if (rememberDecision) {
                    viewModelScope.launch {
                        prompt.permissions.forEach { perm ->
                            repository.setSitePermission(prompt.host, perm, granted = true)
                        }
                    }
                }
                if (prompt.isGeolocation) {
                    prompt.geoCallback?.invoke(prompt.origin.orEmpty(), true, rememberDecision)
                } else {
                    prompt.webPermissionRequest?.let { req -> req.grant(req.resources) }
                }
            } else {
                if (prompt.isGeolocation) {
                    prompt.geoCallback?.invoke(prompt.origin.orEmpty(), false, false)
                } else {
                    prompt.webPermissionRequest?.deny()
                }
                _toastMessage.value = "System permission denied by user"
            }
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

    private fun mapSitePermsToAndroidPerms(sitePerms: List<String>): List<String> =
        sitePerms.mapNotNull { perm ->
            when (perm) {
                "CAMERA" -> Manifest.permission.CAMERA
                "MICROPHONE" -> Manifest.permission.RECORD_AUDIO
                "LOCATION" -> Manifest.permission.ACCESS_FINE_LOCATION
                else -> null
            }
        }.distinct()

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val next = transform(settings.value)
        viewModelScope.launch { repository.updateSettings(next) }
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

    fun onTrimMemory() {
        webViewPool.trimMemory()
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
        tabManager.updateTab(tabId) {
            RendererRecoveryStateHelper.clearForManualReload(it)
        }
        startLoadTimeout(tabId, target.url)
        webViewPool.findWebView(tabId)?.let { wv ->
            webViewPool.loadTabUrl(wv, tabId, target.url)
        }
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
        loadTimeoutJobs.values.forEach { it.cancel() }
        loadTimeoutJobs.clear()
        webViewPool.destroyAll()
        super.onCleared()
    }
}
