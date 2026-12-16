package com.akash.desktopbrowser.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.model.ScreenshotItem
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenshotStudioBottomSheet(
    canCaptureWebPage: Boolean,
    isCapturing: Boolean,
    latestScreenshot: ScreenshotItem?,
    screenshots: List<ScreenshotItem>,
    onCaptureVisible: () -> Unit,
    onCaptureFullPage: () -> Unit,
    onShareScreenshot: (ScreenshotItem) -> Unit,
    onOpenScreenshot: (ScreenshotItem) -> Unit,
    onDeleteScreenshot: (ScreenshotItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var previewTarget by remember(latestScreenshot) { mutableStateOf(latestScreenshot ?: screenshots.firstOrNull()) }
    var pendingDelete by remember { mutableStateOf<ScreenshotItem?>(null) }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    LaunchedEffect(screenshots, latestScreenshot) {
        if (previewTarget == null) {
            previewTarget = latestScreenshot ?: screenshots.firstOrNull()
        } else if (latestScreenshot != null && previewTarget?.uriString != latestScreenshot.uriString) {
            previewTarget = latestScreenshot
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("screenshot_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.CropSquare(),
                    contentDescription = "Screenshot",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Page Screenshots", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Saved to Pictures / AKASH Browser",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCaptureVisible,
                    enabled = canCaptureWebPage && !isCapturing,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("capture_visible_screenshot_button")
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Visible Page", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onCaptureFullPage,
                    enabled = canCaptureWebPage && !isCapturing,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("capture_full_screenshot_button")
                ) {
                    Text("Full Page", fontSize = 12.sp)
                }
            }

            if (!canCaptureWebPage) {
                Text(
                    text = "Open a webpage to capture a new visible or full-page screenshot.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            previewTarget?.let { activeShot ->
                ScreenshotPreviewCard(
                    item = activeShot,
                    onShare = { onShareScreenshot(activeShot) },
                    onOpen = { onOpenScreenshot(activeShot) },
                    onDelete = { pendingDelete = activeShot }
                )
            }

            HorizontalDivider()

            Text(
                text = "Saved Captures (${screenshots.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (screenshots.isEmpty()) {
                Text(
                    text = "No screenshots captured yet.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(screenshots, key = { it.uriString }) { shot ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (previewTarget?.uriString == shot.uriString) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewTarget = shot }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shot.displayName,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${if (shot.isFullPage) "Full page" else "Visible"} · ${SecurityUtils.formatByteSize(shot.sizeBytes)} · ${fmt.format(Date(shot.createdAtMs))}",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(
                                    onClick = { onShareScreenshot(shot) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share screenshot", modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = { pendingDelete = shot },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete screenshot", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    pendingDelete?.let { victim ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Screenshot?") },
            text = { Text("Delete \"${victim.displayName}\" permanently from Pictures/AKASH Browser?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteScreenshot(victim)
                        if (previewTarget?.uriString == victim.uriString) {
                            previewTarget = null
                        }
                        pendingDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScreenshotPreviewCard(
    item: ScreenshotItem,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var thumb by remember(item.uriString) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(item.uriString) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(item.uriString)
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = "Screenshot preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpen)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dimLabel = if (item.width > 0 && item.height > 0) "${item.width}x${item.height} · " else ""
                    Text(
                        text = "$dimLabel${SecurityUtils.formatByteSize(item.sizeBytes)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                TextButton(onClick = onShare, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", fontSize = 12.sp)
                }
                TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open", fontSize = 12.sp)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete previewed screenshot", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}
