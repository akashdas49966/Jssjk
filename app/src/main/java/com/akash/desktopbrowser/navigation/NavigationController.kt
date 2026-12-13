package com.akash.desktopbrowser.navigation

import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.SearchEngine
import java.net.URLEncoder

object NavigationController {

    fun resolveInputToUrl(rawInput: String, engine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return BrowserConstants.HOME_URL
        if (trimmed.equals(BrowserConstants.HOME_URL, ignoreCase = true)) {
            return BrowserConstants.HOME_URL
        }
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeHost = !trimmed.contains(" ") &&
            trimmed.contains(".") &&
            !trimmed.startsWith(".") &&
            !trimmed.endsWith(".")
        return if (looksLikeHost) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            engine.searchUrlTemplate.replace("%s", encoded)
        }
    }
}
