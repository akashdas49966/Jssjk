package com.akash.desktopbrowser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewFeature
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import java.io.ByteArrayInputStream

interface WebEngineCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleChanged(tabId: String, title: String)
    fun onFaviconReceived(tabId: String, favicon: Bitmap)
    fun onNavStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onNetworkError(tabId: String, message: String)
    fun onSslError(tabId: String, message: String)
    fun onDownloadRequested(url: String, userAgent: String, fileName: String, mimeType: String, isIncognito: Boolean)
    fun onOpenNewTab(url: String, isIncognito: Boolean)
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
    private val callbacks: WebEngineCallbacks
) {
    private val maxLiveWebViews = 4
    private val liveViews = LinkedHashMap<String, WebView>(8, 0.75f, true)
    private val savedStates = mutableMapOf<String, Bundle>()
    private val tabMeta = mutableMapOf<String, BrowserTab>()
    private var currentSettings = BrowserSettings()

    private val blockedAdHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "ads.pubmatic.com",
        "adnxs.com",
        "criteo.com",
        "outbrain.com",
        "taboola.com",
        "scorecardresearch.com",
        "quantserve.com",
        "moatads.com"
    )

    fun updateGlobalSettings(settings: BrowserSettings) {
        currentSettings = settings
        liveViews.forEach { (tabId, webView) ->
            tabMeta[tabId]?.let { tab ->
                applySettings(webView, tab, settings)
            }
        }
    }

    fun findWebView(tabId: String): WebView? = liveViews[tabId]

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
            webView.loadUrl(tab.url)
        }
        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(webView: WebView, tab: BrowserTab, settings: BrowserSettings) {
        tabMeta[tab.id] = tab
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

        val mobileUa = WebSettings.getDefaultUserAgent(context)
        val targetUa = if (tab.isDesktopMode) BrowserConstants.DESKTOP_USER_AGENT else mobileUa
        if (ws.userAgentString != targetUa) {
            ws.userAgentString = targetUa
        }

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(settings.cookiesEnabled)
        cookieManager.setAcceptThirdPartyCookies(
            webView,
            settings.cookiesEnabled && settings.thirdPartyCookiesEnabled && !tab.isIncognito
        )

        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(ws, settings.safeBrowsingEnabled)
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            val allowDark = settings.themeMode == AppThemeMode.DARK
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(ws, allowDark)
        }
    }

    private fun createConfiguredWebView(tab: BrowserTab, settings: BrowserSettings): WebView {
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

        if (tab.isIncognito) {
            incognitoManager.configureWebViewProfile(webView)
        }

        applySettings(webView, tab, settings)

        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                if (currentSettings.adBlockEnabled) {
                    val host = request.url.host?.lowercase() ?: ""
                    if (blockedAdHosts.any { host == it || host.endsWith(".$it") }) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data") {
                    return false
                }
                return handleExternalUri(uri, tabMeta[tab.id]?.isIncognito ?: tab.isIncognito)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                callbacks.onPageStarted(tab.id, url)
                callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
                if (favicon != null) {
                    callbacks.onFaviconReceived(tab.id, favicon)
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                val title = view.title?.takeIf { it.isNotBlank() } ?: url
                callbacks.onPageFinished(tab.id, url, title)
                callbacks.onNavStateChanged(tab.id, view.canGoBack(), view.canGoForward())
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
                val extraUrl = view?.hitTestResult?.extra
                val incognito = tabMeta[tab.id]?.isIncognito ?: tab.isIncognito
                if (!extraUrl.isNullOrBlank()) {
                    callbacks.onOpenNewTab(extraUrl, incognito)
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val helper = WebView(context)
                helper.webViewClient = object : WebViewClientCompat() {
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        callbacks.onOpenNewTab(request.url.toString(), incognito)
                        helper.destroy()
                        return true
                    }

                    override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                        callbacks.onOpenNewTab(url, incognito)
                        helper.stopLoading()
                        helper.destroy()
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
        liveViews.values.forEach { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        liveViews.clear()
        savedStates.clear()
        tabMeta.clear()
    }
}
