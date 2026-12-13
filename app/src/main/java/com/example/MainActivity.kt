package com.example

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.akash.desktopbrowser.data.ProjectExportRepository
import com.akash.desktopbrowser.ui.screens.BrowserScreen
import com.akash.desktopbrowser.viewmodel.BrowserViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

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
        enableEdgeToEdge()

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
                onVoiceSearch = { launchVoiceSearch() },
                onRequestExportZip = {
                    exportZipDocumentLauncher.launch(ProjectExportRepository.EXPORT_ZIP_FILE_NAME)
                },
                onShareExportZip = { file -> shareProjectZip(file) },
                onOpenCompiledApk = { file -> openApkFile(file) }
            )
        }

        handleExternalIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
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

    private fun handleExternalIntent(incoming: Intent?) {
        val dataUrl = incoming?.dataString ?: return
        if (dataUrl.startsWith("http://", ignoreCase = true) ||
            dataUrl.startsWith("https://", ignoreCase = true)
        ) {
            viewModel.openNewTab(url = dataUrl, isIncognito = false)
        }
    }

    private fun launchVoiceSearch() {
        try {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH
                )
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search in AKASH Desktop Browser")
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
        applySystemBarsFullscreen(false)
    }

    @Suppress("DEPRECATION")
    private fun applySystemBarsFullscreen(fullscreen: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = window.insetsController ?: return
            if (fullscreen) {
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            }
        } else {
            window.decorView.systemUiVisibility = if (fullscreen) {
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            } else {
                View.SYSTEM_UI_FLAG_VISIBLE
            }
        }
    }
}
