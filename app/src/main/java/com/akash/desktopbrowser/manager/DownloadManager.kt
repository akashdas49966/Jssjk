package com.akash.desktopbrowser.manager

import android.Manifest
import android.app.DownloadManager as AndroidDownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.akash.desktopbrowser.data.BrowserRepository
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.security.SecurityUtils
import com.example.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class BrowserDownloadManager(
    private val context: Context,
    private val repository: BrowserRepository
) {
    private val appContext = context.applicationContext
    private val systemDm =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? AndroidDownloadManager

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val liveOverlays = MutableStateFlow<Map<String, DownloadItem>>(emptyMap())

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    val downloadsFlow: Flow<List<DownloadItem>> = combine(
        repository.downloadsFlow,
        liveOverlays
    ) { dbItems, overlays ->
        val merged = dbItems.map { item -> overlays[item.id] ?: item }
        val dbIds = merged.map { it.id }.toSet()
        val extraActive = overlays.values.filter { it.id !in dbIds }
        (extraActive + merged).sortedByDescending { it.timestamp }
    }

    init {
        ensureNotificationChannel()
    }

    private fun partialDir(): File = File(appContext.filesDir, "downloads").apply {
        if (!exists()) mkdirs()
    }

    private fun legacyExternalDownloadsDir(): File {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.filesDir
        return File(base, "AKASH Browser").apply { if (!exists()) mkdirs() }
    }

    suspend fun probeContentLength(url: String, userAgent: String): Long = withContext(Dispatchers.IO) {
        if (!SecurityUtils.isHttpOrHttpsUrl(url)) return@withContext -1L
        try {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", userAgent.ifBlank { BrowserConstants.DESKTOP_USER_AGENT })
                .build()
            probeClient.newCall(req).execute().use { res ->
                res.header("Content-Length")?.toLongOrNull() ?: -1L
            }
        } catch (_: Exception) {
            -1L
        }
    }

    fun isUnmeteredWifiConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun enqueueDownload(
        url: String,
        fileName: String,
        userAgent: String,
        mimeType: String,
        isIncognito: Boolean,
        contentDisposition: String? = null,
        refererUrl: String? = null,
        wifiOnly: Boolean = false,
        notificationsEnabled: Boolean = true
    ): Result<DownloadItem> = runCatching {
        require(SecurityUtils.isHttpOrHttpsUrl(url)) {
            "Blocked download from unsupported URL scheme"
        }
        if (wifiOnly && !isUnmeteredWifiConnected()) {
            error("Wi-Fi only downloads enabled and no Wi-Fi connection is active")
        }

        val resolvedMime = resolveMimeType(fileName, mimeType)
        val rawName = extractFileName(url, contentDisposition, fileName, resolvedMime)
        val existingRecords = runCatching { repository.downloadsFlow.first() }.getOrDefault(emptyList())
        val uniqueName = resolveUniqueFileName(rawName, existingRecords.map { it.fileName })
        val finalMime = resolveMimeType(uniqueName, resolvedMime)
        val host = SecurityUtils.extractHost(url)

        val record = DownloadItem(
            id = UUID.randomUUID().toString(),
            downloadManagerId = -1L,
            fileName = uniqueName,
            url = url,
            mimeType = finalMime,
            bytesDownloaded = 0L,
            totalBytes = -1L,
            speedBytesPerSec = 0L,
            state = DownloadState.DOWNLOADING,
            localUri = "",
            failureReason = "",
            sourceHost = host,
            supportsPauseResume = true,
            timestamp = System.currentTimeMillis()
        )
        repository.saveDownload(record)
        startOrResumeStreamingJob(
            initialItem = record,
            userAgent = userAgent.ifBlank { BrowserConstants.DESKTOP_USER_AGENT },
            refererUrl = refererUrl,
            isIncognito = isIncognito,
            notificationsEnabled = notificationsEnabled,
            isResumeAttempt = false
        )
        record
    }

    suspend fun enqueueDataUrlDownload(
        dataUrl: String,
        fileName: String,
        mimeType: String = "",
        sourceHost: String = "",
        wifiOnly: Boolean = false,
        notificationsEnabled: Boolean = true
    ): Result<DownloadItem> = withContext(Dispatchers.IO) {
        runCatching {
            if (wifiOnly && !isUnmeteredWifiConnected()) {
                error("Wi-Fi only downloads enabled and no Wi-Fi connection is active")
            }
            val decoded = decodeDataUrl(dataUrl, mimeType)
                ?: error("Invalid or oversized data/blob download (max 25 MB)")
            enqueueBytesDownload(
                bytes = decoded.bytes,
                fileName = fileName,
                mimeType = decoded.mimeType,
                sourceUrl = "data:${decoded.mimeType}",
                sourceHost = sourceHost,
                notificationsEnabled = notificationsEnabled
            ).getOrThrow()
        }
    }

    suspend fun enqueueBytesDownload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        sourceUrl: String,
        sourceHost: String,
        notificationsEnabled: Boolean = true
    ): Result<DownloadItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(bytes.isNotEmpty()) { "Downloaded file is empty" }
            require(bytes.size <= SecurityUtils.MAX_IN_MEMORY_DOWNLOAD_BYTES) {
                "Downloaded file exceeds 25 MB limit"
            }
            val id = UUID.randomUUID().toString()
            val resolvedMime = resolveMimeType(fileName, mimeType)
            val cleanedName = extractFileName(
                url = sourceUrl,
                contentDisposition = null,
                fallbackName = fileName,
                mimeType = resolvedMime
            )
            val existingNames = runCatching { repository.downloadsFlow.first() }
                .getOrDefault(emptyList())
                .map { it.fileName }
            val uniqueName = resolveUniqueFileName(cleanedName, existingNames)
            val finalMime = resolveMimeType(uniqueName, resolvedMime)

            val tempFile = File(partialDir(), "$id.part")
            try {
                tempFile.writeBytes(bytes)
                val publishedUri = publishCompletedFile(tempFile, uniqueName, finalMime)
                if (publishedUri == null || !verifyReadableUri(publishedUri)) {
                    error("Could not save downloaded file into Downloads")
                }
                val item = DownloadItem(
                    id = id,
                    downloadManagerId = -1L,
                    fileName = uniqueName,
                    url = sourceUrl.take(256),
                    mimeType = finalMime,
                    bytesDownloaded = bytes.size.toLong(),
                    totalBytes = bytes.size.toLong(),
                    speedBytesPerSec = 0L,
                    state = DownloadState.COMPLETED,
                    localUri = publishedUri.toString(),
                    failureReason = "",
                    sourceHost = sourceHost.lowercase(Locale.ROOT),
                    supportsPauseResume = false,
                    timestamp = System.currentTimeMillis()
                )
                repository.saveDownload(item)
                if (notificationsEnabled) {
                    postCompletedNotification(item)
                }
                item
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    suspend fun recoverOrphanedDownloads() = withContext(Dispatchers.IO) {
        val current = runCatching { repository.downloadsFlow.first() }.getOrDefault(emptyList())
        current.forEach { item ->
            if (item.downloadManagerId < 0L &&
                (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PENDING) &&
                !activeJobs.containsKey(item.id)
            ) {
                val partFile = File(partialDir(), "${item.id}.part")
                if (item.supportsPauseResume && partFile.exists() && partFile.length() > 0L) {
                    repository.saveDownload(
                        item.copy(
                            bytesDownloaded = partFile.length(),
                            speedBytesPerSec = 0L,
                            state = DownloadState.PAUSED,
                            failureReason = ""
                        )
                    )
                } else {
                    runCatching { partFile.delete() }
                    repository.saveDownload(
                        item.copy(
                            speedBytesPerSec = 0L,
                            state = DownloadState.FAILED,
                            failureReason = "Interrupted before completion — tap Retry"
                        )
                    )
                }
            }
        }
    }

    private fun startOrResumeStreamingJob(
        initialItem: DownloadItem,
        userAgent: String,
        refererUrl: String?,
        isIncognito: Boolean,
        notificationsEnabled: Boolean,
        isResumeAttempt: Boolean
    ) {
        activeJobs.remove(initialItem.id)?.cancel()
        val job = downloadScope.launch {
            val partFile = File(partialDir(), "${initialItem.id}.part")
            var currentItem = initialItem
            try {
                val existingBytes = if (isResumeAttempt && partFile.exists()) partFile.length() else 0L
                if (!isResumeAttempt && partFile.exists()) {
                    partFile.delete()
                }

                val reqBuilder = Request.Builder()
                    .url(initialItem.url)
                    .header("User-Agent", userAgent)

                if (!refererUrl.isNullOrBlank() && SecurityUtils.isHttpOrHttpsUrl(refererUrl)) {
                    reqBuilder.header("Referer", refererUrl)
                }
                if (!isIncognito) {
                    runCatching { CookieManager.getInstance().getCookie(initialItem.url) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { cookie -> reqBuilder.header("Cookie", cookie) }
                }
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                updateLiveOverlay(
                    currentItem.copy(
                        state = DownloadState.DOWNLOADING,
                        bytesDownloaded = existingBytes,
                        failureReason = ""
                    )
                )

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        val reason = when (response.code) {
                            401, 403 -> "Access denied (HTTP ${response.code})"
                            404 -> "File not found on server (HTTP 404)"
                            416 -> "Server rejected partial resume range"
                            in 500..599 -> "Server error (HTTP ${response.code})"
                            else -> "Download failed (HTTP ${response.code})"
                        }
                        markFailed(currentItem, reason, notificationsEnabled)
                        return@launch
                    }

                    val body = response.body ?: run {
                        markFailed(currentItem, "Empty response from server", notificationsEnabled)
                        return@launch
                    }

                    val isPartialContent = response.code == 206
                    val acceptRangesHeader = response.header("Accept-Ranges").orEmpty()
                    val supportsResume = acceptRangesHeader.equals("bytes", ignoreCase = true) || isPartialContent
                    val serverDisp = response.header("Content-Disposition")
                    val serverMime = response.header("Content-Type")
                        ?.substringBefore(';')
                        ?.trim()
                        ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }

                    val finalName = if (!isResumeAttempt && !serverDisp.isNullOrBlank()) {
                        val headerName = extractFileName(
                            url = initialItem.url,
                            contentDisposition = serverDisp,
                            fallbackName = initialItem.fileName,
                            mimeType = serverMime ?: initialItem.mimeType
                        )
                        val existingNames = runCatching { repository.downloadsFlow.first() }
                            .getOrDefault(emptyList())
                            .filter { it.id != initialItem.id }
                            .map { it.fileName }
                        resolveUniqueFileName(headerName, existingNames)
                    } else {
                        initialItem.fileName
                    }

                    val finalMime = resolveMimeType(finalName, serverMime ?: initialItem.mimeType)
                    val appendMode = isPartialContent && existingBytes > 0L
                    val contentLength = body.contentLength()
                    val totalBytes = when {
                        isPartialContent -> {
                            val crTotal = parseContentRangeTotal(response.header("Content-Range"))
                            when {
                                crTotal > 0L -> crTotal
                                contentLength > 0L -> existingBytes + contentLength
                                else -> initialItem.totalBytes
                            }
                        }
                        contentLength > 0L -> contentLength
                        else -> initialItem.totalBytes
                    }

                    currentItem = currentItem.copy(
                        fileName = finalName,
                        mimeType = finalMime,
                        totalBytes = totalBytes,
                        supportsPauseResume = supportsResume,
                        bytesDownloaded = if (appendMode) existingBytes else 0L
                    )
                    repository.saveDownload(currentItem)

                    var writtenTotal = if (appendMode) existingBytes else 0L
                    var lastReportTimeMs = System.currentTimeMillis()
                    var lastReportBytes = writtenTotal
                    var lastDbPersistTimeMs = lastReportTimeMs

                    body.byteStream().use { input ->
                        if (appendMode) {
                            RandomAccessFile(partFile, "rw").use { raf ->
                                raf.seek(existingBytes)
                                val buffer = ByteArray(8192)
                                while (true) {
                                    if (!activeJobs.containsKey(initialItem.id)) {
                                        throw CancellationException("Paused or cancelled")
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    raf.write(buffer, 0, read)
                                    writtenTotal += read

                                    val now = System.currentTimeMillis()
                                    val dt = now - lastReportTimeMs
                                    if (dt >= PROGRESS_TICK_MS) {
                                        val speed = ((writtenTotal - lastReportBytes) * 1000L / dt).coerceAtLeast(0L)
                                        currentItem = currentItem.copy(
                                            bytesDownloaded = writtenTotal,
                                            speedBytesPerSec = speed,
                                            state = DownloadState.DOWNLOADING
                                        )
                                        updateLiveOverlay(currentItem)
                                        if (notificationsEnabled) {
                                            postProgressNotification(currentItem)
                                        }
                                        if (now - lastDbPersistTimeMs >= DB_PERSIST_TICK_MS) {
                                            repository.saveDownload(currentItem)
                                            lastDbPersistTimeMs = now
                                        }
                                        lastReportTimeMs = now
                                        lastReportBytes = writtenTotal
                                    }
                                }
                            }
                        } else {
                            FileOutputStream(partFile, false).use { output ->
                                val buffer = ByteArray(8192)
                                while (true) {
                                    if (!activeJobs.containsKey(initialItem.id)) {
                                        throw CancellationException("Paused or cancelled")
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    writtenTotal += read

                                    val now = System.currentTimeMillis()
                                    val dt = now - lastReportTimeMs
                                    if (dt >= PROGRESS_TICK_MS) {
                                        val speed = ((writtenTotal - lastReportBytes) * 1000L / dt).coerceAtLeast(0L)
                                        currentItem = currentItem.copy(
                                            bytesDownloaded = writtenTotal,
                                            speedBytesPerSec = speed,
                                            state = DownloadState.DOWNLOADING
                                        )
                                        updateLiveOverlay(currentItem)
                                        if (notificationsEnabled) {
                                            postProgressNotification(currentItem)
                                        }
                                        if (now - lastDbPersistTimeMs >= DB_PERSIST_TICK_MS) {
                                            repository.saveDownload(currentItem)
                                            lastDbPersistTimeMs = now
                                        }
                                        lastReportTimeMs = now
                                        lastReportBytes = writtenTotal
                                    }
                                }
                                output.flush()
                            }
                        }
                    }

                    // Strict completion check: verify file non-empty and matches known Content-Length
                    if (!partFile.exists() || partFile.length() <= 0L) {
                        markFailed(currentItem, "Downloaded file is empty", notificationsEnabled)
                        return@launch
                    }
                    if (totalBytes > 0L && partFile.length() < totalBytes) {
                        markFailed(
                            currentItem.copy(bytesDownloaded = partFile.length()),
                            "Download incomplete (${partFile.length()} of $totalBytes bytes)",
                            notificationsEnabled
                        )
                        return@launch
                    }

                    val publishedUri = publishCompletedFile(partFile, finalName, finalMime)
                    if (publishedUri == null || !verifyReadableUri(publishedUri)) {
                        markFailed(
                            currentItem.copy(bytesDownloaded = partFile.length()),
                            "Could not verify saved file in Downloads",
                            notificationsEnabled
                        )
                        return@launch
                    }

                    partFile.delete()
                    val finalSize = totalBytes.takeIf { it > 0L } ?: writtenTotal
                    val completedItem = currentItem.copy(
                        bytesDownloaded = writtenTotal.coerceAtLeast(finalSize),
                        totalBytes = finalSize,
                        speedBytesPerSec = 0L,
                        state = DownloadState.COMPLETED,
                        localUri = publishedUri.toString(),
                        failureReason = ""
                    )
                    repository.saveDownload(completedItem)
                    clearLiveOverlay(completedItem.id)
                    if (notificationsEnabled) {
                        postCompletedNotification(completedItem)
                    }
                }
            } catch (_: CancellationException) {
                // Pause/cancel updates DB separately; preserve .part if paused
            } catch (err: Exception) {
                val msg = err.message?.take(120)?.ifBlank { null } ?: "Network error while downloading"
                markFailed(currentItem, msg, notificationsEnabled)
            } finally {
                activeJobs.remove(initialItem.id)
            }
        }
        activeJobs[initialItem.id] = job
    }

    private suspend fun markFailed(item: DownloadItem, reason: String, notificationsEnabled: Boolean) {
        val failed = item.copy(
            speedBytesPerSec = 0L,
            state = DownloadState.FAILED,
            failureReason = reason
        )
        repository.saveDownload(failed)
        clearLiveOverlay(failed.id)
        if (notificationsEnabled) {
            postFailedNotification(failed)
        }
    }

    private fun publishCompletedFile(partFile: File, fileName: String, mimeType: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/AKASH Browser"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                val copied = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        partFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                        out.flush()
                    } ?: error("Cannot open MediaStore output stream")
                }
                if (copied.isFailure) {
                    resolver.delete(uri, null, null)
                    return null
                }
                val finishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, finishValues, null, null)
                uri
            } else {
                val dest = File(legacyExternalDownloadsDir(), fileName)
                partFile.inputStream().use { input ->
                    dest.outputStream().use { out ->
                        input.copyTo(out)
                        out.flush()
                    }
                }
                if (!dest.exists() || dest.length() <= 0L) return null
                FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", dest)
            }
        }.getOrNull()
    }

    private fun verifyReadableUri(uri: Uri): Boolean = runCatching {
        appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.length != 0L
        } ?: false
    }.getOrDefault(false)

    suspend fun pauseDownload(item: DownloadItem) {
        if (item.state != DownloadState.DOWNLOADING && item.state != DownloadState.PENDING) return
        val live = liveOverlays.value[item.id] ?: item
        activeJobs.remove(item.id)?.cancel()
        val paused = live.copy(
            speedBytesPerSec = 0L,
            state = DownloadState.PAUSED
        )
        clearLiveOverlay(item.id)
        repository.saveDownload(paused)
        cancelNotification(item.id)
    }

    suspend fun resumeDownload(
        item: DownloadItem,
        userAgent: String = BrowserConstants.DESKTOP_USER_AGENT,
        wifiOnly: Boolean = false,
        notificationsEnabled: Boolean = true
    ): Result<Unit> = runCatching {
        if (wifiOnly && !isUnmeteredWifiConnected()) {
            error("Wi-Fi only downloads enabled and no Wi-Fi connection is active")
        }
        val partFile = File(partialDir(), "${item.id}.part")
        val hasPart = partFile.exists() && partFile.length() > 0L
        startOrResumeStreamingJob(
            initialItem = item.copy(state = DownloadState.DOWNLOADING, failureReason = ""),
            userAgent = userAgent,
            refererUrl = null,
            isIncognito = false,
            notificationsEnabled = notificationsEnabled,
            isResumeAttempt = hasPart && item.supportsPauseResume
        )
    }

    suspend fun refreshStatus(records: List<DownloadItem>): List<DownloadItem> =
        withContext(Dispatchers.IO) {
            records.map { item ->
                if (item.downloadManagerId < 0L || systemDm == null) return@map item
                try {
                    val query = AndroidDownloadManager.Query().setFilterById(item.downloadManagerId)
                    systemDm.query(query)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val status = cursor.getInt(
                                cursor.getColumnIndexOrThrow(AndroidDownloadManager.COLUMN_STATUS)
                            )
                            val downloaded = cursor.getLong(
                                cursor.getColumnIndexOrThrow(AndroidDownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                            )
                            val total = cursor.getLong(
                                cursor.getColumnIndexOrThrow(AndroidDownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                            )
                            val mapped = when (status) {
                                AndroidDownloadManager.STATUS_SUCCESSFUL -> DownloadState.COMPLETED
                                AndroidDownloadManager.STATUS_RUNNING -> DownloadState.DOWNLOADING
                                AndroidDownloadManager.STATUS_PAUSED -> DownloadState.PAUSED
                                AndroidDownloadManager.STATUS_FAILED -> DownloadState.FAILED
                                else -> DownloadState.PENDING
                            }
                            item.copy(
                                bytesDownloaded = downloaded.coerceAtLeast(0L),
                                totalBytes = total,
                                state = mapped
                            )
                        } else {
                            item.copy(state = DownloadState.CANCELLED)
                        }
                    } ?: item
                } catch (_: Exception) {
                    item
                }
            }
        }

    suspend fun cancelDownload(item: DownloadItem) {
        activeJobs.remove(item.id)?.cancel()
        clearLiveOverlay(item.id)
        cancelNotification(item.id)
        runCatching { File(partialDir(), "${item.id}.part").delete() }
        if (item.downloadManagerId >= 0L) {
            runCatching { systemDm?.remove(item.downloadManagerId) }
        }
        val cancelled = item.copy(
            speedBytesPerSec = 0L,
            state = DownloadState.CANCELLED,
            failureReason = "Cancelled by user"
        )
        repository.saveDownload(cancelled)
    }

    suspend fun deleteDownloadConfirmed(item: DownloadItem, deleteLocalFile: Boolean) {
        activeJobs.remove(item.id)?.cancel()
        clearLiveOverlay(item.id)
        cancelNotification(item.id)
        runCatching { File(partialDir(), "${item.id}.part").delete() }
        if (deleteLocalFile && item.localUri.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(item.localUri)
                if (uri.scheme == "content") {
                    appContext.contentResolver.delete(uri, null, null)
                } else if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    File(uri.path!!).delete()
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                runCatching { File(legacyExternalDownloadsDir(), item.fileName).delete() }
            }
        }
        if (item.downloadManagerId >= 0L) {
            runCatching { systemDm?.remove(item.downloadManagerId) }
        }
        repository.deleteDownload(item.id)
    }

    suspend fun retryDownload(
        item: DownloadItem,
        userAgent: String = BrowserConstants.DESKTOP_USER_AGENT,
        wifiOnly: Boolean = false,
        notificationsEnabled: Boolean = true
    ): Result<DownloadItem> {
        activeJobs.remove(item.id)?.cancel()
        clearLiveOverlay(item.id)
        runCatching { File(partialDir(), "${item.id}.part").delete() }
        repository.deleteDownload(item.id)
        return enqueueDownload(
            url = item.url,
            fileName = item.fileName,
            userAgent = userAgent,
            mimeType = item.mimeType,
            isIncognito = false,
            wifiOnly = wifiOnly,
            notificationsEnabled = notificationsEnabled
        )
    }

    suspend fun clearAllRecords() {
        val current = runCatching { repository.downloadsFlow.first() }.getOrDefault(emptyList())
        current.filter { it.state != DownloadState.DOWNLOADING && it.state != DownloadState.PENDING }
            .forEach { item ->
                runCatching { File(partialDir(), "${item.id}.part").delete() }
                repository.deleteDownload(item.id)
            }
    }

    fun resolvePlayableUri(item: DownloadItem): Uri? {
        if (item.localUri.isNotBlank()) {
            val parsed = runCatching { Uri.parse(item.localUri) }.getOrNull()
            if (parsed != null && verifyReadableUri(parsed)) return parsed
        }
        if (item.downloadManagerId >= 0L) {
            return runCatching { systemDm?.getUriForDownloadedFile(item.downloadManagerId) }.getOrNull()
        }
        return null
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        return try {
            val uri = resolvePlayableUri(item)
            if (uri != null) {
                val safeMime = resolveMimeType(item.fileName, item.mimeType)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, safeMime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } else {
                openSystemDownloadsApp()
            }
        } catch (_: Exception) {
            openSystemDownloadsApp()
        }
    }

    fun shareDownloadedFile(item: DownloadItem): Boolean {
        return try {
            val uri = resolvePlayableUri(item) ?: return false
            val safeMime = resolveMimeType(item.fileName, item.mimeType)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = safeMime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share ${item.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openSystemDownloadsApp(): Boolean {
        return try {
            context.startActivity(
                Intent(AndroidDownloadManager.ACTION_VIEW_DOWNLOADS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun updateLiveOverlay(item: DownloadItem) {
        liveOverlays.value = liveOverlays.value + (item.id to item)
    }

    private fun clearLiveOverlay(id: String) {
        liveOverlays.value = liveOverlays.value - id
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "Browser Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows download progress and completion alerts"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun contentPendingIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DOWNLOADS, true)
        }
        return PendingIntent.getActivity(
            appContext,
            1004,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun postProgressNotification(item: DownloadItem) {
        if (!hasNotificationPermission()) return
        val maxPct = 100
        val pct = if (item.totalBytes > 0L) {
            ((item.bytesDownloaded * 100L) / item.totalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val indeterminate = item.totalBytes <= 0L
        val statusText = if (indeterminate) {
            SecurityUtils.formatByteSize(item.bytesDownloaded)
        } else {
            "$pct% · ${SecurityUtils.formatByteSize(item.bytesDownloaded)} / ${SecurityUtils.formatByteSize(item.totalBytes)}"
        }
        val builder = NotificationCompat.Builder(appContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(item.fileName)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(maxPct, pct, indeterminate)
            .setContentIntent(contentPendingIntent())
        runCatching {
            NotificationManagerCompat.from(appContext).notify(item.id.hashCode(), builder.build())
        }
    }

    private fun postCompletedNotification(item: DownloadItem) {
        if (!hasNotificationPermission()) return
        val builder = NotificationCompat.Builder(appContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download complete")
            .setContentText("${item.fileName} (${SecurityUtils.formatByteSize(item.totalBytes)})")
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setContentIntent(contentPendingIntent())
        runCatching {
            NotificationManagerCompat.from(appContext).notify(item.id.hashCode(), builder.build())
        }
    }

    private fun postFailedNotification(item: DownloadItem) {
        if (!hasNotificationPermission()) return
        val builder = NotificationCompat.Builder(appContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download failed: ${item.fileName}")
            .setContentText(item.failureReason.ifBlank { "Unable to complete download" })
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setContentIntent(contentPendingIntent())
        runCatching {
            NotificationManagerCompat.from(appContext).notify(item.id.hashCode(), builder.build())
        }
    }

    private fun cancelNotification(downloadId: String) {
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(downloadId.hashCode())
        }
    }

    companion object {
        const val DOWNLOAD_CHANNEL_ID = "akash_downloads"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
        private const val PROGRESS_TICK_MS = 350L
        private const val DB_PERSIST_TICK_MS = 1200L

        data class DecodedDataUrl(val mimeType: String, val bytes: ByteArray)

        fun decodeDataUrl(
            dataUrl: String,
            fallbackMime: String = "application/octet-stream",
            maxBytes: Int = SecurityUtils.MAX_IN_MEMORY_DOWNLOAD_BYTES
        ): DecodedDataUrl? {
            val trimmed = dataUrl.trim()
            if (!trimmed.startsWith("data:", ignoreCase = true)) return null
            val commaIdx = trimmed.indexOf(',')
            if (commaIdx < 5) return null
            val header = trimmed.substring(5, commaIdx)
            val payload = trimmed.substring(commaIdx + 1)
            val isBase64 = header.endsWith(";base64", ignoreCase = true) ||
                header.split(';').any { it.trim().equals("base64", ignoreCase = true) }
            val rawMime = header.split(';')
                .firstOrNull { it.isNotBlank() && !it.equals("base64", ignoreCase = true) }
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: fallbackMime.ifBlank { "text/plain" }

            val bytes = if (isBase64) {
                if (payload.length > (maxBytes * 4L / 3L) + 128L) return null
                runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull() ?: return null
            } else {
                if (payload.length > maxBytes * 3L) return null
                runCatching {
                    URLDecoder.decode(payload, Charsets.UTF_8.name()).toByteArray(Charsets.UTF_8)
                }.getOrNull() ?: payload.toByteArray(Charsets.UTF_8)
            }
            if (bytes.isEmpty() || bytes.size > maxBytes) return null
            return DecodedDataUrl(mimeType = rawMime, bytes = bytes)
        }

        fun extractFileName(
            url: String,
            contentDisposition: String?,
            fallbackName: String,
            mimeType: String
        ): String {
            if (!contentDisposition.isNullOrBlank()) {
                val utf8Match = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)?.groupValues?.getOrNull(1)
                if (!utf8Match.isNullOrBlank()) {
                    val decoded = runCatching { URLDecoder.decode(utf8Match.trim(), "UTF-8") }.getOrNull()
                    if (!decoded.isNullOrBlank()) {
                        return SecurityUtils.sanitizeFileName(decoded)
                    }
                }
                val plainMatch = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)?.groupValues?.getOrNull(1)
                if (!plainMatch.isNullOrBlank()) {
                    return SecurityUtils.sanitizeFileName(plainMatch.trim())
                }
            }
            val cleanedFallback = fallbackName.trim()
            if (cleanedFallback.isNotBlank() && !cleanedFallback.equals("download.bin", ignoreCase = true)) {
                return SecurityUtils.sanitizeFileName(cleanedFallback)
            }
            val pathName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
            val sanitized = SecurityUtils.sanitizeFileName(pathName.ifBlank { "download" })
            if ('.' !in sanitized) {
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                if (!ext.isNullOrBlank()) return "$sanitized.$ext"
            }
            return sanitized
        }

        fun resolveUniqueFileName(desiredName: String, existingNames: Collection<String>): String {
            val normalizedExisting = existingNames.map { it.lowercase(Locale.ROOT) }.toSet()
            if (desiredName.lowercase(Locale.ROOT) !in normalizedExisting) return desiredName
            val dotIdx = desiredName.lastIndexOf('.')
            val stem = if (dotIdx > 0) desiredName.substring(0, dotIdx) else desiredName
            val ext = if (dotIdx > 0) desiredName.substring(dotIdx) else ""
            var counter = 1
            while (counter < 10_000) {
                val candidate = "$stem ($counter)$ext"
                if (candidate.lowercase(Locale.ROOT) !in normalizedExisting) return candidate
                counter++
            }
            return "${stem}_${System.currentTimeMillis()}$ext"
        }

        fun resolveMimeType(fileName: String, providedMime: String?): String {
            val clean = providedMime?.substringBefore(';')?.trim().orEmpty()
            if (clean.isNotBlank() && !clean.equals("application/octet-stream", ignoreCase = true)) {
                return clean
            }
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return when (ext) {
                "pdf" -> "application/pdf"
                "apk" -> "application/vnd.android.package-archive"
                "zip" -> "application/zip"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "mp4" -> "video/mp4"
                "mp3" -> "audio/mpeg"
                "txt" -> "text/plain"
                "html", "htm" -> "text/html"
                "json" -> "application/json"
                "doc", "docx" -> "application/msword"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        fun parseContentRangeTotal(header: String?): Long {
            if (header.isNullOrBlank()) return -1L
            val slash = header.substringAfterLast('/', "").trim()
            return slash.toLongOrNull() ?: -1L
        }
    }
}
