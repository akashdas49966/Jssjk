package com.akash.desktopbrowser.engine

import android.content.Context
import android.webkit.WebView
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab

interface BrowserEngine {
    fun loadUrl(url: String)
    fun goBack()
    fun goForward()
    fun reload()
    fun stopLoading()
    fun evaluateJavascript(script: String, onResult: ((String?) -> Unit)? = null)
    fun setDesktopMode(enabled: Boolean)
    fun findInPage(query: String)
    fun findNext(forward: Boolean)
    fun clearFindInPage()
    fun destroy()
}

class WebViewBrowserEngine(
    private val webView: WebView,
    private val settings: BrowserSettings,
    private val tab: BrowserTab,
    private val onApplySettings: (WebView, BrowserTab, BrowserSettings) -> Unit
) : BrowserEngine {

    override fun loadUrl(url: String) {
        webView.loadUrl(url)
    }

    override fun goBack() {
        if (webView.canGoBack()) webView.goBack()
    }

    override fun goForward() {
        if (webView.canGoForward()) webView.goForward()
    }

    override fun reload() {
        webView.reload()
    }

    override fun stopLoading() {
        webView.stopLoading()
    }

    override fun evaluateJavascript(script: String, onResult: ((String?) -> Unit)?) {
        webView.evaluateJavascript(script) { value -> onResult?.invoke(value) }
    }

    override fun setDesktopMode(enabled: Boolean) {
        val updated = tab.copy(isDesktopMode = enabled)
        onApplySettings(webView, updated, settings)
    }

    override fun findInPage(query: String) {
        webView.findAllAsync(query)
    }

    override fun findNext(forward: Boolean) {
        webView.findNext(forward)
    }

    override fun clearFindInPage() {
        webView.clearMatches()
    }

    override fun destroy() {
        webView.stopLoading()
        webView.destroy()
    }
}
