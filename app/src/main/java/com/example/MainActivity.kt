package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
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
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.ActionMode
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.akash.desktopbrowser.data.ProjectExportRepository
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.ui.screens.BrowserScreen
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isWindowFullscreen = false
    private var isVideoFullscreen = false
    private var isInPictureInPictureState by mutableStateOf(false)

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
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(uris)
        }
    }

    private val openUserscriptLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.installUserscriptFromUri(uri)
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

    private val exportZipDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.handleZipSavedToUri(uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdgeTheme(dark = false)
        viewModel.warmUpWebView()

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_EXPAND)
        }
        ContextCompat.registerReceiver(this, pipActionReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        viewModel.pendingFileChooserAction = { callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams? ->
            try {
                viewModel.pendingFileChooserCallback?.onReceiveValue(null)
                viewModel.pendingFileChooserCallback = callback
                val chooserIntent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                fileChooserLauncher.launch(chooserIntent)
                true
            } catch (_: Exception) {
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
                onPickUserscriptFile = {
                    openUserscriptLauncher.launch(
                        arrayOf("application/javascript", "text/javascript", "text/plain", "*/*")
                    )
                },
                onMinimizeWindow = { moveTaskToBack(true) },
                onEnterPipMode = { enterPipWindow() },
                onSetImmersiveFullscreen = { enabled ->
                    isWindowFullscreen = enabled
                    applySystemBarsFullscreen(isWindowFullscreen || isVideoFullscreen)
                },
                onExitApp = { finishAndRemoveTask() },
                onRequestExportZip = {
                    exportZipDocumentLauncher.launch(ProjectExportRepository.EXPORT_ZIP_FILE_NAME)
                },
                onShareExportZip = { file -> shareProjectZip(file) },
                onOpenCompiledApk = { file -> openApkFile(file) },
                onEffectiveThemeChanged = { dark -> applyEdgeToEdgeTheme(dark) }
            )
        }

        handleExternalIntent(intent)
    }

    override fun onDestroy() {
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
        viewModel.onActivityResumed()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            viewModel.onTrimMemory()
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
        val uri = incoming?.data ?: return
        val dataUrl = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()
        when {
            dataUrl.endsWith(".user.js", ignoreCase = true) &&
                (scheme == "http" || scheme == "https") -> {
                viewModel.installUserscriptFromUrl(dataUrl)
            }
            scheme == "content" || scheme == "file" -> {
                viewModel.installUserscriptFromUri(uri)
            }
            scheme == "http" || scheme == "https" -> {
                viewModel.openNewTab(url = dataUrl, isIncognito = false)
            }
        }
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

    private fun shareProjectZip(file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, ProjectExportRepository.EXPORT_ZIP_FILE_NAME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Export AKASH Desktop Browser Project ZIP"))
        } catch (_: Exception) {
        }
    }

    private fun openApkFile(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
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
        customViewCallback?.onCustomViewHidden()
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

    companion object {
        private const val MENU_ID_SEARCH_WITH_ENGINE = 0x51A01
        private const val ACTION_PIP_PLAY_PAUSE = "com.akash.desktopbrowser.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_EXPAND = "com.akash.desktopbrowser.PIP_EXPAND"
    }
}
