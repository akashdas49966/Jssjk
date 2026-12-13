package com.akash.desktopbrowser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.webkit.ScriptHandler
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewRenderProcess
import androidx.webkit.WebViewRenderProcessClient
import com.akash.desktopbrowser.adblock.AdBlockManager
import com.akash.desktopbrowser.extension.ExtensionManager
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.WebsiteDarkMode
import java.util.UUID
import java.util.concurrent.Executors

interface WebEngineCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleChanged(tabId: String, title: String)
    fun onFaviconReceived(tabId: String, favicon: Bitmap)
    fun onNavStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onNetworkError(tabId: String, message: String)
    fun onSslError(tabId: String, message: String)
    fun onRendererTerminated(tabId: String, didCrash: Boolean)
    fun onRendererResponsiveStateChanged(tabId: String, isUnresponsive: Boolean)
    fun onDownloadRequested(url: String, userAgent: String, fileName: String, mimeType: String, isIncognito: Boolean)
    fun onOpenNewTab(url: String, isIncognito: Boolean)
    fun onPopupBlocked(tabId: String)
    fun onRedirectBlocked(tabId: String, targetUrl: String)
    fun onUserscriptUrlDetected(url: String)
    fun onShowFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: WebChromeClient.FileChooserParams?
    ): Boolean
    fun onEnterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onExitVideoFullscreen()
}

class BrowserWebViewPool(
    private val context: Context,
    private val incognitoManager: IncognitoManager,
    private val adBlockManager: AdBlockManager,
    private val extensionManager: ExtensionManager,
    private val callbacks: WebEngineCallbacks
) {
    private val maxLiveWebViews = 4
    private val liveViews = LinkedHashMap<String, WebView>(8, 0.75f, true)
    private val savedStates = mutableMapOf<String, Bundle>()
    private val tabMeta = mutableMapOf<String, BrowserTab>()
    private val pageHosts = mutableMapOf<String, String>()
    private val pageStartTimestamps = mutableMapOf<String, Long>()
    private val lastUserTouchTimestamps = mutableMapOf<String, Long>()
    private val bridgeTokens = mutableMapOf<String, String>()
    private val cosmeticDocStartHandlers = mutableMapOf<String, ScriptHandler>()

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
    private var startupWarmedUp = false

    fun warmUpWebViewAsync() {
        if (startupWarmedUp) return
        startupWarmedUp = true
        Executors.newSingleThreadExecutor().execute {
            runCatching {
                WebViewCompat.getCurrentWebViewPackage(context)
                cachedMobileUserAgent
            }
        }
    }

    fun updateGlobalSettings(
        settings: BrowserSettings,
        appDarkEffective: Boolean,
        siteDarkMap: Map<String, String>
    ) {
        currentSettings = settings
        isAppDarkThemeEffective = appDarkEffective
        siteDarkOverrides = siteDarkMap
        liveViews.forEach { (tabId, webView) ->
            tabMeta[tabId]?.let { tab ->
                applySettings(webView, tab, settings)
            }
        }
    }

    fun findWebView(tabId: String): WebView? = liveViews[tabId]

    fun wrapAsEngine(tab: BrowserTab): BrowserEngine? {
        val wv = liveViews[tab.id] ?: return null
        return WebViewBrowserEngine(context, wv, currentSettings, tab, ::applySettings)
    }

    fun evaluateInTab(tabId: String, script: String, onResult: ((String?) -> Unit)? = null) {
        liveViews[tabId]?.evaluateJavascript(script) { value -> onResult?.invoke(value) }
    }

    fun getOrCreateWebView(tab: BrowserTab, settings: BrowserSettings): WebView {
        currentSettings = settings
        tabMeta[tab.id] = tab

        liveViews[tab.id]?.let { existing ->
            applySettings(existing, tab, settings)
            return existing
        }

        evictOldestIfNeeded(protectTabId = tab.id)

        val webView = createConfiguredWebView(tab, settings)
        liveViews[tab.id] = webView

        val saved = savedStates.remove(tab.id)
        if (saved != null) {
            webView.restoreState(saved)
        } else if (tab.url != BrowserConstants.HOME_URL && tab.url.isNotBlank()) {
            val initialHost = Uri.parse(tab.url).host?.lowercase().orEmpty()
            pageHosts[tab.id] = initialHost
            updateDocumentStartInjectors(webView, tab.id, initialHost)
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun evictTabForRecovery(tabId: String) {
        cosmeticDocStartHandlers.remove(tabId)?.remove()
        savedStates.remove(tabId)
        liveViews.remove(tabId)?.let { oldView ->
            (oldView.parent as? ViewGroup)?.removeView(oldView)
            runCatching { oldView.stopLoading() }
            runCatching { oldView.destroy() }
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
            View.LAYER_TYPE_HARDWARE
        }
        if (webView.layerType != targetLayer) {
            webView.setLayerType(targetLayer, null)
        }

        val ws = webView.settings
        ws.javaScriptEnabled = settings.javaScriptEnabled
        ws.domStorageEnabled = !tab.isIncognito || incognitoManager.isMultiProfileSupported
        ws.databaseEnabled = !tab.isIncognito || incognitoManager.isMultiProfileSupported
        ws.useWideViewPort = tab.isDesktopMode
        ws.loadWithOverviewMode = tab.isDesktopMode
        ws.setSupportZoom(true)
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.defaultFontSize = settings.fontSizeSp.coerceIn(12, 24)
        ws.textZoom = tab.zoomPercent.coerceIn(50, 200)
        ws.javaScriptCanOpenWindowsAutomatically = true
        ws.setSupportMultipleWindows(true)
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        ws.cacheMode = if (tab.isIncognito && !incognitoManager.isMultiProfileSupported) {
            WebSettings.LOAD_NO_CACHE
        } else {
            WebSettings.LOAD_DEFAULT
        }

        val targetUa = if (tab.isDesktopMode) BrowserConstants.DESKTOP_USER_AGENT else cachedMobileUserAgent
        if (ws.userAgentString != targetUa) {
            ws.userAgentString = targetUa
        }

        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(settings.cookiesEnabled)
            cookieManager.setAcceptThirdPartyCookies(
                webView,
                settings.cookiesEnabled && settings.thirdPartyCookiesEnabled && !tab.isIncognito
            )
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(ws, settings.safeBrowsingEnabled)
        }

        val currentHost = pageHosts[tab.id].orEmpty()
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

    @SuppressLint("ClickableViewAccessibility")
    private fun createConfiguredWebView(tab: BrowserTab, settings: BrowserSettings): WebView {
        val token = bridgeTokens.getOrPut(tab.id) { UUID.randomUUID().toString() }

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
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

        if (tab.isIncognito) {
            runCatching { incognitoManager.configureWebViewProfile(webView) }
        }

        extensionManager.attachGmBridge(
            webView = webView,
            bridgeToken = token,
            onOpenTab = { url -> callbacks.onOpenNewTab(url, tabMeta[tab.id]?.isIncognito ?: tab.isIncognito) },
            onNotify = { _ -> }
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
                val scheme = uri.scheme?.lowercase() ?: return false

                if ((scheme == "http" || scheme == "https") && extensionManager.isUserscriptUrl(urlStr)) {
                    callbacks.onUserscriptUrlDetected(urlStr)
                    return true
                }

                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data") {
                    if (request.isForMainFrame && currentSettings.blockPopupsAndRedirects) {
                        val currentHost = pageHosts[tab.id].orEmpty()
                        val targetHost = uri.host?.lowercase().orEmpty()
                        val startMs = pageStartTimestamps[tab.id] ?: 0L
                        val touchMs = lastUserTouchTimestamps[tab.id] ?: 0L
                        val now = System.currentTimeMillis()
                        val within1SecOfLoad = startMs > 0L && (now - startMs) <= 1000L
                        val recentGesture = request.hasGesture() || (now - touchMs) <= 1500L
                        val crossOrigin = currentHost.isNotEmpty() &&
                            targetHost.isNotEmpty() &&
                            targetHost != currentHost &&
                            !targetHost.endsWith(".$currentHost") &&
                            !currentHost.endsWith(".$targetHost")
                        if (within1SecOfLoad && !recentGesture && crossOrigin) {
                            callbacks.onRedirectBlocked(tab.id, urlStr)
                            return true
                        }
                    }
                    return false
                }
                return handleExternalUri(uri, tabMeta[tab.id]?.isIncognito ?: tab.isIncognito)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val host = Uri.parse(url).host?.lowercase().orEmpty()
                pageHosts[tab.id] = host
                pageStartTimestamps[tab.id] = System.currentTimeMillis()
                adBlockManager.resetTabStats(tab.id)

                tabMeta[tab.id]?.let { liveTab -> applySettings(view, liveTab, currentSettings) }
                updateDocumentStartInjectors(view, tab.id, host)

                // Fallback injection at onPageStarted for older WebViews without DOCUMENT_START_SCRIPT
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled)?.let { js ->
                        view.evaluateJavascript(js, null)
                    }
                    injectUserscripts(view, tab.id, url, "document-start", token)
                }

                injectDarkMediaProtectionCss(view, host)

                callbacks.onRendererResponsiveStateChanged(tab.id, false)
                callbacks.onPageStarted(tab.id, url)
                callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
                if (favicon != null) {
                    callbacks.onFaviconReceived(tab.id, favicon)
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                val host = Uri.parse(url).host?.lowercase().orEmpty()
                pageHosts[tab.id] = host

                adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled)?.let { js ->
                    view.evaluateJavascript(js, null)
                }
                injectDarkMediaProtectionCss(view, host)
                injectUserscripts(view, tab.id, url, "document-end", token)
                injectUserscripts(view, tab.id, url, "document-idle", token)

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
                cosmeticDocStartHandlers.remove(tab.id)?.remove()
                savedStates.remove(tab.id)
                liveViews.remove(tab.id)
                (view.parent as? ViewGroup)?.removeView(view)
                runCatching { view.destroy() }
                callbacks.onRendererTerminated(tab.id, didCrash)
                return true
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceErrorCompat
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    val msg = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_DESCRIPTION)) {
                        error.description.toString()
                    } else {
                        "Unable to reach webpage"
                    }
                    callbacks.onNetworkError(tab.id, msg)
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                handler.cancel()
                val detail = when (error.primaryError) {
                    SslError.SSL_EXPIRED -> "Certificate has expired."
                    SslError.SSL_IDMISMATCH -> "Hostname mismatch on certificate."
                    SslError.SSL_UNTRUSTED -> "Certificate authority is not trusted."
                    SslError.SSL_NOTYETVALID -> "Certificate is not yet valid."
                    else -> "Invalid SSL/TLS certificate."
                }
                callbacks.onSslError(
                    tab.id,
                    "Connection to ${error.url ?: "this site"} was blocked.\n$detail"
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

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (currentSettings.blockPopupsAndRedirects && !isUserGesture) {
                    callbacks.onPopupBlocked(tab.id)
                    return false
                }
                val extraUrl = view?.hitTestResult?.extra
                val incognito = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
                if (!extraUrl.isNullOrBlank()) {
                    callbacks.onOpenNewTab(extraUrl, incognito)
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val helper = WebView(context).apply {
                    setLayerType(
                        if (currentSettings.webViewSoftwareRendering) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_HARDWARE,
                        null
                    )
                }
                helper.webViewClient = object : WebViewClientCompat() {
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        callbacks.onOpenNewTab(request.url.toString(), incognito)
                        runCatching { helper.destroy() }
                        return true
                    }

                    override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                        callbacks.onOpenNewTab(url, incognito)
                        runCatching {
                            helper.stopLoading()
                            helper.destroy()
                        }
                    }

                    override fun onRenderProcessGone(
                        v: WebView,
                        detail: RenderProcessGoneDetail
                    ): Boolean {
                        runCatching { helper.destroy() }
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

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            if (extensionManager.isUserscriptUrl(url)) {
                callbacks.onUserscriptUrlDetected(url)
                return@DownloadListener
            }
            val safeMime = mimetype ?: "application/octet-stream"
            val guessed = URLUtil.guessFileName(url, contentDisposition, safeMime)
            val isIncognito = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
            callbacks.onDownloadRequested(
                url = url,
                userAgent = userAgent ?: BrowserConstants.DESKTOP_USER_AGENT,
                fileName = guessed,
                mimeType = safeMime,
                isIncognito = isIncognito
            )
        })

        return webView
    }

    private fun updateDocumentStartInjectors(webView: WebView, tabId: String, host: String) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        cosmeticDocStartHandlers.remove(tabId)?.remove()

        val cosmeticJs = adBlockManager.buildCosmeticInjectionScript(host, currentSettings.adBlockEnabled).orEmpty()
        val token = bridgeTokens[tabId] ?: return
        val startScripts = if (host.isNotEmpty()) {
            extensionManager.getMatchingScripts("https://$host/", "document-start")
        } else {
            emptyList()
        }
        val combinedStartJs = buildString {
            if (cosmeticJs.isNotBlank()) appendLine(cosmeticJs)
            startScripts.forEach { script ->
                appendLine(extensionManager.buildWrappedInjectionJs(script, token))
            }
        }
        if (combinedStartJs.isNotBlank()) {
            try {
                cosmeticDocStartHandlers[tabId] = WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    combinedStartJs,
                    setOf("*")
                )
            } catch (_: Exception) {
            }
        }
    }

    private fun injectUserscripts(
        webView: WebView,
        tabId: String,
        url: String,
        runAt: String,
        bridgeToken: String
    ) {
        if (!currentSettings.javaScriptEnabled) return
        val matching = extensionManager.getMatchingScripts(url, runAt)
        matching.forEach { script ->
            val wrapped = extensionManager.buildWrappedInjectionJs(script, bridgeToken)
            webView.evaluateJavascript(wrapped, null)
        }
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

    private fun handleExternalUri(uri: Uri, isIncognito: Boolean): Boolean {
        return try {
            val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (!fallback.isNullOrBlank()) {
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
        val oldView = liveViews.remove(candidateKey) ?: return
        cosmeticDocStartHandlers.remove(candidateKey)?.remove()
        val bundle = Bundle()
        oldView.saveState(bundle)
        savedStates[candidateKey] = bundle
        (oldView.parent as? ViewGroup)?.removeView(oldView)
        oldView.destroy()
    }

    fun trimMemory() {
        val activeKeys = liveViews.keys.toList()
        if (activeKeys.size <= 1) return
        activeKeys.dropLast(1).forEach { key ->
            cosmeticDocStartHandlers.remove(key)?.remove()
            liveViews.remove(key)?.let { oldView ->
                val bundle = Bundle()
                oldView.saveState(bundle)
                savedStates[key] = bundle
                (oldView.parent as? ViewGroup)?.removeView(oldView)
                oldView.destroy()
            }
        }
    }

    fun onPause() {
        liveViews.values.forEach { it.onPause() }
    }

    fun onResume() {
        liveViews.values.forEach { it.onResume() }
    }

    fun destroyTab(tabId: String, wasIncognito: Boolean, remainingIncognitoCount: Int) {
        savedStates.remove(tabId)
        tabMeta.remove(tabId)
        pageHosts.remove(tabId)
        pageStartTimestamps.remove(tabId)
        lastUserTouchTimestamps.remove(tabId)
        bridgeTokens.remove(tabId)
        cosmeticDocStartHandlers.remove(tabId)?.remove()
        adBlockManager.clearTab(tabId)
        liveViews.remove(tabId)?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.destroy()
        }
        if (wasIncognito) {
            incognitoManager.endIncognitoSessionIfNoTabsLeft(remainingIncognitoCount)
        }
    }

    fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean, clearSiteData: Boolean) {
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        if (clearSiteData) {
            WebStorage.getInstance().deleteAllData()
        }
        liveViews.values.forEach { wv ->
            if (clearCache) wv.clearCache(true)
            wv.clearFormData()
        }
    }

    fun destroyAll() {
        cosmeticDocStartHandlers.values.forEach { it.remove() }
        cosmeticDocStartHandlers.clear()
        liveViews.values.forEach { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        liveViews.clear()
        savedStates.clear()
        tabMeta.clear()
        pageHosts.clear()
        bridgeTokens.clear()
    }
}
