package com.akash.desktopbrowser.engine

import android.content.Context
import android.webkit.WebView
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserEngineType
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab

/**
 * Engine-agnostic browser engine contract allowing System WebView and Firefox GeckoView
 * implementations to share navigation, JS execution, desktop UA switching, and Find-in-Page.
 */
interface BrowserEngine {
    val engineType: BrowserEngineType
    val supportsFullWebExtensions: Boolean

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

/**
 * Default engine implementation backed by Android System WebView + androidx.webkit.
 */
class WebViewBrowserEngine(
    private val context: Context,
    private val webView: WebView,
    private val settings: BrowserSettings,
    private val tab: BrowserTab,
    private val onApplySettings: (WebView, BrowserTab, BrowserSettings) -> Unit
) : BrowserEngine {

    override val engineType: BrowserEngineType = BrowserEngineType.WEBVIEW
    override val supportsFullWebExtensions: Boolean = false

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

/**
 * Compiling Firefox GeckoView adapter stub for full Mozilla WebExtensions (.xpi: uBlock Origin,
 * Dark Reader, Bitwarden) support.
 *
 * TODO (GeckoView Integration):
 *  1. Add Mozilla Maven repository in settings.gradle.kts:
 *     maven { url = uri("https://maven.mozilla.org/maven2/") }
 *  2. Add dependency in gradle/libs.versions.toml & app/build.gradle.kts:
 *     implementation("org.mozilla.geckoview:geckoview-omni:134.0.20250113121357")
 *  3. Initialize singleton GeckoRuntime.create(context) and bind GeckoSession to GeckoView widget.
 *  4. Wire runtime.webExtensionController.install(xpiUrl) & promptDelegate for permission consent.
 */
class GeckoViewEngine(
    private val onUnavailableNotice: (String) -> Unit
) : BrowserEngine {

    override val engineType: BrowserEngineType = BrowserEngineType.GECKOVIEW
    override val supportsFullWebExtensions: Boolean = true

    override fun loadUrl(url: String) {
        // TODO: geckoSession.loadUri(url)
        onUnavailableNotice(UNAVAILABLE_MESSAGE)
    }

    override fun goBack() {
        // TODO: geckoSession.goBack()
    }

    override fun goForward() {
        // TODO: geckoSession.goForward()
    }

    override fun reload() {
        // TODO: geckoSession.reload()
    }

    override fun stopLoading() {
        // TODO: geckoSession.stop()
    }

    override fun evaluateJavascript(script: String, onResult: ((String?) -> Unit)?) {
        // TODO: Use GeckoSession ContentDelegate / WebExtension messaging for JS evaluation.
        onResult?.invoke(null)
    }

    override fun setDesktopMode(enabled: Boolean) {
        // TODO: geckoSession.settings.userAgentMode = if (enabled) USER_AGENT_MODE_DESKTOP else USER_AGENT_MODE_MOBILE
        val _ua = if (enabled) BrowserConstants.DESKTOP_USER_AGENT else ""
        if (_ua.isNotEmpty()) {
            onUnavailableNotice(UNAVAILABLE_MESSAGE)
        }
    }

    override fun findInPage(query: String) {
        // TODO: geckoSession.finder.find(query, 0)
    }

    override fun findNext(forward: Boolean) {
        // TODO: geckoSession.finder.find(null, if (forward) 0 else FINDER_FIND_BACKWARDS)
    }

    override fun clearFindInPage() {
        // TODO: geckoSession.finder.clear()
    }

    override fun destroy() {
        // TODO: geckoSession.close()
    }

    companion object {
        const val UNAVAILABLE_MESSAGE =
            "Firefox GeckoView runtime binary is not bundled in this build (APK size optimization). Falling back to System WebView + Userscripts."
    }
}
