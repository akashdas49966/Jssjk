package com.example

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.ActionMode
import androidx.core.app.ActivityCompat
import android.view.View
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.akash.desktopbrowser.manager.BrowserDownloadManager
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.screens.BrowserScreen
import com.akash.desktopbrowser.viewmodel.BrowserModal
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import com.akash.desktopbrowser.viewmodel.SitePermissionLifecycleHelper
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isWindowFullscreen = false
    private var isVideoFullscreen = false
    private var isInPictureInPictureState by mutableStateOf(false)

    private data class RuntimePermRequest(
        val permissions: List<String>,
        val onResult: (Boolean) -> Unit
    )

    private val runtimePermissionQueue = ArrayDeque<RuntimePermRequest>()
    private var activeRuntimePermission: RuntimePermRequest? = null

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> {
                    val tabId = viewModel.activeTab.value?.id ?: return
                    viewModel.webViewPool.evaluateInTab(
                        tabId,
                        "(function(){var m=document.querySelector('video,audio');if(m){if(m.paused)m.play();else m.pause();}})();"
                    )
                }
                ACTION_PIP_EXPAND -> {
                    val expandIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(expandIntent)
                }
            }
        }
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = viewModel.pendingFileChooserCallback
        viewModel.pendingFileChooserCallback = null
        if (callback != null) {
            val uris = parseFileChooserUris(result.resultCode, result.data)
            callback.onReceiveValue(uris)
        }
    }

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.navigateFromAddressBar(spoken)
            }
        }
    }

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val active = activeRuntimePermission
        activeRuntimePermission = null

        if (grants.isEmpty()) {
            active?.onResult?.invoke(false)
            dispatchNextRuntimePermission()
            return@registerForActivityResult
        }

        val overallGranted = SitePermissionLifecycleHelper.evaluateRuntimePermissionsResult(
            requestedPermissions = active?.permissions.orEmpty(),
            grantResults = grants,
            alreadyGrantedLookup = { perm ->
                ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
            }
        )

        val locationGranted = SitePermissionLifecycleHelper.isLocationSatisfied(
            hasFine = grants[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
            hasCoarse = grants[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )

        val deniedPermLabels = mutableListOf<String>()
        val permanentlyDenied = viewModel.permanentlyDeniedPermissions.value.toMutableSet()
        grants.forEach { (perm, granted) ->
            val isLocPerm = perm == android.Manifest.permission.ACCESS_FINE_LOCATION ||
                perm == android.Manifest.permission.ACCESS_COARSE_LOCATION
            if (granted || (isLocPerm && locationGranted)) {
                permanentlyDenied.remove(perm)
                if (isLocPerm) {
                    permanentlyDenied.remove(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    permanentlyDenied.remove(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            } else if (!ActivityCompat.shouldShowRequestPermissionRationale(this, perm)) {
                permanentlyDenied.add(perm)
                if (perm != android.Manifest.permission.POST_NOTIFICATIONS) {
                    deniedPermLabels.add(
                        when (perm) {
                            android.Manifest.permission.CAMERA -> "Camera"
                            android.Manifest.permission.RECORD_AUDIO -> "Microphone"
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION -> "Location"
                            else -> perm.substringAfterLast('.')
                        }
                    )
                }
            }
        }
        viewModel.updatePermanentlyDeniedPermissions(permanentlyDenied)
        if (deniedPermLabels.isNotEmpty()) {
            viewModel.promptPermanentPermissionSettings(deniedPermLabels.distinct().joinToString(" & "))
        }
        active?.onResult?.invoke(overallGranted)
        dispatchNextRuntimePermission()
    }

    private val roleRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.updateDefaultBrowserStatus(checkIsDefaultBrowser())
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.applyLocalWallpaperUri(uri)
        }
    }

    private val importBookmarksLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = readTextSafely(uri, maxBytes = 4 * 1024 * 1024)
            if (content != null) {
                viewModel.importBookmarksFromText(content)
            } else {
                viewModel.showToastMessage("Could not read selected bookmarks file")
            }
        }
    }

    private val exportBookmarksLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            val html = viewModel.exportBookmarksHtml()
            val ok = writeTextSafely(uri, html)
            viewModel.showToastMessage(
                if (ok) "Bookmarks exported successfully" else "Failed to export bookmarks"
            )
        }
    }

    private val backupSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = viewModel.exportSettingsBackupJson()
            val ok = writeTextSafely(uri, json)
            viewModel.showToastMessage(
                if (ok) "Browser backup exported" else "Failed to export backup"
            )
        }
    }

    private val restoreSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = readTextSafely(uri, maxBytes = 6 * 1024 * 1024)
            if (json != null) {
                viewModel.restoreSettingsFromJson(json)
            } else {
                viewModel.showToastMessage("Could not read backup file")
            }
        }
    }

    private val importUserscriptLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val script = readTextSafely(uri, maxBytes = SecurityUtils.MAX_USERSCRIPT_BYTES)
            if (script != null) {
                viewModel.saveUserscript(existingId = null, rawSource = script, enabled = true)
            } else {
                viewModel.showToastMessage("UserScript file is unreadable or exceeds 2 MB limit")
            }
        }
    }

    private val exportHudConfigLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = viewModel.exportHudConfigJson()
            val ok = writeTextSafely(uri, json)
            viewModel.showToastMessage(
                if (ok) "HUD layout JSON exported" else "Failed to export HUD layout JSON"
            )
        }
    }

    private val importHudConfigLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = readTextSafely(uri, maxBytes = 2 * 1024 * 1024)
            if (json != null) {
                viewModel.importHudConfigJson(json)
            } else {
                viewModel.showToastMessage("Could not read selected HUD config file")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdgeTheme(dark = false)
        viewModel.warmUpWebView()

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_EXPAND)
        }
        ContextCompat.registerReceiver(this, pipActionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.isAppLocked,
                    viewModel.requiresIncognitoUnlock,
                    viewModel.activeTab
                ) { appLocked, incogLocked, activeTab ->
                    BrowserViewModel.shouldUseSecureWindow(
                        isAppLocked = appLocked,
                        requiresIncognitoUnlock = incogLocked,
                        activeTabIsIncognito = activeTab?.isIncognito == true
                    )
                }.collect { shouldSecure ->
                    updateSecureWindowFlag(shouldSecure)
                }
            }
        }

        viewModel.onRequestAndroidPermissions = { permissions, onResult ->
            runtimePermissionQueue.addLast(RuntimePermRequest(permissions, onResult))
            dispatchNextRuntimePermission()
        }

        viewModel.onRequestBiometricUnlock = { title, subtitle, onResult ->
            authenticateWithBiometrics(title, subtitle, onResult)
        }

        viewModel.pendingFileChooserAction = { callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams? ->
            try {
                runCatching { viewModel.pendingFileChooserCallback?.onReceiveValue(null) }
                viewModel.pendingFileChooserCallback = callback
                val allowMultiple = params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                val chooserIntent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                if (allowMultiple) {
                    chooserIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                fileChooserLauncher.launch(chooserIntent)
                true
            } catch (_: Exception) {
                runCatching { viewModel.pendingFileChooserCallback?.onReceiveValue(null) }
                viewModel.pendingFileChooserCallback = null
                false
            }
        }

        viewModel.onEnterFullscreenAction = { view, callback ->
            enterVideoFullscreen(view, callback)
        }
        viewModel.onExitFullscreenAction = {
            exitVideoFullscreen()
        }

        setContent {
            BrowserScreen(
                viewModel = viewModel,
                isInPictureInPicture = isInPictureInPictureState,
                onVoiceSearch = { launchVoiceSearch() },
                onMinimizeWindow = { moveTaskToBack(true) },
                onEnterPipMode = { enterPipWindow() },
                onSetImmersiveFullscreen = { enabled ->
                    isWindowFullscreen = enabled
                    applySystemBarsFullscreen(isWindowFullscreen || isVideoFullscreen)
                },
                onExitApp = {
                    viewModel.performClearOnExitIfEnabled()
                    finishAndRemoveTask()
                },
                onEffectiveThemeChanged = { dark -> applyEdgeToEdgeTheme(dark) },
                onSharePage = { title, url -> sharePage(title, url) },
                onCopyLink = { text -> copyToClipboard(text) },
                onPrintPage = { tabId, title -> printWebPage(tabId, title) },
                onOpenExternalApp = { url -> openWithExternalApp(url) },
                onPickWallpaperImage = {
                    runCatching {
                        pickWallpaperLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }.onFailure {
                        viewModel.showToastMessage("Photo picker unavailable on this device")
                    }
                },
                onImportBookmarks = {
                    importBookmarksLauncher.launch(arrayOf("text/html", "application/json", "text/plain"))
                },
                onExportBookmarks = {
                    exportBookmarksLauncher.launch("akash_bookmarks.html")
                },
                onBackupSettings = {
                    backupSettingsLauncher.launch("akash_browser_backup.json")
                },
                onRestoreSettings = {
                    restoreSettingsLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                onImportUserscript = {
                    importUserscriptLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/plain"))
                },
                onCaptureVisibleScreenshot = { viewModel.captureVisibleScreenshot(this@MainActivity) },
                onCaptureFullPageScreenshot = { viewModel.captureFullPageScreenshot(this@MainActivity) },
                onOpenAppSystemSettings = { openAppSystemSettings() },
                onOpenAppNotificationSettings = { openAppNotificationSettings() },
                onRequestDefaultBrowser = { requestDefaultBrowserRole() },
                onOpenAutofillSettings = { openAutofillSettings() },
                onExportHudConfig = { exportHudConfigLauncher.launch("akash_hud_layout.json") },
                onImportHudConfig = { importHudConfigLauncher.launch(arrayOf("application/json", "text/plain")) }
            )
        }

        handleExternalIntent(intent)
    }

    private fun dispatchNextRuntimePermission() {
        if (activeRuntimePermission != null) return
        while (runtimePermissionQueue.isNotEmpty()) {
            val next = runtimePermissionQueue.removeFirst()
            val locationRequested = next.permissions.any {
                it == android.Manifest.permission.ACCESS_FINE_LOCATION ||
                    it == android.Manifest.permission.ACCESS_COARSE_LOCATION
            }
            val hasFine = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val locationSatisfied = !locationRequested || SitePermissionLifecycleHelper.isLocationSatisfied(
                hasFine = hasFine,
                hasCoarse = hasCoarse
            )
            val missingNonLocation = next.permissions.filter { perm ->
                perm != android.Manifest.permission.ACCESS_FINE_LOCATION &&
                    perm != android.Manifest.permission.ACCESS_COARSE_LOCATION &&
                    ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
            }
            val missing = buildList {
                addAll(missingNonLocation)
                if (!locationSatisfied) {
                    if (!hasFine) add(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    if (!hasCoarse) add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }.distinct()

            if (missing.isEmpty()) {
                next.onResult(true)
            } else {
                activeRuntimePermission = next
                runCatching {
                    runtimePermissionsLauncher.launch(missing.toTypedArray())
                }.onFailure {
                    activeRuntimePermission = null
                    next.onResult(false)
                }
                return
            }
        }
    }

    override fun onDestroy() {
        if (isVideoFullscreen) {
            exitVideoFullscreen()
        }
        if (isFinishing) {
            runCatching { viewModel.pendingFileChooserCallback?.onReceiveValue(null) }
            viewModel.pendingFileChooserCallback = null
            activeRuntimePermission?.onResult?.invoke(false)
            activeRuntimePermission = null
            while (runtimePermissionQueue.isNotEmpty()) {
                runtimePermissionQueue.removeFirst().onResult(false)
            }
            viewModel.performClearOnExitIfEnabled()
        }
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPictureInPictureState = isInPictureInPictureMode
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val dpWidth = newConfig.screenWidthDp
        if (dpWidth > 0) {
            viewModel.onSystemWindowMetricsChanged(dpWidth, isInPictureInPictureState)
        }
    }

    override fun onActionModeStarted(mode: ActionMode?) {
        super.onActionModeStarted(mode)
        if (mode != null && viewModel.activeTab.value?.url != BrowserConstants.HOME_URL) {
            val engineName = viewModel.settings.value.searchEngine.displayName
            val label = getString(R.string.search_selected_text_action, engineName)
            val menu = mode.menu
            if (menu != null && menu.findItem(MENU_ID_SEARCH_WITH_ENGINE) == null) {
                menu.add(0, MENU_ID_SEARCH_WITH_ENGINE, 0, label)
                    .setOnMenuItemClickListener {
                        viewModel.searchCurrentWebViewSelection()
                        mode.finish()
                        true
                    }
            }
        }
    }

    override fun onPause() {
        viewModel.onActivityPaused()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.updateDefaultBrowserStatus(checkIsDefaultBrowser())
        viewModel.onActivityResumed()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            viewModel.onTrimMemory()
        }
    }

    private fun updateSecureWindowFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun authenticateWithBiometrics(
        title: String,
        subtitle: String,
        onResult: (Boolean) -> Unit
    ) {
        val manager = BiometricManager.from(this)
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

        val canAuth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(authenticators)
        } else {
            @Suppress("DEPRECATION")
            manager.canAuthenticate()
        }

        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val hasDeviceSecurity = keyguard?.isDeviceSecure == true

        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS && !hasDeviceSecurity) {
            Toast.makeText(
                this,
                "Set a device screen lock or biometric in Android Settings to enforce App Lock.",
                Toast.LENGTH_SHORT
            ).show()
            onResult(true)
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        Toast.makeText(this@MainActivity, errString, Toast.LENGTH_SHORT).show()
                    }
                    onResult(false)
                }

                override fun onAuthenticationFailed() {
                    // System keeps prompt open for retry
                }
            }
        )

        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(authenticators)
        } else {
            @Suppress("DEPRECATION")
            infoBuilder.setDeviceCredentialAllowed(true)
        }

        runCatching {
            prompt.authenticate(infoBuilder.build())
        }.onFailure {
            onResult(false)
        }
    }

    private fun applyEdgeToEdgeTheme(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = if (dark) {
                SystemBarStyle.dark(transparent)
            } else {
                SystemBarStyle.light(transparent, transparent)
            },
            navigationBarStyle = if (dark) {
                SystemBarStyle.dark(transparent)
            } else {
                SystemBarStyle.light(transparent, transparent)
            }
        )
    }

    @SuppressLint("NewApi")
    private fun enterPipWindow() {
        val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        if (!supported) {
            Toast.makeText(this, getString(R.string.pip_not_supported), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val playPausePending = PendingIntent.getBroadcast(
                this,
                101,
                Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val expandPending = PendingIntent.getBroadcast(
                this,
                102,
                Intent(ACTION_PIP_EXPAND).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val actions = listOf(
                RemoteAction(
                    Icon.createWithResource(this, android.R.drawable.ic_media_play),
                    getString(R.string.pip_action_play_pause),
                    getString(R.string.pip_action_play_pause),
                    playPausePending
                ),
                RemoteAction(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_view),
                    getString(R.string.pip_action_expand),
                    getString(R.string.pip_action_expand),
                    expandPending
                )
            )

            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setActions(actions)
                .build()
            if (!enterPictureInPictureMode(params)) {
                Toast.makeText(this, getString(R.string.pip_not_supported), Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.pip_not_supported), Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleExternalIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(BrowserDownloadManager.EXTRA_OPEN_DOWNLOADS, false) == true) {
            viewModel.openModal(BrowserModal.DOWNLOADS)
        }
        val uri = incoming?.data ?: return
        val dataUrl = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()

        if (!SecurityUtils.validateIncomingExternalIntentUrl(dataUrl, isUserScriptContentUri = false)) {
            Toast.makeText(this, "Blocked unsafe external URL", Toast.LENGTH_SHORT).show()
            return
        }

        if (scheme == "http" || scheme == "https") {
            viewModel.openNewTab(url = dataUrl, isIncognito = false)
        }
    }

    private fun checkIsDefaultBrowser(): Boolean {
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun requestDefaultBrowserRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                    roleRequestLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                    return
                }
            }
        }
        runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }.onFailure {
            openAppSystemSettings()
        }
    }

    private fun openAutofillSettings() {
        val launched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!launched) {
            runCatching {
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            }.onFailure {
                viewModel.showToastMessage("Open Android System Settings > Passwords & Autofill")
            }
        }
    }

    private fun openAppSystemSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }.onFailure {
            viewModel.showToastMessage("Unable to open App Settings")
        }
    }

    private fun openAppNotificationSettings() {
        val launched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!launched) openAppSystemSettings()
    }

    private fun launchVoiceSearch() {
        try {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH
                )
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "Search with ${viewModel.settings.value.searchEngine.displayName}"
                )
            }
            voiceSearchLauncher.launch(speechIntent)
        } catch (_: Exception) {
        }
    }

    private fun enterVideoFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        exitVideoFullscreen()
        customVideoView = view
        customViewCallback = callback
        isVideoFullscreen = true
        val decor = window.decorView as FrameLayout
        decor.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        applySystemBarsFullscreen(true)
    }

    private fun exitVideoFullscreen() {
        customVideoView?.let { view ->
            val decor = window.decorView as? FrameLayout
            decor?.removeView(view)
        }
        customVideoView = null
        runCatching { customViewCallback?.onCustomViewHidden() }
        customViewCallback = null
        isVideoFullscreen = false
        applySystemBarsFullscreen(isWindowFullscreen)
    }

    private fun applySystemBarsFullscreen(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Akash Browser", text))
    }

    private fun sharePage(title: String, url: String) {
        val cleanUrl = url.trim()
        if (!SecurityUtils.isHttpOrHttpsUrl(cleanUrl)) {
            viewModel.showToastMessage("Only HTTP/HTTPS pages can be shared")
            return
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, if (title.isNotBlank() && title != cleanUrl) "$title\n$cleanUrl" else cleanUrl)
        }
        runCatching {
            startActivity(Intent.createChooser(shareIntent, "Share webpage"))
        }.onFailure {
            viewModel.showToastMessage("No share target available")
        }
    }

    private fun printWebPage(tabId: String, title: String) {
        val webView = viewModel.webViewPool.findWebView(tabId)
        if (webView == null) {
            viewModel.showToastMessage("Webpage view is not ready to print")
            return
        }
        val printManager = getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            viewModel.showToastMessage("Android Print service is unavailable")
            return
        }
        val jobName = "${getString(R.string.app_name)} - ${title.take(40)}"
        val adapter = webView.createPrintDocumentAdapter(jobName)
        runCatching {
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        }.onFailure {
            viewModel.showToastMessage("Unable to open print dialog")
        }
    }

    private fun openWithExternalApp(url: String) {
        val cleanUrl = url.trim()
        if (!SecurityUtils.isHttpOrHttpsUrl(cleanUrl)) {
            viewModel.showToastMessage("Only HTTP/HTTPS URLs can be opened externally")
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        runCatching {
            startActivity(Intent.createChooser(viewIntent, "Open with external app"))
        }.onFailure {
            viewModel.showToastMessage("No external app found for this link")
        }
    }

    private fun readTextSafely(uri: Uri, maxBytes: Int): String? = runCatching {
        contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buf, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }.getOrNull()

    private fun writeTextSafely(uri: Uri, content: String): Boolean = runCatching {
        contentResolver.openOutputStream(uri)?.use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
            true
        } ?: false
    }.getOrDefault(false)

    companion object {
        private const val MENU_ID_SEARCH_WITH_ENGINE = 0x51A01
        private const val ACTION_PIP_PLAY_PAUSE = "com.akash.desktopbrowser.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_EXPAND = "com.akash.desktopbrowser.PIP_EXPAND"

        fun parseFileChooserUris(resultCode: Int, data: Intent?): Array<Uri>? {
            val nativeParsed = runCatching {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            }.getOrNull()
            if (nativeParsed != null && nativeParsed.isNotEmpty()) {
                return nativeParsed
            }
            if (resultCode != RESULT_OK || data == null) return null
            val uris = ArrayList<Uri>()
            val clipData = data.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            }
            if (uris.isEmpty()) {
                data.data?.let { uris.add(it) }
            }
            return if (uris.isNotEmpty()) uris.toTypedArray() else null
        }
    }
}
