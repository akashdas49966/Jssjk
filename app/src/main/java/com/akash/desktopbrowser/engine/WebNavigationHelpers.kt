package com.akash.desktopbrowser.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebViewClient
import com.akash.desktopbrowser.model.NetworkErrorKind

object NetworkStatusHelper {
    fun hasActiveInternetTransport(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun isNetworkValidated(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }
}

object WebErrorClassifier {

    fun classify(
        errorCode: Int?,
        description: String?,
        hasInternetTransport: Boolean,
        isValidated: Boolean
    ): NetworkErrorKind {
        val desc = description.orEmpty().uppercase()
        if (!hasInternetTransport ||
            desc.contains("ERR_INTERNET_DISCONNECTED") ||
            desc.contains("ERR_NETWORK_CHANGED") ||
            desc.contains("ERR_ADDRESS_UNREACHABLE")
        ) {
            return NetworkErrorKind.NO_INTERNET
        }
        if (errorCode == WebViewClient.ERROR_TIMEOUT ||
            desc.contains("ERR_TIMED_OUT") ||
            desc.contains("ERR_CONNECTION_TIMED_OUT") ||
            desc.contains("TIMED_OUT")
        ) {
            return NetworkErrorKind.TIMED_OUT
        }
        if (errorCode == WebViewClient.ERROR_HOST_LOOKUP ||
            desc.contains("ERR_NAME_NOT_RESOLVED") ||
            desc.contains("ERR_NAME_RESOLUTION_FAILED")
        ) {
            return if (!isValidated) NetworkErrorKind.NO_INTERNET else NetworkErrorKind.HOST_NOT_FOUND
        }
        if (errorCode == WebViewClient.ERROR_CONNECT ||
            errorCode == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE ||
            desc.contains("ERR_CONNECTION_REFUSED") ||
            desc.contains("ERR_CONNECTION_RESET") ||
            desc.contains("ERR_CONNECTION_CLOSED")
        ) {
            return if (!isValidated) NetworkErrorKind.NO_INTERNET else NetworkErrorKind.CONNECTION_FAILED
        }
        return if (!isValidated) NetworkErrorKind.NO_INTERNET else NetworkErrorKind.GENERIC
    }

    fun friendlyMessage(kind: NetworkErrorKind, rawDescription: String?): String {
        val cleanRaw = rawDescription?.takeIf { it.isNotBlank() }
        return when (kind) {
            NetworkErrorKind.NO_INTERNET ->
                "You appear to be offline. Check your Wi-Fi or mobile data connection and try again."
            NetworkErrorKind.TIMED_OUT ->
                "The server took too long to respond (${cleanRaw ?: "net::ERR_TIMED_OUT"}). Check your connection or retry."
            NetworkErrorKind.HOST_NOT_FOUND ->
                "We couldn't find that website address (${cleanRaw ?: "net::ERR_NAME_NOT_RESOLVED"}). Verify the URL or search instead."
            NetworkErrorKind.CONNECTION_FAILED ->
                "The connection to the website was interrupted or refused (${cleanRaw ?: "connection failed"})."
            NetworkErrorKind.GENERIC ->
                cleanRaw ?: "The webpage could not be loaded."
            NetworkErrorKind.NONE -> ""
        }
    }
}

object RedirectGuardPolicy {
    /**
     * Prevents blocking legitimate search/site HTTP redirects (e.g. google.com -> country/consent,
     * shortlinks, or Omnibox/Homepage-initiated navigations where the user never touched the WebView).
     * Only blocks unsolicited cross-origin redirects after a page has already settled without recent user interaction.
     */
    fun shouldBlockCrossOriginRedirect(
        blockPopupsAndRedirects: Boolean,
        isForMainFrame: Boolean,
        isServerRedirect: Boolean,
        hasUserGesture: Boolean,
        hasCommittedContent: Boolean,
        currentHost: String,
        targetHost: String,
        nowMs: Long,
        pageStartMs: Long,
        lastUserTouchMs: Long,
        lastBrowserNavInitiatedMs: Long
    ): Boolean {
        if (!blockPopupsAndRedirects || !isForMainFrame) return false
        if (currentHost.isBlank() || targetHost.isBlank()) return false

        val sameOrSubdomain = targetHost == currentHost ||
            targetHost.endsWith(".$currentHost") ||
            currentHost.endsWith(".$targetHost")
        if (sameOrSubdomain) return false

        // Never block redirects triggered during an active Omnibox/Homepage/Bookmark navigation
        val withinUserInitiatedNavWindow = lastBrowserNavInitiatedMs > 0L &&
            (nowMs - lastBrowserNavInitiatedMs) <= 5000L
        if (withinUserInitiatedNavWindow) return false

        // Never block server HTTP redirects before initial content has painted
        if (isServerRedirect && !hasCommittedContent) return false

        // Allow if the user tapped on the page recently or WebView reports a gesture
        val recentGesture = hasUserGesture ||
            (lastUserTouchMs > 0L && (nowMs - lastUserTouchMs) <= 2000L)
        if (recentGesture) return false

        // Block unsolicited JS/meta redirects triggered right after an already-committed load without gesture
        val withinRapidWindowAfterStart = pageStartMs > 0L && (nowMs - pageStartMs) in 150L..1200L
        return hasCommittedContent && withinRapidWindowAfterStart
    }
}
