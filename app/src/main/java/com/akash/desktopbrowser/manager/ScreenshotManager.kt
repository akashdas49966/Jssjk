package com.akash.desktopbrowser.manager

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.webkit.WebView
import androidx.core.content.FileProvider
import com.akash.desktopbrowser.model.ScreenshotItem
import com.akash.desktopbrowser.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.min
import kotlin.math.roundToInt

class ScreenshotManager(private val context: Context) {

    private val appContext = context.applicationContext

    private fun legacyScreenshotsDir(): File {
        val picDir = appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: appContext.filesDir
        return File(picDir, FOLDER_NAME).apply { if (!exists()) mkdirs() }
    }

    suspend fun captureVisibleWebView(
        activity: Activity,
        webView: WebView,
        pageTitle: String
    ): Result<ScreenshotItem> = runCatching {
        val width = webView.width
        val height = webView.height
        require(width > 0 && height > 0) { "Webpage view is not laid out yet" }

        val targetScale = if (width > MAX_OUTPUT_WIDTH_PX) {
            MAX_OUTPUT_WIDTH_PX.toFloat() / width.toFloat()
        } else {
            1f
        }
        val outWidth = (width * targetScale).roundToInt().coerceAtLeast(1)
        val outHeight = (height * targetScale).roundToInt().coerceAtLeast(1)

        val bitmap = withContext(Dispatchers.Main) {
            captureViewportBitmap(activity, webView, width, height, outWidth, outHeight)
        }.getOrThrow()

        saveBitmapToPictures(bitmap, pageTitle = pageTitle, isFullPage = false)
    }

    suspend fun captureFullPageWebView(
        activity: Activity,
        webView: WebView,
        pageTitle: String
    ): Result<ScreenshotItem> = runCatching {
        val viewWidth = webView.width
        val viewHeight = webView.height
        require(viewWidth > 0 && viewHeight > 0) { "Webpage view is not laid out yet" }

        val targetScale = if (viewWidth > MAX_OUTPUT_WIDTH_PX) {
            MAX_OUTPUT_WIDTH_PX.toFloat() / viewWidth.toFloat()
        } else {
            1f
        }

        val initialScrollX = withContext(Dispatchers.Main) { webView.scrollX }
        val initialScrollY = withContext(Dispatchers.Main) { webView.scrollY }
        val contentHeightPx = withContext(Dispatchers.Main) {
            @Suppress("DEPRECATION")
            val scaledHeight = (webView.contentHeight * webView.scale).roundToInt()
            scaledHeight.coerceAtLeast(viewHeight)
        }

        val cappedTotalHeightPx = contentHeightPx.coerceAtMost(MAX_FULL_PAGE_HEIGHT_PX)
        val outWidth = (viewWidth * targetScale).roundToInt().coerceAtLeast(1)
        val outHeight = (cappedTotalHeightPx * targetScale).roundToInt().coerceAtLeast(1)

        val stitched = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)

        try {
            var currentTop = 0
            while (currentTop < cappedTotalHeightPx) {
                val remaining = cappedTotalHeightPx - currentTop
                val sliceHeight = min(viewHeight, remaining)
                val scrollTarget = (cappedTotalHeightPx - viewHeight).coerceAtLeast(0).let { maxScroll ->
                    min(currentTop, maxScroll)
                }

                withContext(Dispatchers.Main) {
                    webView.scrollTo(0, scrollTarget)
                }
                delay(90L)

                val sliceW = (viewWidth * targetScale).roundToInt().coerceAtLeast(1)
                val sliceH = (viewHeight * targetScale).roundToInt().coerceAtLeast(1)
                val sliceBitmap = withContext(Dispatchers.Main) {
                    captureViewportBitmap(activity, webView, viewWidth, viewHeight, sliceW, sliceH)
                }.getOrThrow()

                val offsetInSlice = currentTop - scrollTarget
                val srcTop = (offsetInSlice * targetScale).roundToInt().coerceIn(0, sliceBitmap.height - 1)
                val destHeight = (sliceHeight * targetScale).roundToInt().coerceAtLeast(1)
                val srcBottom = (srcTop + destHeight).coerceAtMost(sliceBitmap.height)
                val destTop = (currentTop * targetScale).roundToInt()
                val destBottom = (destTop + (srcBottom - srcTop)).coerceAtMost(stitched.height)

                val srcRect = Rect(0, srcTop, sliceBitmap.width, srcBottom)
                val dstRect = Rect(0, destTop, stitched.width, destBottom)
                canvas.drawBitmap(sliceBitmap, srcRect, dstRect, null)
                sliceBitmap.recycle()

                currentTop += sliceHeight
            }
        } finally {
            withContext(Dispatchers.Main) {
                webView.scrollTo(initialScrollX, initialScrollY)
            }
        }

        saveBitmapToPictures(stitched, pageTitle = pageTitle, isFullPage = true)
    }

    private suspend fun captureViewportBitmap(
        activity: Activity,
        webView: WebView,
        rawWidth: Int,
        rawHeight: Int,
        outWidth: Int,
        outHeight: Int
    ): Result<Bitmap> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val window = activity.window
            val loc = IntArray(2)
            webView.getLocationInWindow(loc)
            val srcRect = Rect(loc[0], loc[1], loc[0] + rawWidth, loc[1] + rawHeight)
            val destBitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            val copyStatus = suspendCancellableCoroutine<Int> { cont ->
                try {
                    PixelCopy.request(
                        window,
                        srcRect,
                        destBitmap,
                        { result -> if (cont.isActive) cont.resume(result) },
                        Handler(Looper.getMainLooper())
                    )
                } catch (_: IllegalArgumentException) {
                    if (cont.isActive) cont.resume(PixelCopy.ERROR_UNKNOWN)
                }
            }
            if (copyStatus == PixelCopy.SUCCESS) {
                return Result.success(destBitmap)
            }
            destBitmap.recycle()
            if (copyStatus == PixelCopy.ERROR_SOURCE_NO_DATA) {
                return Result.failure(IllegalStateException("Screenshot blocked by protected content or unavailable surface"))
            }
        }

        // Software fallback for Android 7.0–7.1 (API 24–25) or non-windowed tests
        return runCatching {
            val fallback = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(fallback)
            val sx = outWidth.toFloat() / rawWidth.toFloat()
            val sy = outHeight.toFloat() / rawHeight.toFloat()
            canvas.scale(sx, sy)
            webView.draw(canvas)
            fallback
        }
    }

    private suspend fun saveBitmapToPictures(
        bitmap: Bitmap,
        pageTitle: String,
        isFullPage: Boolean
    ): ScreenshotItem = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val baseTitle = SecurityUtils.sanitizeFileName(pageTitle.ifBlank { "page" }, "page").take(32)
        val suffix = if (isFullPage) "_full" else ""
        val fileName = "AKASH_${baseTitle}${suffix}_$stamp.png"
        val width = bitmap.width
        val height = bitmap.height
        val createdMs = System.currentTimeMillis()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$FOLDER_NAME"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to create image entry in Pictures/$FOLDER_NAME")

                val writtenOk = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            error("PNG encoding failed")
                        }
                        out.flush()
                    } ?: error("Failed to open image output stream")
                }
                if (writtenOk.isFailure) {
                    resolver.delete(uri, null, null)
                    throw writtenOk.exceptionOrNull()!!
                }
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
                val sizeBytes = queryUriSize(uri)
                ScreenshotItem(
                    uriString = uri.toString(),
                    displayName = fileName,
                    sizeBytes = sizeBytes,
                    width = width,
                    height = height,
                    isFullPage = isFullPage,
                    createdAtMs = createdMs
                )
            } else {
                val dest = File(legacyScreenshotsDir(), fileName)
                dest.outputStream().use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("PNG encoding failed")
                    }
                    out.flush()
                }
                val uri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    dest
                )
                ScreenshotItem(
                    uriString = uri.toString(),
                    displayName = fileName,
                    sizeBytes = dest.length(),
                    width = width,
                    height = height,
                    isFullPage = isFullPage,
                    createdAtMs = createdMs
                )
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun queryUriSize(uri: Uri): Long = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(MediaStore.Images.Media.SIZE),
            null,
            null,
            null
        )?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    suspend fun listScreenshots(limit: Int = 40): List<ScreenshotItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val result = mutableListOf<ScreenshotItem>()
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.Images.Media.DATE_ADDED
            )
            val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            val args = arrayOf("%$FOLDER_NAME%")
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
            runCatching {
                appContext.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    args,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                    val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                    val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                    while (cursor.moveToNext() && result.size < limit) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "screenshot.png"
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                        result.add(
                            ScreenshotItem(
                                uriString = contentUri.toString(),
                                displayName = name,
                                sizeBytes = cursor.getLong(sizeCol),
                                width = cursor.getInt(wCol),
                                height = cursor.getInt(hCol),
                                isFullPage = name.contains("_full_"),
                                createdAtMs = cursor.getLong(dateCol) * 1000L
                            )
                        )
                    }
                }
            }
            result
        } else {
            legacyScreenshotsDir().listFiles()
                ?.filter { it.isFile && it.name.endsWith(".png", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.take(limit)
                ?.map { file ->
                    val uri = FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        file
                    )
                    ScreenshotItem(
                        uriString = uri.toString(),
                        displayName = file.name,
                        sizeBytes = file.length(),
                        isFullPage = file.name.contains("_full_"),
                        createdAtMs = file.lastModified()
                    )
                }
                ?: emptyList()
        }
    }

    suspend fun deleteScreenshot(uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            appContext.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    fun shareScreenshot(item: ScreenshotItem): Boolean {
        return try {
            val uri = Uri.parse(item.uriString)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.displayName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share screenshot").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openScreenshotInGallery(item: ScreenshotItem): Boolean {
        return try {
            val uri = Uri.parse(item.uriString)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/png")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val FOLDER_NAME = "AKASH Browser"
        const val MAX_OUTPUT_WIDTH_PX = 1440
        const val MAX_FULL_PAGE_HEIGHT_PX = 10_000
    }
}
