package com.akash.desktopbrowser

import com.akash.desktopbrowser.adblock.AdBlockRuleEngine
import com.akash.desktopbrowser.adblock.RequestResourceType
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.security.UrlNavigationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningUnitTest {

    @Test
    fun `navigation policy blocks dangerous schemes and prompts for allowlisted external schemes`() {
        listOf(
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "file:///etc/passwd",
            "vbscript:msgbox(1)",
            "blob:https://example.com/123"
        ).forEach { dangerous ->
            val decision = SecurityUtils.evaluateNavigationUrl(dangerous, httpsOnlyModeEnabled = true)
            assertTrue("Expected Block for $dangerous, got $decision", decision is UrlNavigationPolicy.Block)
        }

        listOf(
            "mailto:user@example.com",
            "tel:+15551234567",
            "intent://scan/#Intent;scheme=zxing;package=com.example;end"
        ).forEach { external ->
            val decision = SecurityUtils.evaluateNavigationUrl(external, httpsOnlyModeEnabled = true)
            assertTrue(
                "Expected ConfirmExternalScheme for $external, got $decision",
                decision is UrlNavigationPolicy.ConfirmExternalScheme
            )
        }

        val home = SecurityUtils.evaluateNavigationUrl("about:home", httpsOnlyModeEnabled = true)
        assertEquals(UrlNavigationPolicy.AllowWeb("about:home"), home)

        val assetPage = SecurityUtils.evaluateNavigationUrl(
            "https://appassets.androidplatform.net/assets/web/about.html",
            httpsOnlyModeEnabled = true,
            isAppAssetHost = true
        )
        assertTrue(assetPage is UrlNavigationPolicy.AllowWeb)
    }

    @Test
    fun `https only upgrades public http urls while respecting localhost and session bypasses`() {
        val upgraded = SecurityUtils.evaluateNavigationUrl(
            "http://example.org/docs?q=1",
            httpsOnlyModeEnabled = true,
            sessionAllowedHttpHosts = emptySet()
        )
        assertEquals(
            UrlNavigationPolicy.AllowWeb("https://example.org/docs?q=1", wasUpgradedToHttps = true),
            upgraded
        )

        val bypassed = SecurityUtils.evaluateNavigationUrl(
            "http://example.org/docs",
            httpsOnlyModeEnabled = true,
            sessionAllowedHttpHosts = setOf("example.org")
        )
        assertEquals(
            UrlNavigationPolicy.AllowWeb("http://example.org/docs", wasUpgradedToHttps = false),
            bypassed
        )

        val localhost = SecurityUtils.evaluateNavigationUrl(
            "http://localhost:8080/app",
            httpsOnlyModeEnabled = true
        )
        assertEquals(
            UrlNavigationPolicy.AllowWeb("http://localhost:8080/app", wasUpgradedToHttps = false),
            localhost
        )

        val loopback = SecurityUtils.evaluateNavigationUrl(
            "http://127.0.0.1:3000/",
            httpsOnlyModeEnabled = true
        )
        assertEquals(
            UrlNavigationPolicy.AllowWeb("http://127.0.0.1:3000/", wasUpgradedToHttps = false),
            loopback
        )
    }

    @Test
    fun `incoming external intent validator rejects file and script uris`() {
        assertTrue(SecurityUtils.validateIncomingExternalIntentUrl("https://example.com/page"))
        assertTrue(SecurityUtils.validateIncomingExternalIntentUrl("http://example.com/page"))
        assertFalse(SecurityUtils.validateIncomingExternalIntentUrl("file:///sdcard/script.user.js"))
        assertFalse(SecurityUtils.validateIncomingExternalIntentUrl("javascript:alert(1)"))
        assertFalse(SecurityUtils.validateIncomingExternalIntentUrl("content://com.example/doc", isUserScriptContentUri = false))
        assertTrue(SecurityUtils.validateIncomingExternalIntentUrl("content://com.example/script.user.js", isUserScriptContentUri = true))
    }

    @Test
    fun `download sanitization and risky or apk classification handle edge cases`() {
        val sanitized = SecurityUtils.sanitizeFileName("../../evil\u0000name:test?.apk")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains('/'))
        assertFalse(sanitized.contains('\\'))
        assertFalse(sanitized.contains(':'))
        assertTrue(sanitized.endsWith(".apk"))

        assertTrue(SecurityUtils.isRiskyDownloadFile("installer.apk"))
        assertTrue(SecurityUtils.isRiskyDownloadFile("payload.exe"))
        assertTrue(SecurityUtils.isRiskyDownloadFile("archive.bin", "application/vnd.android.package-archive"))
        assertFalse(SecurityUtils.isRiskyDownloadFile("report.pdf", "application/pdf"))

        assertTrue(SecurityUtils.isApkFile("app-release.APK"))
        assertFalse(SecurityUtils.isApkFile("notes.txt"))
    }

    @Test
    fun `adblock engine rejects catastrophic regexes while keeping safe pattern rules`() {
        val engine = AdBlockRuleEngine()
        assertFalse(engine.isSafeRegexPattern("(a+)+$"))
        assertFalse(engine.isSafeRegexPattern("([a-z]+)*foo"))
        assertFalse(engine.isSafeRegexPattern("a".repeat(200)))
        assertTrue(engine.isSafeRegexPattern("pixel-[0-9]+\\.js"))

        val index = engine.compileLines(
            lines = sequenceOf("/(a+)+$/", "/safe-ad-[0-9]+\\.js/"),
            customUserLines = emptySequence()
        )
        assertTrue(
            engine.shouldBlock(
                index = index,
                requestUrl = "https://cdn.example.com/safe-ad-99.js",
                requestHost = "cdn.example.com",
                pageHost = "news.example.com",
                isMainFrame = false,
                resourceType = RequestResourceType.SCRIPT
            )
        )
        assertFalse(
            engine.shouldBlock(
                index = index,
                requestUrl = "https://cdn.example.com/" + "a".repeat(30) + "!",
                requestHost = "cdn.example.com",
                pageHost = "news.example.com",
                isMainFrame = false,
                resourceType = RequestResourceType.SCRIPT
            )
        )
    }
}
