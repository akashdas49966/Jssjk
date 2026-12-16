package com.akash.desktopbrowser

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.view.View
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.akash.desktopbrowser.adblock.AdBlockManager
import com.akash.desktopbrowser.data.BrowserDatabase
import com.akash.desktopbrowser.data.BrowserRepository
import com.akash.desktopbrowser.data.TabSessionEntity
import com.akash.desktopbrowser.engine.BrowserWebViewPool
import com.akash.desktopbrowser.engine.WebEngineCallbacks
import com.akash.desktopbrowser.manager.BrowserDownloadManager
import com.akash.desktopbrowser.manager.BrowserTabManager
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.model.LinkContextTarget
import com.akash.desktopbrowser.model.NetworkErrorKind
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.security.UrlNavigationPolicy
import com.akash.desktopbrowser.viewmodel.RendererRecoveryStateHelper
import com.akash.desktopbrowser.viewmodel.RendererTerminationMessages
import com.example.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StabilityAndPerformanceTest {

    @Test
    fun `top level navigation still blocks dangerous schemes while data download decoder handles exports safely`() {
        assertTrue(SecurityUtils.evaluateNavigationUrl("blob:https://docs.google.com/123", true) is UrlNavigationPolicy.Block)
        assertTrue(SecurityUtils.evaluateNavigationUrl("data:text/html,<script>alert(1)</script>", true) is UrlNavigationPolicy.Block)
        assertTrue(SecurityUtils.evaluateNavigationUrl("javascript:alert(1)", true) is UrlNavigationPolicy.Block)
        assertTrue(SecurityUtils.evaluateNavigationUrl("file:///etc/passwd", true) is UrlNavigationPolicy.Block)

        val csvBase64 = android.util.Base64.encodeToString("col1,col2\n1,2\n".toByteArray(), android.util.Base64.NO_WRAP)
        val decodedB64 = BrowserDownloadManager.decodeDataUrl("data:text/csv;base64,$csvBase64")
        assertNotNull(decodedB64)
        assertEquals("text/csv", decodedB64?.mimeType)
        assertEquals("col1,col2\n1,2\n", decodedB64?.bytes?.toString(Charsets.UTF_8))

        val decodedPlain = BrowserDownloadManager.decodeDataUrl("data:text/plain,Hello%20World")
        assertNotNull(decodedPlain)
        assertEquals("text/plain", decodedPlain?.mimeType)
        assertEquals("Hello World", decodedPlain?.bytes?.toString(Charsets.UTF_8))

        assertNull(BrowserDownloadManager.decodeDataUrl("https://example.com/not-data"))
        assertNull(BrowserDownloadManager.decodeDataUrl("data:text/plain,"))
        assertNull(BrowserDownloadManager.decodeDataUrl("data:text/plain;base64,a"))
        assertNull(BrowserDownloadManager.decodeDataUrl("data:text/csv;base64,$csvBase64", maxBytes = 4))
    }

    @Test
    fun `parseFileChooserUris handles multi file clipData and single URI fallbacks`() {
        val u1 = Uri.parse("content://media/external/images/media/101")
        val u2 = Uri.parse("content://media/external/images/media/102")

        val clip = ClipData.newRawUri("uploads", u1).apply {
            addItem(ClipData.Item(u2))
        }
        val multiIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            clipData = clip
        }
        val parsedMulti = MainActivity.parseFileChooserUris(Activity.RESULT_OK, multiIntent)
        assertNotNull(parsedMulti)
        assertEquals(listOf(u1, u2), parsedMulti?.toList())

        val singleIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            data = u1
        }
        val parsedSingle = MainActivity.parseFileChooserUris(Activity.RESULT_OK, singleIntent)
        assertEquals(listOf(u1), parsedSingle?.toList())

        assertNull(MainActivity.parseFileChooserUris(Activity.RESULT_CANCELED, singleIntent))
        assertNull(MainActivity.parseFileChooserUris(Activity.RESULT_OK, null))
    }

    @Test
    fun `orphaned download recovery marks resumable partial downloads paused and stale pending ones failed`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = BrowserRepository(context)
        repo.clearAllDownloads()
        val dm = BrowserDownloadManager(context, repo)

        val partialDir = File(context.filesDir, "downloads").apply { mkdirs() }
        val resumablePart = File(partialDir, "dl_resumable.part").apply {
            writeBytes(ByteArray(2048) { 0x5A })
        }

        repo.saveDownload(
            DownloadItem(
                id = "dl_resumable",
                downloadManagerId = -1L,
                fileName = "archive.zip",
                url = "https://example.com/archive.zip",
                mimeType = "application/zip",
                bytesDownloaded = 512L,
                totalBytes = 8192L,
                state = DownloadState.DOWNLOADING,
                supportsPauseResume = true,
                timestamp = 100L
            )
        )
        repo.saveDownload(
            DownloadItem(
                id = "dl_broken",
                downloadManagerId = -1L,
                fileName = "broken.pdf",
                url = "https://example.com/broken.pdf",
                mimeType = "application/pdf",
                bytesDownloaded = 0L,
                totalBytes = 4096L,
                state = DownloadState.PENDING,
                supportsPauseResume = true,
                timestamp = 200L
            )
        )
        repo.saveDownload(
            DownloadItem(
                id = "dl_done",
                downloadManagerId = -1L,
                fileName = "done.png",
                url = "https://example.com/done.png",
                mimeType = "image/png",
                bytesDownloaded = 1024L,
                totalBytes = 1024L,
                state = DownloadState.COMPLETED,
                localUri = "content://downloads/public_downloads/1",
                supportsPauseResume = false,
                timestamp = 300L
            )
        )

        try {
            dm.recoverOrphanedDownloads()
            val updated = repo.downloadsFlow.first().associateBy { it.id }

            assertEquals(DownloadState.PAUSED, updated["dl_resumable"]?.state)
            assertEquals(2048L, updated["dl_resumable"]?.bytesDownloaded)

            assertEquals(DownloadState.FAILED, updated["dl_broken"]?.state)
            assertTrue(updated["dl_broken"]?.failureReason?.contains("Interrupted") == true)

            assertEquals(DownloadState.COMPLETED, updated["dl_done"]?.state)
        } finally {
            resumablePart.delete()
            repo.clearAllDownloads()
        }
    }

    @Test
    fun `adBlockManager concurrent shouldInterceptAndBlock counts accurately and sets matching MIME types`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adBlock = AdBlockManager(context)
        val tabId = "tab_concurrent_test"
        adBlock.resetTabStats(tabId)

        val scriptReq = fakeWebRequest("https://cdn.doubleclick.net/ads/banner.js", isMainFrame = false)
        val xhrReq = fakeWebRequest("https://pagead2.googlesyndication.com/api/track", isMainFrame = false)
        val safeReq = fakeWebRequest("https://example.com/app.js", isMainFrame = false)

        val scriptResp = adBlock.shouldInterceptAndBlock(tabId, false, true, scriptReq, "news.example.com")
        val xhrResp = adBlock.shouldInterceptAndBlock(tabId, false, true, xhrReq, "news.example.com")
        val safeResp = adBlock.shouldInterceptAndBlock(tabId, false, true, safeReq, "news.example.com")

        assertEquals("application/javascript", scriptResp?.mimeType)
        assertEquals("application/json", xhrResp?.mimeType)
        assertNull(safeResp)

        adBlock.resetTabStats(tabId)
        val threadCount = 8
        val iterationsPerThread = 25
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threadCount)

        repeat(threadCount) {
            executor.execute {
                startLatch.await()
                try {
                    repeat(iterationsPerThread) {
                        adBlock.shouldInterceptAndBlock(tabId, false, true, scriptReq, "news.example.com")
                    }
                } finally {
                    doneLatch.countDown()
                }
            }
        }
        startLatch.countDown()
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS))
        executor.shutdown()

        val finalCount = adBlock.tabStats.value[tabId]?.blockedCount ?: 0
        assertEquals(threadCount * iterationsPerThread, finalCount)
    }

    @Test
    fun `room replaceSavedTabs transaction updates open tabs atomically`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BrowserDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.browserDao()
            dao.replaceSavedTabs(
                listOf(
                    TabSessionEntity("t1", "https://google.com", "Google", false, 100, 0, true),
                    TabSessionEntity("t2", "https://youtube.com", "YouTube", true, 110, 1, false)
                )
            )
            assertEquals(2, dao.getSavedTabs().size)

            dao.replaceSavedTabs(
                listOf(TabSessionEntity("t3", "https://drive.google.com", "Drive", true, 100, 0, true))
            )
            val after = dao.getSavedTabs()
            assertEquals(1, after.size)
            assertEquals("t3", after.first().id)

            dao.replaceSavedTabs(emptyList())
            assertTrue(dao.getSavedTabs().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `webViewPool adaptive pool limit and trimMemory protect active tab and cleanup cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Shadows.shadowOf(am).setIsLowRamDevice(true)
        assertEquals(3, BrowserWebViewPool.computeRecommendedPoolLimit(context))

        Shadows.shadowOf(am).setIsLowRamDevice(false)
        val memInfo = ActivityManager.MemoryInfo().apply {
            totalMem = 8L * 1024L * 1024L * 1024L
        }
        Shadows.shadowOf(am).setMemoryInfo(memInfo)
        val normalLimit = BrowserWebViewPool.computeRecommendedPoolLimit(context)
        assertTrue(normalLimit in 3..4)

        val clearedPermTabs = mutableListOf<String>()
        val callbacks = object : WebEngineCallbacks {
            override fun onPageStarted(tabId: String, url: String) {}
            override fun onPageCommitVisible(tabId: String, url: String) {}
            override fun onPageFinished(tabId: String, url: String, title: String) {}
            override fun onProgressChanged(tabId: String, progress: Int) {}
            override fun onTitleChanged(tabId: String, title: String) {}
            override fun onFaviconReceived(tabId: String, favicon: android.graphics.Bitmap) {}
            override fun onNavStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {}
            override fun onNetworkError(tabId: String, kind: NetworkErrorKind, errorCode: Int?, failingUrl: String, message: String) {}
            override fun onSslError(tabId: String, message: String, failingUrl: String) {}
            override fun onHttpsUpgradeFailed(tabId: String, upgradedHttpsUrl: String, originalHttpUrl: String) {}
            override fun onSafeBrowsingHit(tabId: String, url: String, threatLabel: String) {}
            override fun onConfirmExternalScheme(tabId: String, scheme: String, url: String) {}
            override fun onNavigationBlocked(tabId: String, reason: String) {}
            override fun onSitePermissionRequest(tabId: String, originHost: String, permissions: List<String>, request: PermissionRequest) {}
            override fun onSitePermissionCanceled(tabId: String, request: PermissionRequest) {}
            override fun onGeolocationPermissionRequest(tabId: String, origin: String, originHost: String, callback: GeolocationPermissions.Callback) {}
            override fun onGeolocationPermissionCanceled(tabId: String) {}
            override fun onWebViewPermissionContextCleared(tabId: String) { clearedPermTabs.add(tabId) }
            override fun onRendererTerminated(tabId: String, didCrash: Boolean) {}
            override fun onRendererResponsiveStateChanged(tabId: String, isUnresponsive: Boolean) {}
            override fun onDownloadRequested(url: String, userAgent: String, fileName: String, mimeType: String, contentLength: Long, sourceHost: String, isIncognito: Boolean) {}
            override fun onDataUrlDownloadRequested(dataUrl: String, fileName: String, mimeType: String, sourceHost: String, isIncognito: Boolean) {}
            override fun onOpenNewTab(url: String, isIncognito: Boolean) {}
            override fun onPopupBlocked(tabId: String) {}
            override fun onRedirectBlocked(tabId: String, targetUrl: String) {}
            override fun onShowFileChooser(filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: WebChromeClient.FileChooserParams?): Boolean = false
            override fun onEnterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {}
            override fun onExitVideoFullscreen() {}
            override fun onFindResults(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int, isDoneCounting: Boolean) {}
            override fun onLinkLongPressed(tabId: String, target: LinkContextTarget) {}
        }

        val pool = BrowserWebViewPool(context, IncognitoManager(), AdBlockManager(context), callbacks)
        val settings = BrowserSettings()
        val t1 = BrowserTab(id = "tab_1", url = BrowserConstants.HOME_URL)
        val t2 = BrowserTab(id = "tab_2", url = BrowserConstants.HOME_URL)
        val w1 = pool.getOrCreateWebView(t1, settings)
        val w2 = pool.getOrCreateWebView(t2, settings)
        assertNotNull(w1)
        assertNotNull(w2)
        assertTrue(w1.settings.domStorageEnabled)
        assertTrue(w1.settings.useWideViewPort)
        assertFalse(w1.settings.allowFileAccess)
        assertFalse(w1.settings.allowContentAccess)

        // trimMemory protecting tab_1 must keep tab_1 live and evict tab_2
        pool.trimMemory(keepTabId = "tab_1")
        assertNotNull(pool.findWebView("tab_1"))
        assertNull(pool.findWebView("tab_2"))
        assertTrue("tab_2" in clearedPermTabs)

        pool.destroyAll()
    }

    @Test
    fun `tabManager and renderer recovery isolate crashed tab without touching sibling tabs`() {
        val mgr = BrowserTabManager()
        val settings = BrowserSettings()
        val t1 = mgr.openTab("https://example.com", false, settings.desktopModeDefault, 100, 10)!!
        val t2 = mgr.openTab("https://youtube.com", false, settings.desktopModeDefault, 100, 10)!!
        val msgs = RendererTerminationMessages("crashed", "oom", "loop")

        mgr.updateTab(t1.id) {
            RendererRecoveryStateHelper.onRendererTerminated(it, didCrash = true, isActivityForeground = true, msgs)
        }
        val list = mgr.tabs.value
        assertEquals("crashed", list.first { it.id == t1.id }.rendererTerminatedMessage)
        assertNull(list.first { it.id == t2.id }.rendererTerminatedMessage)
        assertEquals(t2.id, mgr.activeTabId.value)
    }

    private fun fakeWebRequest(url: String, isMainFrame: Boolean): WebResourceRequest {
        val uri = Uri.parse(url)
        return object : WebResourceRequest {
            override fun getUrl(): Uri = uri
            override fun isForMainFrame(): Boolean = isMainFrame
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf()
        }
    }
}
