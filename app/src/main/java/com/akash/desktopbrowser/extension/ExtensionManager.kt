package com.akash.desktopbrowser.extension

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.akash.desktopbrowser.data.BrowserDatabase
import com.akash.desktopbrowser.data.InstalledAddonEntity
import com.akash.desktopbrowser.data.UserscriptEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PendingUserscriptInstall(
    val source: String,
    val metadata: ParsedUserscriptMetadata,
    val updateUrl: String
)

data class FirefoxAddonCatalogItem(
    val id: String,
    val slug: String,
    val name: String,
    val summary: String,
    val version: String,
    val permissions: List<String>,
    val homepageUrl: String,
    val downloadUrl: String = ""
)

class ExtensionManager(private val context: Context) {

    private val dao = BrowserDatabase.getInstance(context).browserDao()
    private val gmStoragePrefs = context.getSharedPreferences("akash_gm_storage", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val requireCacheDir: File
        get() = File(context.filesDir, "userscript_requires").apply { mkdirs() }

    val userscriptsFlow: Flow<List<UserscriptEntity>> = dao.observeUserscripts()
    val installedAddonsFlow: Flow<List<InstalledAddonEntity>> = dao.observeInstalledAddons()

    @Volatile
    private var cachedScripts: List<UserscriptEntity> = emptyList()

    init {
        scope.launch {
            dao.observeUserscripts().collect { scripts ->
                cachedScripts = scripts
            }
        }
    }

    fun isUserscriptUrl(url: String): Boolean {
        val withoutQuery = url.substringBefore('?').substringBefore('#')
        return withoutQuery.endsWith(".user.js", ignoreCase = true)
    }

    suspend fun fetchUserscriptFromUrl(url: String): Result<PendingUserscriptInstall> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AkashDesktopBrowser/2.0")
                    .build()
                val source = httpClient.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code} fetching userscript")
                    res.body?.string() ?: error("Empty userscript response")
                }
                val fallback = Uri.parse(url).lastPathSegment?.removeSuffix(".user.js") ?: "Userscript"
                val meta = UserscriptMetadataParser.parse(source, fallbackName = fallback)
                PendingUserscriptInstall(
                    source = source,
                    metadata = meta,
                    updateUrl = meta.updateUrl.ifBlank { url }
                )
            }
        }

    suspend fun readUserscriptFromUri(uri: Uri): Result<PendingUserscriptInstall> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: error("Unable to open selected userscript file")
                val meta = UserscriptMetadataParser.parse(source)
                PendingUserscriptInstall(
                    source = source,
                    metadata = meta,
                    updateUrl = meta.updateUrl
                )
            }
        }

    fun prepareUserscriptFromCode(source: String): PendingUserscriptInstall {
        val meta = UserscriptMetadataParser.parse(source)
        return PendingUserscriptInstall(
            source = source,
            metadata = meta,
            updateUrl = meta.updateUrl
        )
    }

    suspend fun installUserscript(pending: PendingUserscriptInstall, existingId: String? = null): UserscriptEntity =
        withContext(Dispatchers.IO) {
            val meta = pending.metadata
            meta.requires.forEach { reqUrl ->
                cacheRequiredLibrary(reqUrl)
            }
            val entity = UserscriptEntity(
                id = existingId ?: "us_${UUID.randomUUID()}",
                name = meta.name,
                namespace = meta.namespace,
                version = meta.version,
                description = meta.description,
                source = pending.source,
                enabled = true,
                matches = meta.matches.joinToString("\n"),
                excludes = meta.excludes.joinToString("\n"),
                runAt = meta.runAt,
                grants = meta.grants.joinToString("\n"),
                requires = meta.requires.joinToString("\n"),
                updateUrl = pending.updateUrl,
                installedAt = System.currentTimeMillis()
            )
            dao.upsertUserscript(entity)
            entity
        }

    suspend fun setUserscriptEnabled(script: UserscriptEntity, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            dao.upsertUserscript(script.copy(enabled = enabled))
        }

    suspend fun deleteUserscript(id: String) = withContext(Dispatchers.IO) {
        dao.deleteUserscript(id)
    }

    suspend fun checkForUserscriptUpdates(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val scripts = dao.getAllUserscripts().filter { it.updateUrl.isNotBlank() }
            var updatedCount = 0
            scripts.forEach { script ->
                fetchUserscriptFromUrl(script.updateUrl).onSuccess { candidate ->
                    if (candidate.metadata.version != script.version || candidate.source != script.source) {
                        installUserscript(candidate, existingId = script.id)
                        updatedCount++
                    }
                }
            }
            updatedCount
        }
    }

    fun getMatchingScripts(url: String, runAt: String? = null): List<UserscriptEntity> {
        return cachedScripts.filter { script ->
            script.enabled &&
                (runAt == null || script.runAt == runAt) &&
                UserscriptMetadataParser.matchesUrl(
                    url = url,
                    matches = script.matches.lines().filter { it.isNotBlank() },
                    excludes = script.excludes.lines().filter { it.isNotBlank() }
                )
        }
    }

    fun buildWrappedInjectionJs(script: UserscriptEntity, bridgeToken: String): String {
        val grants = script.grants.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val requiresCode = script.requires.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { url ->
                val f = File(requireCacheDir, "${url.hashCode()}.js")
                if (f.exists()) f.readText() else null
            }
            .joinToString("\n")

        val infoJson = JSONObject().apply {
            put("scriptHandler", "Akash TamperBridge")
            put("version", "2.0.0")
            put(
                "script",
                JSONObject().apply {
                    put("name", script.name)
                    put("namespace", script.namespace)
                    put("version", script.version)
                    put("description", script.description)
                    put("run-at", script.runAt)
                    put("grants", JSONArray(grants.toList()))
                }
            )
        }.toString()

        val idLit = JSONObject.quote(script.id)
        val tokenLit = JSONObject.quote(bridgeToken)
        val usesUnsafe = "unsafeWindow" in grants

        return """
            (function() {
              try {
                var __sid = $idLit;
                var __tok = $tokenLit;
                var GM_info = $infoJson;
                var __cbMap = window.__akashGmCallbacks || (window.__akashGmCallbacks = {});
                var GM_addStyle = function(css) {
                  var s = document.createElement('style');
                  s.textContent = String(css || '');
                  (document.head || document.documentElement).appendChild(s);
                  return s;
                };
                var GM_getValue = function(k, defVal) {
                  if (!window.AkashGmBridge) return defVal;
                  var raw = window.AkashGmBridge.gmGetValue(__tok, __sid, String(k));
                  if (raw === null || raw === undefined || raw === "__AKASH_UNSET__") return defVal;
                  try { return JSON.parse(raw); } catch(e) { return raw; }
                };
                var GM_setValue = function(k, v) {
                  if (!window.AkashGmBridge) return;
                  var serialized = JSON.stringify(v === undefined ? null : v);
                  window.AkashGmBridge.gmSetValue(__tok, __sid, String(k), serialized || "null");
                };
                var GM_deleteValue = function(k) {
                  if (window.AkashGmBridge) window.AkashGmBridge.gmDeleteValue(__tok, __sid, String(k));
                };
                var GM_listValues = function() {
                  if (!window.AkashGmBridge) return [];
                  try { return JSON.parse(window.AkashGmBridge.gmListValues(__tok, __sid)); } catch(e) { return []; }
                };
                var GM_openInTab = function(url, openInBg) {
                  if (window.AkashGmBridge) window.AkashGmBridge.gmOpenInTab(__tok, __sid, String(url), !!openInBg);
                };
                var GM_setClipboard = function(text) {
                  if (window.AkashGmBridge) window.AkashGmBridge.gmSetClipboard(__tok, __sid, String(text || ''));
                };
                var GM_notification = function(detailsOrText, title) {
                  if (!window.AkashGmBridge) return;
                  var text = typeof detailsOrText === 'string' ? detailsOrText : (detailsOrText && detailsOrText.text) || '';
                  var hdr = title || (typeof detailsOrText === 'object' && detailsOrText && detailsOrText.title) || GM_info.script.name;
                  window.AkashGmBridge.gmNotification(__tok, __sid, String(hdr), String(text));
                };
                var GM_xmlhttpRequest = function(details) {
                  if (!window.AkashGmBridge || !details || !details.url) return;
                  var reqId = 'xhr_' + Math.random().toString(36).slice(2);
                  __cbMap[reqId] = details;
                  window.AkashGmBridge.gmXmlHttpRequest(__tok, __sid, reqId, JSON.stringify({
                    url: details.url,
                    method: details.method || 'GET',
                    headers: details.headers || {},
                    data: details.data || null
                  }));
                };
                var unsafeWindow = ${if (usesUnsafe) "window" else "Object.create(window)"};
                var window = unsafeWindow;
                $requiresCode
                ${script.source}
              } catch (err) {
                console.error('[AKASH Userscript Error]', err);
              }
            })();
        """.trimIndent()
    }

    fun attachGmBridge(
        webView: WebView,
        bridgeToken: String,
        onOpenTab: (String) -> Unit,
        onNotify: (String) -> Unit
    ) {
        webView.addJavascriptInterface(
            AkashGmJsBridge(
                context = context,
                webView = webView,
                expectedToken = bridgeToken,
                httpClient = httpClient,
                prefs = gmStoragePrefs,
                mainHandler = mainHandler,
                onOpenTab = onOpenTab,
                onNotify = onNotify,
                scriptLookup = { sid -> cachedScripts.firstOrNull { it.id == sid } }
            ),
            "AkashGmBridge"
        )
    }

    // --- Firefox Add-ons (AMO API & catalog) ---

    fun getCuratedFirefoxAddons(): List<FirefoxAddonCatalogItem> = listOf(
        FirefoxAddonCatalogItem(
            id = "uBlock0@raymondhill.net",
            slug = "ublock-origin",
            name = "uBlock Origin",
            summary = "Efficient wide-spectrum content blocker powered by EasyList, EasyPrivacy, and custom filters.",
            version = "1.61.2",
            permissions = listOf("Access your data for all websites", "Block network requests", "Access browser tabs"),
            homepageUrl = "https://addons.mozilla.org/en-US/android/addon/ublock-origin/"
        ),
        FirefoxAddonCatalogItem(
            id = "addon@darkreader.org",
            slug = "darkreader",
            name = "Dark Reader",
            summary = "Dark mode for every website with brightness, contrast, and sepia controls.",
            version = "4.9.96",
            permissions = listOf("Access your data for all websites", "Input data to the clipboard"),
            homepageUrl = "https://addons.mozilla.org/en-US/android/addon/darkreader/"
        ),
        FirefoxAddonCatalogItem(
            id = "{446900e4-71c2-419f-a6a7-df9c091e268b}",
            slug = "bitwarden-password-manager",
            name = "Bitwarden Password Manager",
            summary = "Free and open-source password manager with encrypted vault sync.",
            version = "2025.2.0",
            permissions = listOf("Access your data for all websites", "Access browser tabs", "Modify clipboard"),
            homepageUrl = "https://addons.mozilla.org/en-US/android/addon/bitwarden-password-manager/"
        ),
        FirefoxAddonCatalogItem(
            id = "jid1-MnnxcxisBPnSXQ@jetpack",
            slug = "privacy-badger17",
            name = "Privacy Badger",
            summary = "Automatically learns to block invisible trackers and spying scripts.",
            version = "2024.7.17",
            permissions = listOf("Access your data for all websites", "Access browser tabs"),
            homepageUrl = "https://addons.mozilla.org/en-US/android/addon/privacy-badger17/"
        ),
        FirefoxAddonCatalogItem(
            id = "sponsorBlocker@ajay.app",
            slug = "sponsorblock",
            name = "SponsorBlock for YouTube",
            summary = "Skip sponsored segments, intros, and reminders in YouTube videos.",
            version = "5.10",
            permissions = listOf("Access your data for youtube.com", "Store local settings"),
            homepageUrl = "https://addons.mozilla.org/en-US/android/addon/sponsorblock/"
        )
    )

    suspend fun searchMozillaAddons(query: String): Result<List<FirefoxAddonCatalogItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = query.trim()
                if (clean.isEmpty()) return@runCatching getCuratedFirefoxAddons()
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val url = "https://addons.mozilla.org/api/v5/addons/search/?q=$encoded&app=android&type=extension&page_size=12"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AkashDesktopBrowser/2.0")
                    .build()
                val jsonText = httpClient.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) error("AMO API HTTP ${res.code}")
                    res.body?.string() ?: error("Empty AMO response")
                }
                val root = JSONObject(jsonText)
                val results = root.optJSONArray("results") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i) ?: continue
                        val guid = item.optString("guid").ifBlank { item.optString("slug") }
                        val name = extractLocalizedString(item.opt("name"), item.optString("slug"))
                        val summary = extractLocalizedString(item.opt("summary"), "")
                        val currentVer = item.optJSONObject("current_version")
                        val version = currentVer?.optString("version").orEmpty().ifBlank { "1.0" }
                        val fileObj = currentVer?.optJSONObject("file")
                        val permsArr = fileObj?.optJSONArray("permissions")
                        val perms = buildList {
                            if (permsArr != null) {
                                for (p in 0 until permsArr.length()) {
                                    add(permsArr.optString(p))
                                }
                            }
                        }
                        add(
                            FirefoxAddonCatalogItem(
                                id = guid,
                                slug = item.optString("slug"),
                                name = name,
                                summary = summary,
                                version = version,
                                permissions = perms.ifEmpty { listOf("Standard WebExtension API access") },
                                homepageUrl = item.optString("url"),
                                downloadUrl = fileObj?.optString("url").orEmpty()
                            )
                        )
                    }
                }
            }
        }

    suspend fun installFirefoxAddon(item: FirefoxAddonCatalogItem) = withContext(Dispatchers.IO) {
        dao.upsertInstalledAddon(
            InstalledAddonEntity(
                id = item.id,
                slug = item.slug,
                name = item.name,
                summary = item.summary,
                version = item.version,
                permissionsText = item.permissions.joinToString("\n"),
                homepageUrl = item.homepageUrl,
                enabled = true,
                installedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setAddonEnabled(addon: InstalledAddonEntity, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            dao.upsertInstalledAddon(addon.copy(enabled = enabled))
        }

    suspend fun uninstallAddon(id: String) = withContext(Dispatchers.IO) {
        dao.deleteInstalledAddon(id)
    }

    private fun extractLocalizedString(raw: Any?, fallback: String): String {
        return when (raw) {
            is String -> raw
            is JSONObject -> raw.optString("en-US")
                .ifBlank {
                    val keys = raw.keys()
                    if (keys.hasNext()) raw.optString(keys.next()) else ""
                }
                .ifBlank { fallback }
            else -> fallback
        }
    }

    private fun cacheRequiredLibrary(url: String) {
        try {
            val out = File(requireCacheDir, "${url.hashCode()}.js")
            if (out.exists() && out.length() > 0L) return
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    res.body?.string()?.let { out.writeText(it) }
                }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val CHROME_EXTENSION_NOTICE =
            "Chrome Web Store extensions (.crx) are not supported on Android System WebView. Use the Firefox add-on version or install a Tampermonkey-compatible userscript (.user.js)."
    }
}

private class AkashGmJsBridge(
    private val context: Context,
    private val webView: WebView,
    private val expectedToken: String,
    private val httpClient: OkHttpClient,
    private val prefs: android.content.SharedPreferences,
    private val mainHandler: Handler,
    private val onOpenTab: (String) -> Unit,
    private val onNotify: (String) -> Unit,
    private val scriptLookup: (String) -> UserscriptEntity?
) {

    private fun isAuthorized(token: String, scriptId: String, requiredGrant: String? = null): Boolean {
        if (token != expectedToken) return false
        val script = scriptLookup(scriptId) ?: return false
        if (!script.enabled) return false
        if (requiredGrant == null) return true
        val grants = script.grants.lines().map { it.trim() }.toSet()
        return grants.isEmpty() || requiredGrant in grants
    }

    @JavascriptInterface
    fun gmGetValue(token: String, scriptId: String, key: String): String {
        if (!isAuthorized(token, scriptId, "GM_getValue")) return "__AKASH_UNSET__"
        return prefs.getString("${scriptId}::$key", "__AKASH_UNSET__") ?: "__AKASH_UNSET__"
    }

    @JavascriptInterface
    fun gmSetValue(token: String, scriptId: String, key: String, serializedValue: String) {
        if (!isAuthorized(token, scriptId, "GM_setValue")) return
        prefs.edit().putString("${scriptId}::$key", serializedValue).apply()
    }

    @JavascriptInterface
    fun gmDeleteValue(token: String, scriptId: String, key: String) {
        if (!isAuthorized(token, scriptId, "GM_deleteValue")) return
        prefs.edit().remove("${scriptId}::$key").apply()
    }

    @JavascriptInterface
    fun gmListValues(token: String, scriptId: String): String {
        if (!isAuthorized(token, scriptId, "GM_listValues")) return "[]"
        val prefix = "${scriptId}::"
        val keys = prefs.all.keys.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }
        return JSONArray(keys).toString()
    }

    @JavascriptInterface
    fun gmOpenInTab(token: String, scriptId: String, url: String, @Suppress("UNUSED_PARAMETER") inBackground: Boolean) {
        if (!isAuthorized(token, scriptId, "GM_openInTab")) return
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
            mainHandler.post { onOpenTab(url) }
        }
    }

    @JavascriptInterface
    fun gmSetClipboard(token: String, scriptId: String, text: String) {
        if (!isAuthorized(token, scriptId, "GM_setClipboard")) return
        mainHandler.post {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Userscript Clipboard", text))
        }
    }

    @JavascriptInterface
    fun gmNotification(token: String, scriptId: String, title: String, text: String) {
        if (!isAuthorized(token, scriptId, "GM_notification")) return
        mainHandler.post { onNotify("$title: $text") }
    }

    @JavascriptInterface
    fun gmXmlHttpRequest(token: String, scriptId: String, reqId: String, detailsJson: String) {
        if (!isAuthorized(token, scriptId, "GM_xmlhttpRequest")) return
        Thread {
            try {
                val obj = JSONObject(detailsJson)
                val targetUrl = obj.getString("url")
                if (!targetUrl.startsWith("http://", true) && !targetUrl.startsWith("https://", true)) {
                    return@Thread
                }
                val method = obj.optString("method", "GET").uppercase()
                val headersObj = obj.optJSONObject("headers")
                val dataStr = if (obj.isNull("data")) null else obj.optString("data")

                val builder = Request.Builder().url(targetUrl)
                if (headersObj != null) {
                    val keys = headersObj.keys()
                    while (keys.hasNext()) {
                        val h = keys.next()
                        builder.header(h, headersObj.optString(h))
                    }
                }
                val body = if (method == "POST" || method == "PUT" || method == "PATCH") {
                    (dataStr ?: "").toRequestBody("text/plain; charset=utf-8".toMediaTypeOrNull())
                } else null
                builder.method(method, body)

                httpClient.newCall(builder.build()).execute().use { res ->
                    val respText = res.body?.string().orEmpty()
                    val payload = JSONObject().apply {
                        put("status", res.code)
                        put("statusText", res.message)
                        put("responseText", respText)
                        put("finalUrl", res.request.url.toString())
                    }.toString()

                    val dispatchJs = """
                        (function() {
                          var map = window.__akashGmCallbacks;
                          if (map && map[${JSONObject.quote(reqId)}]) {
                            var d = map[${JSONObject.quote(reqId)}];
                            delete map[${JSONObject.quote(reqId)}];
                            if (typeof d.onload === 'function') d.onload($payload);
                          }
                        })();
                    """.trimIndent()
                    mainHandler.post { webView.evaluateJavascript(dispatchJs, null) }
                }
            } catch (e: Exception) {
                val errPayload = JSONObject().apply {
                    put("error", e.message ?: "Request failed")
                }.toString()
                val dispatchJs = """
                    (function() {
                      var map = window.__akashGmCallbacks;
                      if (map && map[${JSONObject.quote(reqId)}]) {
                        var d = map[${JSONObject.quote(reqId)}];
                        delete map[${JSONObject.quote(reqId)}];
                        if (typeof d.onerror === 'function') d.onerror($errPayload);
                      }
                    })();
                """.trimIndent()
                mainHandler.post { webView.evaluateJavascript(dispatchJs, null) }
            }
        }.start()
    }
}
