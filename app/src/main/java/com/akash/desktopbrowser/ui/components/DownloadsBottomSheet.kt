package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.DownloadState
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DownloadFilterTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsBottomSheet(
    downloads: List<DownloadItem>,
    onOpenFile: (DownloadItem) -> Unit,
    onShareFile: (DownloadItem) -> Unit,
    onPauseDownload: (DownloadItem) -> Unit,
    onResumeDownload: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit,
    onCancelDownload: (DownloadItem) -> Unit,
    onConfirmDelete: (DownloadItem, deleteLocalFile: Boolean) -> Unit,
    onOpenSystemDownloads: () -> Unit,
    onClearCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(DownloadFilterTab.ALL) }
    var pendingDeleteItem by remember { mutableStateOf<DownloadItem?>(null) }
    var deleteLocalFileChecked by remember { mutableStateOf(true) }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    val filtered = remember(downloads, searchQuery, selectedTab) {
        downloads.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                item.sourceHost.contains(searchQuery, ignoreCase = true) ||
                item.mimeType.contains(searchQuery, ignoreCase = true)
            val matchesTab = when (selectedTab) {
                DownloadFilterTab.ALL -> true
                DownloadFilterTab.ACTIVE -> item.state == DownloadState.DOWNLOADING ||
                    item.state == DownloadState.PENDING ||
                    item.state == DownloadState.PAUSED
                DownloadFilterTab.COMPLETED -> item.state == DownloadState.COMPLETED
                DownloadFilterTab.FAILED -> item.state == DownloadState.FAILED ||
                    item.state == DownloadState.CANCELLED
            }
            matchesQuery && matchesTab
        }
    }

    val popupCfg = LocalHudProfile.current.popup(HudPopupId.DOWNLOADS)
    val workspace = LocalHudWorkspace.current
    val sheetBg = HudLayoutGeometry.parseHexColorOrNull(popupCfg.backgroundHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.surface

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = popupCfg.cornerRadiusDp.dp, topEnd = popupCfg.cornerRadiusDp.dp),
        sheetMaxWidth = popupCfg.maxWidthDp.coerceIn(320, 760).dp,
        modifier = Modifier.testTag("downloads_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.Download(),
                    contentDescription = "Downloads",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Downloads", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Saved to Downloads / AKASH Browser",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                TextButton(
                    onClick = onOpenSystemDownloads,
                    modifier = Modifier.testTag("downloads_system_button")
                ) {
                    Text("Files App", fontSize = 12.sp)
                }
                if (downloads.any { it.state == DownloadState.COMPLETED || it.state == DownloadState.CANCELLED || it.state == DownloadState.FAILED }) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("downloads_clear_completed_button")
                    ) {
                        Text("Clear", fontSize = 12.sp)
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search downloads by filename or site", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("downloads_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadFilterTab.entries.forEach { tab ->
                    val count = when (tab) {
                        DownloadFilterTab.ALL -> downloads.size
                        DownloadFilterTab.ACTIVE -> downloads.count {
                            it.state == DownloadState.DOWNLOADING ||
                                it.state == DownloadState.PENDING ||
                                it.state == DownloadState.PAUSED
                        }
                        DownloadFilterTab.COMPLETED -> downloads.count { it.state == DownloadState.COMPLETED }
                        DownloadFilterTab.FAILED -> downloads.count {
                            it.state == DownloadState.FAILED || it.state == DownloadState.CANCELLED
                        }
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text("${tab.label} ($count)", fontSize = 12.sp) },
                        modifier = Modifier.testTag("downloads_filter_${tab.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider()

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (downloads.isEmpty()) {
                            "No downloads yet. Files, PDFs, images, videos, ZIPs, and APKs downloaded from websites appear here."
                        } else {
                            "No downloads match your current filter."
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        DownloadItemCard(
                            item = item,
                            dateFormatted = fmt.format(Date(item.timestamp)),
                            onOpen = { onOpenFile(item) },
                            onShare = { onShareFile(item) },
                            onPause = { onPauseDownload(item) },
                            onResume = { onResumeDownload(item) },
                            onRetry = { onRetry(item) },
                            onCancel = { onCancelDownload(item) },
                            onRequestDelete = {
                                deleteLocalFileChecked = item.localUri.isNotBlank()
                                pendingDeleteItem = item
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Download?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Remove \"${target.fileName}\" from your download history?",
                        fontSize = 13.sp
                    )
                    if (target.localUri.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { deleteLocalFileChecked = !deleteLocalFileChecked },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = deleteLocalFileChecked,
                                onCheckedChange = { deleteLocalFileChecked = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Also delete file from device storage", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmDelete(target, deleteLocalFileChecked)
                        pendingDeleteItem = null
                    },
                    modifier = Modifier.testTag("confirm_delete_download_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    dateFormatted: String,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val typeBadge = remember(item.fileName, item.mimeType) { resolveFileBadge(item.fileName, item.mimeType) }
    val percent = remember(item.bytesDownloaded, item.totalBytes) {
        if (item.totalBytes > 0L) ((item.bytesDownloaded * 100L) / item.totalBytes).toInt().coerceIn(0, 100)
        else -1
    }
    val progressFloat = remember(item.bytesDownloaded, item.totalBytes) {
        if (item.totalBytes > 0L) (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
        else null
    }

    val statusLine = buildString {
        append(item.state.label)
        if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSED) {
            append(" · ")
            append(SecurityUtils.formatByteSize(item.bytesDownloaded).replace("Unknown size", "0 B"))
            if (item.totalBytes > 0L) {
                append(" / ${SecurityUtils.formatByteSize(item.totalBytes)}")
                if (percent >= 0) append(" ($percent%)")
            }
            if (item.state == DownloadState.DOWNLOADING && item.speedBytesPerSec > 0L) {
                append(" · ${SecurityUtils.formatByteSize(item.speedBytesPerSec)}/s")
            }
        } else if (item.state == DownloadState.COMPLETED) {
            val sizeVal = item.totalBytes.takeIf { it > 0L } ?: item.bytesDownloaded
            append(" · ${SecurityUtils.formatByteSize(sizeVal)}")
        } else if (item.failureReason.isNotBlank()) {
            append(" · ${item.failureReason}")
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.state == DownloadState.COMPLETED, onClick = onOpen)
            .testTag("download_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(width = 42.dp, height = 36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = typeBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusLine,
                        fontSize = 11.sp,
                        color = if (item.state == DownloadState.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.sourceHost.ifBlank { "Web" }} · $dateFormatted",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("download_delete_button_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete download",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PENDING) {
                if (progressFloat != null) {
                    LinearProgressIndicator(
                        progress = { progressFloat },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (item.state) {
                    DownloadState.DOWNLOADING, DownloadState.PENDING -> {
                        if (item.supportsPauseResume) {
                            TextButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("download_pause_button_${item.id}")
                            ) {
                                Text("Pause", fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "Pause not supported by host",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("download_cancel_button_${item.id}")
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }

                    DownloadState.PAUSED -> {
                        OutlinedButton(
                            onClick = onResume,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("download_resume_button_${item.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resume", fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }

                    DownloadState.COMPLETED -> {
                        TextButton(
                            onClick = onShare,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("download_share_button_${item.id}")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = onOpen,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("download_open_button_${item.id}")
                        ) {
                            Icon(AppIcons.OpenInNew(), contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open", fontSize = 12.sp)
                        }
                    }

                    DownloadState.FAILED, DownloadState.CANCELLED -> {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("download_retry_button_${item.id}")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun resolveFileBadge(fileName: String, mimeType: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when {
        ext == "pdf" || mimeType == "application/pdf" -> "PDF"
        ext in setOf("apk", "apks", "xapk") -> "APK"
        ext in setOf("zip", "rar", "7z", "tar", "gz") -> "ZIP"
        ext in setOf("jpg", "jpeg", "png", "webp", "gif", "svg") || mimeType.startsWith("image/") -> "IMG"
        ext in setOf("mp4", "mkv", "webm", "mov", "avi") || mimeType.startsWith("video/") -> "VID"
        ext in setOf("mp3", "wav", "ogg", "m4a", "flac") || mimeType.startsWith("audio/") -> "AUD"
        ext in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv") -> "DOC"
        else -> "FILE"
    }
}
