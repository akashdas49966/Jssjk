package com.akash.desktopbrowser.engine

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.SafeBrowsingResponseCompat
import androidx.webkit.ScriptHandler
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewRenderProcess
import androidx.webkit.WebViewRenderProcessClient
import com.akash.desktopbrowser.adblock.AdBlockManager
import com.akash.desktopbrowser.data.UserscriptParser
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.LinkContextTarget
import com.akash.desktopbrowser.model.NetworkErrorKind
import com.akash.desktopbrowser.model.SitePermissionPolicy
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.model.WebsiteDarkMode
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.security.UrlNavigationPolicy
import com.akash.desktopbrowser.viewmodel.SitePermissionLifecycleHelper
import com.example.BuildConfig
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

interface WebEngineCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageCommitVisible(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleChanged(tabId: String, title: String)
    fun onFaviconReceived(tabId: String, favicon: Bitmap)
    fun onNavStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onNetworkError(
        tabId: String,
        kind: NetworkErrorKind,
        errorCode: Int?,
        failingUrl: String,
        message: String
    )
    fun onSslError(tabId: String, message: String, failingUrl: String)
    fun onHttpsUpgradeFailed(tabId: String, upgradedHttpsUrl: String, originalHttpUrl: String)
    fun onSafeBrowsingHit(tabId: String, url: String, threatLabel: String)
    fun onConfirmExternalScheme(tabId: String, scheme: String, url: String)
    fun onNavigationBlocked(tabId: String, reason: String)
    fun onSitePermissionRequest(tabId: String, originHost: String, permissions: List<String>, request: PermissionRequest)
    fun onSitePermissionCanceled(tabId: String, request: PermissionRequest)
    fun onGeolocationPermissionRequest(tabId: String, origin: String, originHost: String, callback: GeolocationPermissions.Callback)
    fun onGeolocationPermissionCanceled(tabId: String)
    fun onWebViewPermissionContextCleared(tabId: String)
    fun onRendererTerminated(tabId: String, didCrash: Boolean)
    fun onRendererResponsiveStateChanged(tabId: String, isUnresponsive: Boolean)
    fun onDownloadRequested(
        url: String,
        userAgent: String,
        fileName: String,
        mimeType: String,
        contentLength: Long,
        sourceHost: String,
        isIncognito: Boolean
    )
    fun onDataUrlDownloadRequested(
        dataUrl: String,
        fileName: String,
        mimeType: String,
        sourceHost: String,
        isIncognito: Boolean
    )
    fun onOpenNewTab(url: String, isIncognito: Boolean)
    fun onPopupBlocked(tabId: String)
    fun onRedirectBlocked(tabId: String, targetUrl: String)
    fun onShowFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: WebChromeClient.FileChooserParams?
    ): Boolean
    fun onEnterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onExitVideoFullscreen()
    fun onFindResults(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int, isDoneCounting: Boolean)
    fun onLinkLongPressed(tabId: String, target: LinkContextTarget)
}

class BrowserWebViewPool(
    private val context: Context,
    private val incognitoManager: IncognitoManager,
    private val adBlockManager: AdBlockManager,
    private val callbacks: WebEngineCallbacks
) {
    private val maxLiveWebViews: Int by lazy { computeRecommendedPoolLimit(context) }
    private val liveViews = LinkedHashMap<String, WebView>(8, 0.75f, true)
    private val savedStates = mutableMapOf<String, Bundle>()
    private val tabMeta = ConcurrentHashMap<String, BrowserTab>()
    private val pageHosts = ConcurrentHashMap<String, String>()
    private val pageStartTimestamps = ConcurrentHashMap<String, Long>()
    private val lastUserTouchTimestamps = ConcurrentHashMap<String, Long>()
    private val lastBrowserNavTimestamps = ConcurrentHashMap<String, Long>()
    private val committedVisualTabs = ConcurrentHashMap.newKeySet<String>()
    private val lastMainFrameErrorTimestamps = ConcurrentHashMap<String, Long>()
    private val currentMainFrameUrls = ConcurrentHashMap<String, String>()
    private val cosmeticDocStartHandlers = mutableMapOf<String, ScriptHandler>()
    private val blobBridgeNonces = ConcurrentHashMap<String, String>()

    @Volatile
    private var activeTabId: String? = null

    @Volatile
    private var lastAppliedGlobalAcceptCookie: Boolean? = null

    // Security state (session-only for SSL bypass or temporary HTTP fallback)
    private val sessionAllowedHttpHosts = ConcurrentHashMap.newKeySet<String>()
    private val pendingHttpsUpgrades = ConcurrentHashMap<String, Pair<String, String>>() // tabId -> (httpsUrl, httpUrl)
    private val pendingInitialHttpUrls = ConcurrentHashMap<String, String>() // tabId -> raw pre-upgrade URL
    private val sessionSslAllowedTabHosts = ConcurrentHashMap.newKeySet<String>() // "$tabId::$host"
    private val pendingSslHandlers = ConcurrentHashMap<String, Pair<SslErrorHandler, String>>()
    private val pendingSafeBrowsingCallbacks = ConcurrentHashMap<String, SafeBrowsingResponseCompat>()
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val savedPagesDir: File by lazy {
        File(context.filesDir, "saved_pages").apply { if (!exists()) mkdirs() }
    }

    private val assetLoader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .addPathHandler("/saved/", WebViewAssetLoader.InternalStoragePathHandler(context, savedPagesDir))
        .build()

    private val cachedMobileUserAgent: String by lazy {
        runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrElse { BrowserConstants.DESKTOP_USER_AGENT }
    }

    @Volatile
    private var currentSettings = BrowserSettings()

    @Volatile
    private var isAppDarkThemeEffective = false

    @Volatile
    private var siteDarkOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteInsecureContentAllowed: Map<String, Boolean> = emptyMap()

    @Volatile
    private var siteJsOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteImageOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteDesktopOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var sitePopupOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteSoundOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteThirdPartyCookieOverrides: Map<String, String> = emptyMap()

    @Volatile
    private var siteLocationAllowedOverrides: Map<String, Boolean> = emptyMap()

    @Volatile
    private var activeUserscripts: List<UserscriptItem> = emptyList()

    @Volatile
    private var startupWarmedUp = false

    init {
        runCatching {
            WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        }
    }

    fun warmUpWebViewAsync() {
        if (startupWarmedUp || ioExecutor.isShutdown) return
        startupWarmedUp = true
        runCatching {
            ioExecutor.execute {
                runCatching {
                    WebViewCompat.getCurrentWebViewPackage(context)
                }
            }
        }
    }

    fun updateGlobalSettings(
        settings: BrowserSettings,
        appDarkEffective: Boolean,
        siteDarkMap: Map<String, String>,
        siteInsecureMap: Map<String, Boolean> = emptyMap(),
        siteJsMap: Map<String, String> = emptyMap(),
        siteImagesMap: Map<String, String> = emptyMap(),
        siteDesktopMap: Map<String, String> = emptyMap(),
        sitePopupMap: Map<String, String> = emptyMap(),
        siteSoundMap: Map<String, String> = emptyMap(),
        siteThirdPartyCookieMap: Map<String, String> = emptyMap(),
        siteLocationAllowedMap: Map<String, Boolean> = emptyMap(),
        userscripts: List<UserscriptItem> = activeUserscripts
    ) {
        currentSettings = settings
        isAppDarkThemeEffective = appDarkEffective
        siteDarkOverrides = siteDarkMap
        siteInsecureContentAllowed = siteInsecureMap
        siteJsOverrides = siteJsMap
        siteImageOverrides = siteImagesMap
        siteDesktopOverrides = siteDesktopMap
        sitePopupOverrides = sitePopupMap
        siteSoundOverrides = siteSoundMap
        siteThirdPartyCookieOverrides = siteThirdPartyCookieMap
        siteLocationAllowedOverrides = siteLocationAllowedMap
        activeUserscripts = userscripts
        liveViews.forEach { (tabId, webView) ->
            tabMeta[tabId]?.let { tab ->
                applySettings(webView, tab, settings)
            }
        }
    }

    fun registerPendingNavigationUrl(tabId: String, rawUrl: String) {
        if (rawUrl.isNotBlank() && rawUrl != BrowserConstants.HOME_URL) {
            pendingInitialHttpUrls[tabId] = rawUrl
        } else {
            pendingInitialHttpUrls.remove(tabId)
        }
    }

    fun findWebView(tabId: String): WebView? = liveViews[tabId]

    fun wrapAsEngine(tab: BrowserTab): BrowserEngine? {
        val wv = liveViews[tab.id] ?: return null
        return WebViewBrowserEngine(wv, currentSettings, tab, ::applySettings)
    }

    fun evaluateInTab(tabId: String, script: String, onResult: ((String?) -> Unit)? = null) {
        liveViews[tabId]?.evaluateJavascript(script) { value -> onResult?.invoke(value) }
    }

    fun markUserInitiatedNavigation(tabId: String) {
        lastBrowserNavTimestamps[tabId] = System.currentTimeMillis()
        lastMainFrameErrorTimestamps.remove(tabId)
        committedVisualTabs.remove(tabId)
    }

    fun getOrCreateWebView(tab: BrowserTab, settings: BrowserSettings): WebView {
        currentSettings = settings
        tabMeta[tab.id] = tab
        activeTabId = tab.id

        liveViews[tab.id]?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            applySettings(existing, tab, settings)
            setActiveTab(tab.id)
            return existing
        }

        evictOldestIfNeeded(protectTabId = tab.id)

        val webView = createConfiguredWebView(tab, settings)
        liveViews[tab.id] = webView

        val saved = savedStates.remove(tab.id)
        val pendingInitial = pendingInitialHttpUrls.remove(tab.id)
        val restored = if (saved != null) {
            runCatching { webView.restoreState(saved) }.getOrNull()
        } else {
            null
        }
        if (restored == null) {
            val targetUrl = pendingInitial ?: tab.url
            if (targetUrl != BrowserConstants.HOME_URL && targetUrl.isNotBlank()) {
                loadTabUrl(webView, tab.id, targetUrl)
            }
        }
        setActiveTab(tab.id)
        return webView
    }

    fun setActiveTab(tabId: String) {
        activeTabId = tabId
        liveViews.forEach { (id, wv) ->
            runCatching {
                if (id == tabId) wv.onResume() else wv.onPause()
            }
        }
    }

    fun loadTabUrl(webView: WebView, tabId: String, rawUrl: String) {
        clearPendingSecurityHandlers(tabId)
        markUserInitiatedNavigation(tabId)

        val policy = SecurityUtils.evaluateNavigationUrl(
            rawUrl = rawUrl,
            httpsOnlyModeEnabled = currentSettings.httpsOnlyModeEnabled,
            sessionAllowedHttpHosts = sessionAllowedHttpHosts,
            isAppAssetHost = true
        )
        when (policy) {
            is UrlNavigationPolicy.Block -> {
                callbacks.onNavigationBlocked(tabId, policy.reason)
            }
            is UrlNavigationPolicy.ConfirmExternalScheme -> {
                callbacks.onConfirmExternalScheme(tabId, policy.scheme, policy.url)
            }
            is UrlNavigationPolicy.AllowWeb -> {
                val targetUrl = policy.normalizedUrl
                val host = SecurityUtils.extractHost(targetUrl)
                val isLocalHost = host == "localhost" || host == "127.0.0.1" || host == "::1"
                val isInternal = targetUrl == BrowserConstants.HOME_URL ||
                    host == "appassets.androidplatform.net"

                if (!isLocalHost && !isInternal && !NetworkStatusHelper.hasActiveInternetTransport(context)) {
                    callbacks.onNetworkError(
                        tabId = tabId,
                        kind = NetworkErrorKind.NO_INTERNET,
                        errorCode = null,
                        failingUrl = targetUrl,
                        message = WebErrorClassifier.friendlyMessage(NetworkErrorKind.NO_INTERNET, null)
                    )
                    return
                }

                if (policy.wasUpgradedToHttps) {
                    pendingHttpsUpgrades[tabId] = targetUrl to rawUrl
                } else {
                    pendingHttpsUpgrades.remove(tabId)
                }
                pageHosts[tabId] = host
                currentMainFrameUrls[tabId] = targetUrl
                updateDocumentStartInjectors(webView, tabId, host, targetUrl)
                val headers = buildPrivacyHeaders()
                if (headers.isNotEmpty()) {
                    webView.loadUrl(targetUrl, headers)
                } else {
                    webView.loadUrl(targetUrl)
                }
            }
        }
    }

    fun allowHttpFallbackForSessionAndLoad(tabId: String, originalHttpUrl: String) {
        val host = SecurityUtils.extractHost(originalHttpUrl)
        if (host.isNotEmpty()) {
            sessionAllowedHttpHosts.add(host)
        }
        pendingHttpsUpgrades.remove(tabId)
        liveViews[tabId]?.let { wv ->
            loadTabUrl(wv, tabId, originalHttpUrl)
        }
    }

    fun proceedPendingSslError(tabId: String) {
        val pair = pendingSslHandlers.remove(tabId) ?: return
        val handler = pair.first
        val host = pair.second
        if (host.isNotEmpty()) {
            sessionSslAllowedTabHosts.add("$tabId::$host")
        }
        runCatching { handler.proceed() }
    }

    fun cancelPendingSslError(tabId: String) {
        val pair = pendingSslHandlers.remove(tabId) ?: return
        runCatching { pair.first.cancel() }
    }

    fun resolveSafeBrowsingHit(tabId: String, proceed: Boolean) {
        val cb = pendingSafeBrowsingCallbacks.remove(tabId) ?: return
        runCatching {
            if (proceed) cb.proceed(true) else cb.backToSafety(true)
        }
    }

    fun launchConfirmedExternalUri(tabId: String, uriString: String) {
        val uri = Uri.parse(uriString)
        val isIncognito = tabMeta[tabId]?.isIncognito ?: false
        handleExternalUri(uri, isIncognito)
    }

    fun evictTabForRecovery(tabId: String) {
        clearPendingSecurityHandlers(tabId)
        cosmeticDocStartHandlers.remove(tabId)?.remove()
        blobBridgeNonces.remove(tabId)
        savedStates.remove(tabId)
        currentMainFrameUrls.remove(tabId)
        committedVisualTabs.remove(tabId)
        lastMainFrameErrorTimestamps.remove(tabId)
        liveViews.remove(tabId)?.let { oldView ->
            disposeWebViewSafely(oldView)
        }
    }

    fun resolveEffectiveWebDarkening(tabHost: String): Boolean {
        val cleanHost = tabHost.lowercase()
        val siteOverride = if (cleanHost.isNotEmpty()) siteDarkOverrides[cleanHost] else null
        return when (siteOverride) {
            "DARK" -> true
            "LIGHT" -> false
            else -> when (currentSettings.websiteDarkMode) {
                WebsiteDarkMode.ON -> true
                WebsiteDarkMode.OFF -> false
                WebsiteDarkMode.AUTO -> isAppDarkThemeEffective
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(webView: WebView, tab: BrowserTab, settings: BrowserSettings) {
        tabMeta[tab.id] = tab
        val targetLayer = if (settings.webViewSoftwareRendering) {
            View.LAYER_TYPE_SOFTWARE
        } else {
            View.LAYER_TYPE_NONE
        }
        if (webView.layerType != targetLayer) {
            webView.setLayerType(targetLayer, null)
        }

        val currentHost = pageHosts[tab.id].orEmpty().ifBlank { SecurityUtils.extractHost(tab.url) }.lowercase()
        val effectiveJs = when (siteJsOverrides[currentHost]) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> settings.javaScriptEnabled
        }
        val effectiveLoadImages = when (siteImageOverrides[currentHost]) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> settings.loadImages
        }
        val effectiveDesktop = when (siteDesktopOverrides[currentHost]) {
            "DESKTOP" -> true
            "MOBILE" -> false
            else -> tab.isDesktopMode
        }
        val effectiveBlockPopups = resolveEffectiveBlockPopups(currentHost)
        val effectiveSoundAllowed = resolveEffectiveSoundAllowed(currentHost)

        val ws = webView.settings
        ws.javaScriptEnabled = effectiveJs
        ws.loadsImagesAutomatically = effectiveLoadImages
        ws.blockNetworkImage = !effectiveLoadImages
        ws.domStorageEnabled = true
        ws.databaseEnabled = true

        // Disable local file & content access for web pages (use WebViewAssetLoader for app assets)
        ws.allowFileAccess = false
        ws.allowContentAccess = false
        ws.allowFileAccessFromFileURLs = false
        ws.allowUniversalAccessFromFileURLs = false

        // Keep wide viewport enabled so responsive mobile <meta name="viewport"> sites & desktop pages scale cleanly
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = effectiveDesktop
        ws.setSupportZoom(true)
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.defaultFontSize = settings.fontSizeSp.coerceIn(12, 24)
        ws.textZoom = tab.zoomPercent.coerceIn(50, 200)
        ws.mediaPlaybackRequiresUserGesture = !effectiveSoundAllowed
        ws.javaScriptCanOpenWindowsAutomatically = !effectiveBlockPopups
        ws.setSupportMultipleWindows(true)
        ws.setGeolocationEnabled(
            SitePermissionLifecycleHelper.resolveGeolocationEnabled(
                siteGrantedOverride = if (currentHost.isNotEmpty()) siteLocationAllowedOverrides[currentHost] else null,
                globalPolicy = settings.locationPermissionPolicy
            )
        )

        // Never allow mixed content by default; per-site explicit override enables compatibility mode
        val allowMixed = currentHost.isNotEmpty() && siteInsecureContentAllowed[currentHost] == true
        ws.mixedContentMode = if (allowMixed) {
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        } else {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        ws.cacheMode = if (tab.isIncognito && !incognitoManager.isMultiProfileSupported) {
            WebSettings.LOAD_NO_CACHE
        } else {
            WebSettings.LOAD_DEFAULT
        }

        val targetUa = if (effectiveDesktop) BrowserConstants.DESKTOP_USER_AGENT else cachedMobileUserAgent
        if (ws.userAgentString != targetUa) {
            ws.userAgentString = targetUa
        }

        val effectiveThirdPartyCookies = SitePermissionLifecycleHelper.resolveThirdPartyCookiesEnabled(
            cookiesEnabledGlobally = settings.cookiesEnabled,
            thirdPartyCookiesEnabledGlobally = settings.thirdPartyCookiesEnabled,
            siteOverride = if (currentHost.isNotEmpty()) siteThirdPartyCookieOverrides[currentHost] else null,
            isIncognito = tab.isIncognito
        )
        runCatching {
            val cookieManager = CookieManager.getInstance()
            if (lastAppliedGlobalAcceptCookie != settings.cookiesEnabled) {
                cookieManager.setAcceptCookie(settings.cookiesEnabled)
                lastAppliedGlobalAcceptCookie = settings.cookiesEnabled
            }
            cookieManager.setAcceptThirdPartyCookies(webView, effectiveThirdPartyCookies)
        }

        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
                WebSettingsCompat.setSafeBrowsingEnabled(ws, settings.safeBrowsingEnabled)
            }

            val allowDark = resolveEffectiveWebDarkening(currentHost)
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(ws, allowDark)
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(
                    ws,
                    if (allowDark) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                )
                if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
                    WebSettingsCompat.setForceDarkStrategy(
                        ws,
                        WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
                    )
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createConfiguredWebView(tab: BrowserTab, settings: BrowserSettings): WebView {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Prevent opaque white flash before first paint or in Dark/AMOLED themes
            setBackgroundColor(Color.TRANSPARENT)
            isFocusable = true
            isFocusableInTouchMode = true
            isHorizontalScrollBarEnabled = true
            isVerticalScrollBarEnabled = true
        }

        webView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_UP) {
                lastUserTouchTimestamps[tab.id] = System.currentTimeMillis()
            }
            false
        }

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            callbacks.onFindResults(tab.id, activeMatchOrdinal, numberOfMatches, isDoneCounting)
        }

        webView.setOnLongClickListener { v ->
            val wv = v as? WebView ?: return@setOnLongClickListener false
            val hit = wv.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val linkUrl = hit.extra
                    if (!linkUrl.isNullOrBlank()) {
                        callbacks.onLinkLongPressed(
                            tab.id,
                            LinkContextTarget(linkUrl = linkUrl, imageUrl = null)
                        )
                        return@setOnLongClickListener true
                    }
                }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val handler = android.os.Handler(android.os.Looper.getMainLooper()) { msg ->
                        val href = msg.data.getString("url")
                        val src = msg.data.getString("src") ?: hit.extra
                        if (!href.isNullOrBlank() || !src.isNullOrBlank()) {
                            callbacks.onLinkLongPressed(
                                tab.id,
                                LinkContextTarget(linkUrl = href, imageUrl = src)
                            )
                        }
                        true
                    }
                    wv.requestFocusNodeHref(handler.obtainMessage())
                    return@setOnLongClickListener true
                }
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val imgUrl = hit.extra
                    if (!imgUrl.isNullOrBlank()) {
                        callbacks.onLinkLongPressed(
                            tab.id,
                            LinkContextTarget(linkUrl = null, imageUrl = imgUrl)
                        )
                        return@setOnLongClickListener true
                    }
                }
            }
            false
        }

        if (tab.isIncognito) {
            runCatching { incognitoManager.configureWebViewProfile(webView) }
        }

        val bridgeNonce = java.util.UUID.randomUUID().toString()
        blobBridgeNonces[tab.id] = bridgeNonce
        webView.addJavascriptInterface(
            BlobDownloadBridge(
                expectedNonce = bridgeNonce,
                onDecodedDataUrl = { dataUrl, fileName, mimeType ->
                    webView.post {
                        val isIncog = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
                        val host = pageHosts[tab.id].orEmpty()
                        callbacks.onDataUrlDownloadRequested(
                            dataUrl = dataUrl,
                            fileName = fileName,
                            mimeType = mimeType,
                            sourceHost = host,
                            isIncognito = isIncog
                        )
                    }
                },
                onError = { msg ->
                    webView.post { callbacks.onNavigationBlocked(tab.id, msg) }
                }
            ),
            BLOB_BRIDGE_NAME
        )

        applySettings(webView, tab, settings)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_VIEW_RENDERER_CLIENT_BASIC_USAGE)) {
            runCatching {
                WebViewCompat.setWebViewRenderProcessClient(
                    webView,
                    object : WebViewRenderProcessClient() {
                        override fun onRenderProcessUnresponsive(
                            view: WebView,
                            renderer: WebViewRenderProcess?
                        ) {
                            callbacks.onRendererResponsiveStateChanged(tab.id, true)
                        }

                        override fun onRenderProcessResponsive(
                            view: WebView,
                            renderer: WebViewRenderProcess?
                        ) {
                            callbacks.onRendererResponsiveStateChanged(tab.id, false)
                        }
                    }
                )
            }
        }

        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                if (request.url.host.equals("appassets.androidplatform.net", ignoreCase = true)) {
                    return assetLoader.shouldInterceptRequest(request.url)
                }
                val liveTab = tabMeta[tab.id] ?: tab
                val pageHost = pageHosts[tab.id].orEmpty()
                val blocked = adBlockManager.shouldInterceptAndBlock(
                    tabId = tab.id,
                    isIncognito = liveTab.isIncognito,
                    adBlockGloballyEnabled = currentSettings.adBlockEnabled,
                    request = request,
                    pageHost = pageHost
                )
                if (blocked != null) return blocked
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val urlStr = uri.toString()

                val policy = SecurityUtils.evaluateNavigationUrl(
                    rawUrl = urlStr,
                    httpsOnlyModeEnabled = currentSettings.httpsOnlyModeEnabled,
                    sessionAllowedHttpHosts = sessionAllowedHttpHosts,
                    isAppAssetHost = true
                )

                when (policy) {
                    is UrlNavigationPolicy.Block -> {
                        if (request.isForMainFrame) {
                            callbacks.onNavigationBlocked(tab.id, policy.reason)
                        }
                        return true
                    }
                    is UrlNavigationPolicy.ConfirmExternalScheme -> {
                        if (request.isForMainFrame) {
                            callbacks.onConfirmExternalScheme(tab.id, policy.scheme, policy.url)
                        }
                        return true
                    }
                    is UrlNavigationPolicy.AllowWeb -> {
                        val isServerRedirect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && request.isRedirect
                        val currentHost = pageHosts[tab.id].orEmpty()
                        val targetHost = SecurityUtils.extractHost(policy.normalizedUrl)
                        val shouldBlockRedirect = RedirectGuardPolicy.shouldBlockCrossOriginRedirect(
                            blockPopupsAndRedirects = resolveEffectiveBlockPopups(currentHost),
                            isForMainFrame = request.isForMainFrame,
                            isServerRedirect = isServerRedirect,
                            hasUserGesture = request.hasGesture(),
                            hasCommittedContent = tab.id in committedVisualTabs,
                            currentHost = currentHost,
                            targetHost = targetHost,
                            nowMs = System.currentTimeMillis(),
                            pageStartMs = pageStartTimestamps[tab.id] ?: 0L,
                            lastUserTouchMs = lastUserTouchTimestamps[tab.id] ?: 0L,
                            lastBrowserNavInitiatedMs = lastBrowserNavTimestamps[tab.id] ?: 0L
                        )
                        if (shouldBlockRedirect) {
                            callbacks.onRedirectBlocked(tab.id, policy.normalizedUrl)
                            return true
                        }

                        if (request.isForMainFrame && policy.wasUpgradedToHttps) {
                            pendingHttpsUpgrades[tab.id] = policy.normalizedUrl to urlStr
                            val headers = buildPrivacyHeaders()
                            if (headers.isNotEmpty()) {
                                view.loadUrl(policy.normalizedUrl, headers)
                            } else {
                                view.loadUrl(policy.normalizedUrl)
                            }
                            return true
                        }
                        return false
                    }
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val host = SecurityUtils.extractHost(url)
                pageHosts[tab.id] = host
                currentMainFrameUrls[tab.id] = url
                pageStartTimestamps[tab.id] = System.currentTimeMillis()
                lastMainFrameErrorTimestamps.remove(tab.id)
                committedVisualTabs.remove(tab.id)
                adBlockManager.resetTabStats(tab.id)

                tabMeta[tab.id]?.let { liveTab -> applySettings(view, liveTab, currentSettings) }
                updateDocumentStartInjectors(view, tab.id, host, url)

                if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled)?.let { js ->
                        view.evaluateJavascript(js, null)
                    }
                }

                injectReferrerPrivacyPolicy(view)
                injectDarkMediaProtectionCss(view, host)
                injectSoundMuteScriptIfNeeded(view, host)
                injectMatchingUserscripts(view, url, "document-start")

                callbacks.onRendererResponsiveStateChanged(tab.id, false)
                callbacks.onPageStarted(tab.id, url)
                callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
                if (favicon != null) {
                    callbacks.onFaviconReceived(tab.id, favicon)
                }
            }

            override fun onPageCommitVisible(view: WebView, url: String) {
                super.onPageCommitVisible(view, url)
                val recentErrorMs = lastMainFrameErrorTimestamps[tab.id] ?: 0L
                val isErrorFallback = (System.currentTimeMillis() - recentErrorMs) < 2500L ||
                    url.startsWith("data:text/html", ignoreCase = true)
                if (!isErrorFallback) {
                    committedVisualTabs.add(tab.id)
                    callbacks.onPageCommitVisible(tab.id, url)
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                pendingHttpsUpgrades.remove(tab.id)

                val recentErrorMs = lastMainFrameErrorTimestamps[tab.id] ?: 0L
                val isPostErrorFinish = (System.currentTimeMillis() - recentErrorMs) < 2500L ||
                    url.startsWith("data:text/html", ignoreCase = true)
                if (isPostErrorFinish) {
                    callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
                    return
                }

                committedVisualTabs.add(tab.id)
                val host = SecurityUtils.extractHost(url)
                pageHosts[tab.id] = host
                currentMainFrameUrls[tab.id] = url

                adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled)?.let { js ->
                    view.evaluateJavascript(js, null)
                }
                injectReferrerPrivacyPolicy(view)
                injectDarkMediaProtectionCss(view, host)
                injectSoundMuteScriptIfNeeded(view, host)
                injectMatchingUserscripts(view, url, "document-end")

                val title = view.title?.takeIf { it.isNotBlank() } ?: url
                callbacks.onRendererResponsiveStateChanged(tab.id, false)
                callbacks.onPageFinished(tab.id, url, title)
                callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail
            ): Boolean {
                val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail.didCrash()
                } else {
                    true
                }
                clearPendingSecurityHandlers(tab.id)
                callbacks.onWebViewPermissionContextCleared(tab.id)
                cosmeticDocStartHandlers.remove(tab.id)?.remove()
                blobBridgeNonces.remove(tab.id)
                savedStates.remove(tab.id)
                currentMainFrameUrls.remove(tab.id)
                committedVisualTabs.remove(tab.id)
                lastMainFrameErrorTimestamps.remove(tab.id)
                liveViews.remove(tab.id)
                disposeWebViewSafely(view)
                callbacks.onRendererTerminated(tab.id, didCrash)
                return true
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceErrorCompat
            ) {
                super.onReceivedError(view, request, error)
                if (!request.isForMainFrame) return

                val failedUrl = request.url.toString()
                if (failedUrl.equals("about:blank", ignoreCase = true)) return

                val upgraded = pendingHttpsUpgrades.remove(tab.id)
                if (upgraded != null &&
                    SecurityUtils.extractHost(upgraded.first) == SecurityUtils.extractHost(failedUrl)
                ) {
                    lastMainFrameErrorTimestamps[tab.id] = System.currentTimeMillis()
                    callbacks.onHttpsUpgradeFailed(tab.id, upgraded.first, upgraded.second)
                    return
                }

                val errorCode = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_CODE)) {
                    error.errorCode
                } else {
                    null
                }
                val rawDesc = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_DESCRIPTION)) {
                    error.description.toString()
                } else {
                    null
                }
                val hasInternet = NetworkStatusHelper.hasActiveInternetTransport(context)
                val validated = NetworkStatusHelper.isNetworkValidated(context)
                val kind = WebErrorClassifier.classify(errorCode, rawDesc, hasInternet, validated)
                val friendlyMsg = WebErrorClassifier.friendlyMessage(kind, rawDesc)

                lastMainFrameErrorTimestamps[tab.id] = System.currentTimeMillis()
                committedVisualTabs.remove(tab.id)
                callbacks.onNetworkError(
                    tabId = tab.id,
                    kind = kind,
                    errorCode = errorCode,
                    failingUrl = failedUrl,
                    message = friendlyMsg
                )
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponseCompat
            ) {
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_RESPONSE_BACK_TO_SAFETY)) {
                    super.onSafeBrowsingHit(view, request, threatType, callback)
                    return
                }
                if (!request.isForMainFrame) {
                    callback.backToSafety(false)
                    return
                }
                pendingSafeBrowsingCallbacks.remove(tab.id)?.let { stale ->
                    runCatching { stale.backToSafety(false) }
                }
                pendingSafeBrowsingCallbacks[tab.id] = callback
                val label = when (threatType) {
                    SAFE_BROWSING_THREAT_MALWARE -> "Malware detected"
                    SAFE_BROWSING_THREAT_PHISHING -> "Phishing / Social engineering detected"
                    SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE -> "Harmful or unwanted software"
                    SAFE_BROWSING_THREAT_BILLING -> "Deceptive billing risk"
                    else -> "Dangerous site warning"
                }
                callbacks.onSafeBrowsingHit(tab.id, request.url.toString(), label)
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                val failingUrl = error.url.orEmpty()
                val failingHost = SecurityUtils.extractHost(failingUrl)

                val upgraded = pendingHttpsUpgrades[tab.id]
                if (upgraded != null && SecurityUtils.extractHost(upgraded.first) == failingHost) {
                    pendingHttpsUpgrades.remove(tab.id)
                    handler.cancel()
                    callbacks.onHttpsUpgradeFailed(tab.id, upgraded.first, upgraded.second)
                    return
                }

                if (failingHost.isNotEmpty() && "${tab.id}::$failingHost" in sessionSslAllowedTabHosts) {
                    handler.proceed()
                    return
                }

                pendingSslHandlers.remove(tab.id)?.first?.let { stale ->
                    runCatching { stale.cancel() }
                }
                pendingSslHandlers[tab.id] = handler to failingHost

                val detail = when (error.primaryError) {
                    SslError.SSL_EXPIRED -> "The security certificate for this website has expired."
                    SslError.SSL_IDMISMATCH -> "The certificate does not match the hostname ($failingHost)."
                    SslError.SSL_UNTRUSTED -> "The certificate authority is not trusted by Android."
                    SslError.SSL_NOTYETVALID -> "The certificate validity period has not started yet."
                    else -> "Invalid or compromised SSL/TLS certificate."
                }
                callbacks.onSslError(
                    tab.id,
                    "Connection to ${failingHost.ifBlank { "this site" }} was stopped.\n$detail",
                    failingUrl
                )
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                callbacks.onProgressChanged(tab.id, newProgress)
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleChanged(tab.id, title)
                }
            }

            override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
                if (icon != null) {
                    callbacks.onFaviconReceived(tab.id, icon)
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val originUri = request.origin
                val scheme = originUri?.scheme?.lowercase().orEmpty()
                val host = originUri?.host?.lowercase().orEmpty()
                if ((scheme != "http" && scheme != "https") || host.isEmpty()) {
                    request.deny()
                    return
                }
                val mapped = buildList {
                    request.resources.forEach { res ->
                        when (res) {
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> add("CAMERA")
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE -> add("MICROPHONE")
                            PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> add("PROTECTED_CONTENT")
                        }
                    }
                }.distinct()
                if (mapped.isEmpty()) {
                    request.deny()
                    return
                }
                callbacks.onSitePermissionRequest(tab.id, host, mapped, request)
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                if (request != null) {
                    callbacks.onSitePermissionCanceled(tab.id, request)
                }
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin.isNullOrBlank() || callback == null) return
                val parsedUri = runCatching { Uri.parse(origin) }.getOrNull()
                val scheme = parsedUri?.scheme?.lowercase().orEmpty()
                val host = SecurityUtils.extractHost(origin).ifBlank {
                    parsedUri?.host?.lowercase().orEmpty()
                }
                if ((scheme != "http" && scheme != "https") || host.isEmpty()) {
                    callback.invoke(origin, false, false)
                    return
                }
                callbacks.onGeolocationPermissionRequest(tab.id, origin, host, callback)
            }

            override fun onGeolocationPermissionsHidePrompt() {
                callbacks.onGeolocationPermissionCanceled(tab.id)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val activeHost = pageHosts[tab.id].orEmpty()
                if (resolveEffectiveBlockPopups(activeHost) && !isUserGesture) {
                    callbacks.onPopupBlocked(tab.id)
                    return false
                }
                val extraUrl = view?.hitTestResult?.extra
                val incognito = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
                if (!extraUrl.isNullOrBlank()) {
                    val policy = SecurityUtils.evaluateNavigationUrl(
                        extraUrl,
                        currentSettings.httpsOnlyModeEnabled,
                        sessionAllowedHttpHosts
                    )
                    if (policy is UrlNavigationPolicy.AllowWeb) {
                        callbacks.onOpenNewTab(policy.normalizedUrl, incognito)
                    } else if (policy is UrlNavigationPolicy.ConfirmExternalScheme) {
                        callbacks.onConfirmExternalScheme(tab.id, policy.scheme, policy.url)
                    }
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val helper = WebView(context).apply {
                    setLayerType(
                        if (currentSettings.webViewSoftwareRendering) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_NONE,
                        null
                    )
                    if (incognito) {
                        runCatching { incognitoManager.configureWebViewProfile(this) }
                    }
                    this.settings.apply {
                        javaScriptEnabled = currentSettings.javaScriptEnabled
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        allowFileAccessFromFileURLs = false
                        allowUniversalAccessFromFileURLs = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        userAgentString = view?.settings?.userAgentString ?: cachedMobileUserAgent
                    }
                }
                var helperDisposed = false
                fun disposeHelperSafely() {
                    if (helperDisposed) return
                    helperDisposed = true
                    helper.post {
                        disposeWebViewSafely(helper)
                    }
                }
                helper.postDelayed({ disposeHelperSafely() }, 8000L)
                helper.webViewClient = object : WebViewClientCompat() {
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        val policy = SecurityUtils.evaluateNavigationUrl(
                            request.url.toString(),
                            currentSettings.httpsOnlyModeEnabled,
                            sessionAllowedHttpHosts
                        )
                        when (policy) {
                            is UrlNavigationPolicy.AllowWeb -> callbacks.onOpenNewTab(policy.normalizedUrl, incognito)
                            is UrlNavigationPolicy.ConfirmExternalScheme ->
                                callbacks.onConfirmExternalScheme(tab.id, policy.scheme, policy.url)
                            is UrlNavigationPolicy.Block ->
                                callbacks.onNavigationBlocked(tab.id, policy.reason)
                        }
                        disposeHelperSafely()
                        return true
                    }

                    override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                        val policy = SecurityUtils.evaluateNavigationUrl(
                            url,
                            currentSettings.httpsOnlyModeEnabled,
                            sessionAllowedHttpHosts
                        )
                        when (policy) {
                            is UrlNavigationPolicy.AllowWeb -> callbacks.onOpenNewTab(policy.normalizedUrl, incognito)
                            is UrlNavigationPolicy.ConfirmExternalScheme ->
                                callbacks.onConfirmExternalScheme(tab.id, policy.scheme, policy.url)
                            is UrlNavigationPolicy.Block ->
                                callbacks.onNavigationBlocked(tab.id, policy.reason)
                        }
                        disposeHelperSafely()
                    }

                    override fun onRenderProcessGone(
                        v: WebView,
                        detail: RenderProcessGoneDetail
                    ): Boolean {
                        disposeHelperSafely()
                        return true
                    }
                }
                transport.webView = helper
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onEnterVideoFullscreen(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onExitVideoFullscreen()
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            val cleanUrl = url.orEmpty().trim()
            val safeMime = mimetype ?: "application/octet-stream"
            val isIncognito = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
            val sourceHost = SecurityUtils.extractHost(cleanUrl).ifBlank { pageHosts[tab.id].orEmpty() }

            if (cleanUrl.startsWith("data:", ignoreCase = true)) {
                val guessedDataName = SecurityUtils.sanitizeFileName(
                    URLUtil.guessFileName("download", contentDisposition, safeMime)
                )
                callbacks.onDataUrlDownloadRequested(
                    dataUrl = cleanUrl,
                    fileName = guessedDataName,
                    mimeType = safeMime,
                    sourceHost = sourceHost,
                    isIncognito = isIncognito
                )
                return@DownloadListener
            }

            if (cleanUrl.startsWith("blob:https://", ignoreCase = true) ||
                cleanUrl.startsWith("blob:http://", ignoreCase = true)
            ) {
                val bridgeNonce = blobBridgeNonces[tab.id]
                if (bridgeNonce.isNullOrBlank() || !webView.settings.javaScriptEnabled) {
                    callbacks.onNavigationBlocked(tab.id, "Enable JavaScript on this site to save blob downloads")
                    return@DownloadListener
                }
                val guessedBlobName = SecurityUtils.sanitizeFileName(
                    URLUtil.guessFileName(
                        cleanUrl.removePrefix("blob:"),
                        contentDisposition,
                        safeMime
                    )
                )
                triggerBlobDownloadBridge(
                    webView = webView,
                    nonce = bridgeNonce,
                    blobUrl = cleanUrl,
                    suggestedFileName = guessedBlobName,
                    suggestedMimeType = safeMime
                )
                return@DownloadListener
            }

            if (!SecurityUtils.isHttpOrHttpsUrl(cleanUrl)) {
                callbacks.onNavigationBlocked(tab.id, "Blocked download from non-web URL scheme")
                return@DownloadListener
            }
            val guessed = SecurityUtils.sanitizeFileName(
                URLUtil.guessFileName(cleanUrl, contentDisposition, safeMime)
            )
            callbacks.onDownloadRequested(
                url = cleanUrl,
                userAgent = userAgent ?: BrowserConstants.DESKTOP_USER_AGENT,
                fileName = guessed,
                mimeType = safeMime,
                contentLength = contentLength,
                sourceHost = sourceHost,
                isIncognito = isIncognito
            )
        })

        return webView
    }

    private fun updateDocumentStartInjectors(
        webView: WebView,
        tabId: String,
        host: String,
        fullUrl: String
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        cosmeticDocStartHandlers.remove(tabId)?.remove()

        val cosmeticJs = adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled).orEmpty()
        val expectedOrigin = SecurityUtils.extractOrigin(fullUrl)
        if (cosmeticJs.isNotBlank() && expectedOrigin.isNotBlank()) {
            runCatching {
                cosmeticDocStartHandlers[tabId] = WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    cosmeticJs,
                    setOf(expectedOrigin)
                )
            }
        }
    }

    private fun injectReferrerPrivacyPolicy(view: WebView) {
        val js = """
            (function() {
              try {
                if (!document.querySelector('meta[name="referrer"]')) {
                  var m = document.createElement('meta');
                  m.name = 'referrer';
                  m.content = 'strict-origin-when-cross-origin';
                  (document.head || document.documentElement).appendChild(m);
                }
              } catch (e) {}
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    private fun injectDarkMediaProtectionCss(webView: WebView, host: String) {
        if (!resolveEffectiveWebDarkening(host)) return
        val js = """
            (function() {
              try {
                var id = 'akash-dark-media-protect';
                if (!document.getElementById(id)) {
                  var s = document.createElement('style');
                  s.id = id;
                  s.textContent = ':root { color-scheme: dark; } img, video, picture, canvas { filter: none !important; }';
                  (document.head || document.documentElement).appendChild(s);
                }
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun resolveEffectiveBlockPopups(host: String): Boolean {
        return when (sitePopupOverrides[host.lowercase()]) {
            "ALLOW" -> false
            "BLOCK" -> true
            else -> currentSettings.blockPopupsAndRedirects
        }
    }

    private fun resolveEffectiveSoundAllowed(host: String): Boolean {
        return when (siteSoundOverrides[host.lowercase()]) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> currentSettings.soundEnabledGlobally
        }
    }

    private fun injectSoundMuteScriptIfNeeded(webView: WebView, host: String) {
        if (!webView.settings.javaScriptEnabled) return
        val muted = !resolveEffectiveSoundAllowed(host)
        val js = if (muted) {
            """
            (function() {
              try {
                window.__akashMuteActive = true;
                var muteAll = function() {
                  if (!window.__akashMuteActive) return;
                  var nodes = document.querySelectorAll('audio,video');
                  for (var i = 0; i < nodes.length; i++) {
                    nodes[i].muted = true;
                    nodes[i].volume = 0;
                  }
                };
                muteAll();
                if (!window.__akashMuteObserver && window.MutationObserver && document.documentElement) {
                  window.__akashMuteObserver = new MutationObserver(muteAll);
                  window.__akashMuteObserver.observe(document.documentElement, { childList: true, subtree: true });
                }
              } catch (e) {}
            })();
            """.trimIndent()
        } else {
            """
            (function() {
              try {
                if (window.__akashMuteActive) {
                  window.__akashMuteActive = false;
                  if (window.__akashMuteObserver) {
                    window.__akashMuteObserver.disconnect();
                    window.__akashMuteObserver = null;
                  }
                  var nodes = document.querySelectorAll('audio,video');
                  for (var i = 0; i < nodes.length; i++) {
                    nodes[i].muted = false;
                    nodes[i].volume = 1;
                  }
                }
              } catch (e) {}
            })();
            """.trimIndent()
        }
        webView.evaluateJavascript(js, null)
    }

    private fun buildPrivacyHeaders(): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        if (currentSettings.sendDntAndGpcHeaders) {
            headers["DNT"] = "1"
            headers["Sec-GPC"] = "1"
        }
        val lang = currentSettings.preferredLanguageCode.trim()
        if (lang.isNotEmpty()) {
            headers["Accept-Language"] = "$lang,en;q=0.8"
        }
        return headers
    }

    private fun clearPendingSecurityHandlers(tabId: String) {
        pendingSslHandlers.remove(tabId)?.first?.let { runCatching { it.cancel() } }
        pendingSafeBrowsingCallbacks.remove(tabId)?.let { runCatching { it.backToSafety(false) } }
        pendingHttpsUpgrades.remove(tabId)
    }

    private fun handleExternalUri(uri: Uri, isIncognito: Boolean): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme !in SecurityUtils.CONFIRMABLE_EXTERNAL_SCHEMES) return true
        return try {
            val intent = if (scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (!fallback.isNullOrBlank() && SecurityUtils.isHttpOrHttpsUrl(fallback)) {
                    callbacks.onOpenNewTab(fallback, isIncognito)
                }
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    private fun evictOldestIfNeeded(protectTabId: String) {
        if (liveViews.size < maxLiveWebViews) return
        val candidateKey = liveViews.keys.firstOrNull { it != protectTabId } ?: return
        clearPendingSecurityHandlers(candidateKey)
        callbacks.onWebViewPermissionContextCleared(candidateKey)
        val oldView = liveViews.remove(candidateKey) ?: return
        cosmeticDocStartHandlers.remove(candidateKey)?.remove()
        blobBridgeNonces.remove(candidateKey)
        committedVisualTabs.remove(candidateKey)
        val bundle = Bundle()
        runCatching { oldView.saveState(bundle) }
        savedStates[candidateKey] = bundle
        disposeWebViewSafely(oldView)
    }

    fun trimMemory(keepTabId: String? = activeTabId) {
        if (liveViews.size <= 1) return
        val protectedKey = keepTabId?.takeIf { liveViews.containsKey(it) } ?: liveViews.keys.lastOrNull()
        val toEvict = liveViews.keys.filter { it != protectedKey }
        toEvict.forEach { key ->
            clearPendingSecurityHandlers(key)
            callbacks.onWebViewPermissionContextCleared(key)
            cosmeticDocStartHandlers.remove(key)?.remove()
            blobBridgeNonces.remove(key)
            committedVisualTabs.remove(key)
            liveViews.remove(key)?.let { oldView ->
                val bundle = Bundle()
                runCatching { oldView.saveState(bundle) }
                savedStates[key] = bundle
                disposeWebViewSafely(oldView)
            }
        }
    }

    fun onPause() {
        liveViews.values.forEach { wv -> runCatching { wv.onPause() } }
    }

    fun onResume() {
        val targetId = activeTabId?.takeIf { liveViews.containsKey(it) } ?: liveViews.keys.lastOrNull()
        liveViews.forEach { (id, wv) ->
            runCatching {
                if (id == targetId) wv.onResume() else wv.onPause()
            }
        }
    }

    fun destroyTab(tabId: String, wasIncognito: Boolean, remainingIncognitoCount: Int) {
        clearPendingSecurityHandlers(tabId)
        pendingInitialHttpUrls.remove(tabId)
        callbacks.onWebViewPermissionContextCleared(tabId)
        savedStates.remove(tabId)
        tabMeta.remove(tabId)
        pageHosts.remove(tabId)
        pageStartTimestamps.remove(tabId)
        lastUserTouchTimestamps.remove(tabId)
        lastBrowserNavTimestamps.remove(tabId)
        lastMainFrameErrorTimestamps.remove(tabId)
        committedVisualTabs.remove(tabId)
        currentMainFrameUrls.remove(tabId)
        cosmeticDocStartHandlers.remove(tabId)?.remove()
        blobBridgeNonces.remove(tabId)
        if (activeTabId == tabId) activeTabId = null
        adBlockManager.clearTab(tabId)

        sessionSslAllowedTabHosts.removeAll { it.startsWith("$tabId::") }

        val closedView = liveViews.remove(tabId)
        closedView?.let { wv ->
            runCatching { wv.stopLoading() }
            if (wasIncognito && !incognitoManager.isMultiProfileSupported) {
                runCatching {
                    wv.clearCache(true)
                    wv.clearFormData()
                    wv.clearHistory()
                }
            }
            disposeWebViewSafely(wv)
        }
        if (wasIncognito) {
            incognitoManager.endIncognitoSessionIfNoTabsLeft(remainingIncognitoCount, closedView)
        }
    }

    fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean, clearSiteData: Boolean) {
        if (clearCookies) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
        }
        if (clearSiteData) {
            runCatching { WebStorage.getInstance().deleteAllData() }
        }
        liveViews.values.forEach { wv ->
            if (clearCache) runCatching { wv.clearCache(true) }
            runCatching { wv.clearFormData() }
        }
    }

    fun clearCookiesForHost(host: String) {
        val clean = host.trim().lowercase()
        if (clean.isBlank()) return
        runCatching {
            val cookieManager = CookieManager.getInstance()
            val candidateOrigins = listOf("https://$clean", "http://$clean")
            val domainVariants = listOf(clean, ".$clean")
            candidateOrigins.forEach { originUrl ->
                val rawHeader = cookieManager.getCookie(originUrl)
                val cookieNames = SitePermissionLifecycleHelper.extractCookieNames(rawHeader)
                cookieNames.forEach { cookieName ->
                    cookieManager.setCookie(
                        originUrl,
                        "$cookieName=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/"
                    )
                    domainVariants.forEach { dom ->
                        cookieManager.setCookie(
                            originUrl,
                            "$cookieName=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=$dom"
                        )
                    }
                }
            }
            cookieManager.flush()
        }
    }

    fun clearSiteDataForHost(host: String) {
        val clean = host.trim().lowercase()
        if (clean.isBlank()) return
        clearCookiesForHost(clean)
        runCatching {
            val storage = WebStorage.getInstance()
            storage.deleteOrigin("https://$clean")
            storage.deleteOrigin("http://$clean")
        }
        runCatching {
            val geo = GeolocationPermissions.getInstance()
            geo.clear("https://$clean")
            geo.clear("http://$clean")
        }
    }

    fun findInPage(tabId: String, query: String) {
        val wv = liveViews[tabId] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            callbacks.onFindResults(tabId, 0, 0, true)
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        liveViews[tabId]?.findNext(forward)
    }

    fun clearFindMatches(tabId: String) {
        liveViews[tabId]?.clearMatches()
    }

    fun extractPageSource(tabId: String, onResult: (String) -> Unit) {
        val wv = liveViews[tabId]
        if (wv == null) {
            onResult("")
            return
        }
        wv.evaluateJavascript(
            "(function(){ return document.documentElement ? document.documentElement.outerHTML : ''; })()"
        ) { raw ->
            val decoded = decodeJsStringResult(raw)
            onResult(decoded)
        }
    }

    fun extractPageMetaInfo(tabId: String, onResult: (charset: String, description: String) -> Unit) {
        val wv = liveViews[tabId]
        if (wv == null) {
            onResult("UTF-8", "")
            return
        }
        val script = """
            (function() {
              try {
                var descEl = document.querySelector('meta[name="description"]');
                return JSON.stringify({
                  charset: document.characterSet || 'UTF-8',
                  desc: descEl ? (descEl.content || '') : ''
                });
              } catch (e) {
                return JSON.stringify({ charset: 'UTF-8', desc: '' });
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(script) { raw ->
            val decodedJson = decodeJsStringResult(raw)
            val parsed = runCatching { JSONObject(decodedJson) }.getOrNull()
            onResult(
                parsed?.optString("charset")?.ifBlank { "UTF-8" } ?: "UTF-8",
                parsed?.optString("desc").orEmpty()
            )
        }
    }

    fun captureOfflineHtmlSnapshot(
        tabId: String,
        sourceUrl: String,
        destFile: File,
        onComplete: (Boolean) -> Unit
    ) {
        val wv = liveViews[tabId]
        if (wv == null) {
            onComplete(false)
            return
        }
        val origin = SecurityUtils.extractOrigin(sourceUrl).ifBlank { sourceUrl }
        val safeBase = origin.replace("\"", "&quot;")
        val script = """
            (function() {
              try {
                var cssChunks = [];
                for (var i = 0; i < document.styleSheets.length; i++) {
                  try {
                    var rules = document.styleSheets[i].cssRules;
                    if (rules) {
                      for (var j = 0; j < rules.length; j++) {
                        cssChunks.push(rules[j].cssText);
                      }
                    }
                  } catch (e) {}
                }
                var clone = document.documentElement.cloneNode(true);
                var head = clone.querySelector('head') || clone.insertBefore(document.createElement('head'), clone.firstChild);
                if (!clone.querySelector('base')) {
                  var base = document.createElement('base');
                  base.setAttribute('href', "$safeBase");
                  head.insertBefore(base, head.firstChild);
                }
                if (cssChunks.length > 0) {
                  var st = document.createElement('style');
                  st.textContent = cssChunks.join('\n');
                  head.appendChild(st);
                }
                return '<!DOCTYPE html>\n' + clone.outerHTML;
              } catch (err) {
                return document.documentElement ? ('<!DOCTYPE html>\n' + document.documentElement.outerHTML) : '';
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(script) { raw ->
            val html = decodeJsStringResult(raw)
            if (html.isBlank()) {
                onComplete(false)
                return@evaluateJavascript
            }
            if (ioExecutor.isShutdown) {
                onComplete(false)
                return@evaluateJavascript
            }
            runCatching {
                ioExecutor.execute {
                    val ok = runCatching {
                        destFile.parentFile?.mkdirs()
                        destFile.writeText(html, Charsets.UTF_8)
                        true
                    }.getOrDefault(false)
                    onComplete(ok)
                }
            }.onFailure {
                onComplete(false)
            }
        }
    }

    private fun injectMatchingUserscripts(view: WebView, url: String, runAtPhase: String) {
        if (!view.settings.javaScriptEnabled) return
        if (!SecurityUtils.isHttpOrHttpsUrl(url)) return
        if (SecurityUtils.extractHost(url) == "appassets.androidplatform.net") return
        activeUserscripts
            .asSequence()
            .filter { it.enabled }
            .filter { script ->
                val phase = script.runAt.lowercase()
                if (runAtPhase == "document-start") phase == "document-start"
                else phase != "document-start"
            }
            .filter { script ->
                val matches = script.matchPatterns.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val excludes = script.excludePatterns.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                UserscriptParser.matchesUrl(url, matches, excludes)
            }
            .forEach { script ->
                view.evaluateJavascript(UserscriptParser.wrapForInjection(script.source), null)
            }
    }

    private fun decodeJsStringResult(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            JSONObject("""{"v":$raw}""").optString("v", "")
        }.getOrElse {
            raw.trim().removeSurrounding("\"")
        }
    }

    private fun disposeWebViewSafely(webView: WebView) {
        runCatching { webView.stopLoading() }
        runCatching { webView.onPause() }
        runCatching { webView.clearMatches() }
        runCatching { webView.setFindListener(null) }
        runCatching { webView.setDownloadListener(null) }
        runCatching { webView.setOnLongClickListener(null) }
        runCatching { webView.setOnTouchListener(null) }
        runCatching { webView.removeJavascriptInterface(BLOB_BRIDGE_NAME) }
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_VIEW_RENDERER_CLIENT_BASIC_USAGE)) {
                WebViewCompat.setWebViewRenderProcessClient(webView, null)
            }
        }
        runCatching { webView.webChromeClient = null }
        runCatching { webView.webViewClient = WebViewClient() }
        (webView.parent as? ViewGroup)?.removeView(webView)
        runCatching { webView.destroy() }
    }

    private fun triggerBlobDownloadBridge(
        webView: WebView,
        nonce: String,
        blobUrl: String,
        suggestedFileName: String,
        suggestedMimeType: String
    ) {
        val qNonce = JSONObject.quote(nonce)
        val qUrl = JSONObject.quote(blobUrl)
        val qName = JSONObject.quote(suggestedFileName)
        val qMime = JSONObject.quote(suggestedMimeType)
        val maxBytes = SecurityUtils.MAX_IN_MEMORY_DOWNLOAD_BYTES
        val js = """
            (function() {
              try {
                var bridge = window.$BLOB_BRIDGE_NAME;
                if (!bridge) return;
                fetch($qUrl).then(function(resp) {
                  return resp.blob();
                }).then(function(blob) {
                  if (!blob || blob.size <= 0) {
                    bridge.onBlobError($qNonce, 'Downloaded file is empty');
                    return;
                  }
                  if (blob.size > $maxBytes) {
                    bridge.onBlobError($qNonce, 'Blob download exceeds 25 MB limit');
                    return;
                  }
                  var reader = new FileReader();
                  reader.onloadend = function() {
                    if (typeof reader.result === 'string') {
                      bridge.onBlobData($qNonce, reader.result, $qName, blob.type || $qMime);
                    } else {
                      bridge.onBlobError($qNonce, 'Failed to read blob download');
                    }
                  };
                  reader.readAsDataURL(blob);
                }).catch(function() {
                  if (window.$BLOB_BRIDGE_NAME) {
                    window.$BLOB_BRIDGE_NAME.onBlobError($qNonce, 'Blob download expired or unavailable');
                  }
                });
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private class BlobDownloadBridge(
        private val expectedNonce: String,
        private val onDecodedDataUrl: (dataUrl: String, fileName: String, mimeType: String) -> Unit,
        private val onError: (String) -> Unit
    ) {
        @JavascriptInterface
        fun onBlobData(nonce: String?, dataUrl: String?, fileName: String?, mimeType: String?) {
            if (nonce != expectedNonce || dataUrl.isNullOrBlank()) return
            if (!dataUrl.startsWith("data:", ignoreCase = true)) return
            if (dataUrl.length > SecurityUtils.MAX_IN_MEMORY_DOWNLOAD_BYTES * 2) {
                onError("Download exceeds 25 MB limit")
                return
            }
            onDecodedDataUrl(
                dataUrl,
                SecurityUtils.sanitizeFileName(fileName),
                mimeType.orEmpty().ifBlank { "application/octet-stream" }
            )
        }

        @JavascriptInterface
        fun onBlobError(nonce: String?, message: String?) {
            if (nonce != expectedNonce) return
            onError(message?.take(100)?.ifBlank { null } ?: "Unable to save blob download")
        }
    }

    fun destroyAll() {
        pendingSslHandlers.keys.toList().forEach { cancelPendingSslError(it) }
        pendingSafeBrowsingCallbacks.keys.toList().forEach { resolveSafeBrowsingHit(it, proceed = false) }
        cosmeticDocStartHandlers.values.forEach { it.remove() }
        cosmeticDocStartHandlers.clear()
        blobBridgeNonces.clear()
        liveViews.values.forEach { wv ->
            disposeWebViewSafely(wv)
        }
        liveViews.clear()
        savedStates.clear()
        tabMeta.clear()
        pageHosts.clear()
        pageStartTimestamps.clear()
        lastUserTouchTimestamps.clear()
        lastBrowserNavTimestamps.clear()
        committedVisualTabs.clear()
        lastMainFrameErrorTimestamps.clear()
        currentMainFrameUrls.clear()
        pendingInitialHttpUrls.clear()
        sessionAllowedHttpHosts.clear()
        sessionSslAllowedTabHosts.clear()
        activeTabId = null
        runCatching { ioExecutor.shutdown() }
    }

    companion object {
        private const val BLOB_BRIDGE_NAME = "_AkashBlobBridge"

        fun computeRecommendedPoolLimit(context: Context): Int {
            return runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4
                val info = ActivityManager.MemoryInfo()
                am.getMemoryInfo(info)
                val totalGb = info.totalMem / (1024L * 1024L * 1024L)
                if (am.isLowRamDevice || totalGb <= 4L || am.memoryClass <= 192) 3 else 4
            }.getOrDefault(4)
        }
    }
}
