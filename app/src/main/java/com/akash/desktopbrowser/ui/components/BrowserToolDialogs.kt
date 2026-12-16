package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.model.LinkContextTarget
import com.akash.desktopbrowser.model.PageSourceState
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.model.SavedWebPageItem
import com.akash.desktopbrowser.model.UserscriptItem
import com.akash.desktopbrowser.model.WebPageInfo
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.viewmodel.FindInPageState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FindInPageBar(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.FindInPage(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Find in page", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("find_in_page_input")
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (state.totalMatches > 0) "${state.activeMatch}/${state.totalMatches}" else "0/0",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.secondary
            )
            IconButton(
                onClick = onPrevious,
                enabled = state.totalMatches > 0,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Previous match",
                    modifier = Modifier.rotate(180f)
                )
            }
            IconButton(
                onClick = onNext,
                enabled = state.totalMatches > 0,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_next_button")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Next match"
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_close_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close Find in Page")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatePageDialog(
    currentUrl: String,
    isTranslated: Boolean,
    onTranslateLanguage: (String) -> Unit,
    onRestoreOriginal: () -> Unit,
    onDismiss: () -> Unit
) {
    val languages = remember {
        listOf(
            "English" to "en",
            "Bengali (বাংলা)" to "bn",
            "Hindi (हिन्दी)" to "hi",
            "Spanish (Español)" to "es",
            "Arabic (العربية)" to "ar",
            "French (Français)" to "fr",
            "German (Deutsch)" to "de",
            "Japanese (日本語)" to "ja",
            "Chinese (中文)" to "zh-CN",
            "Portuguese (Português)" to "pt",
            "Russian (Русский)" to "ru",
            "Korean (한국어)" to "ko",
            "Indonesian" to "id",
            "Turkish" to "tr"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(AppIcons.Translate(), contentDescription = null) },
        title = { Text("Translate Webpage") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = currentUrl,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (isTranslated) {
                    OutlinedButton(
                        onClick = onRestoreOriginal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("translate_restore_button")
                    ) {
                        Icon(AppIcons.Restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore Original Page")
                    }
                }
                Text("Select target language:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    languages.forEach { (label, code) ->
                        FilterChip(
                            selected = false,
                            onClick = { onTranslateLanguage(code) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ViewSourceDialog(
    state: PageSourceState,
    onCopySource: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val displaySource = remember(state.htmlSource, search) {
        if (search.isBlank()) {
            state.htmlSource.take(80_000)
        } else {
            state.htmlSource.lineSequence()
                .filter { it.contains(search, ignoreCase = true) }
                .take(400)
                .joinToString("\n")
                .ifBlank { "<!-- No lines matching \"$search\" -->" }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Webpage HTML Source", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = state.url,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Filter HTML lines") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 340.dp)
                ) {
                    Text(
                        text = displaySource,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCopySource(state.htmlSource) },
                modifier = Modifier.testTag("copy_page_source_button")
            ) {
                Icon(AppIcons.ContentCopy(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy HTML")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun WebpageInfoDialog(
    info: WebPageInfo,
    onCopyUrl: (String) -> Unit,
    onOpenSiteControls: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (info.isHttps && info.sslErrorMessage == null) Icons.Default.Lock else Icons.Default.Warning,
                contentDescription = null,
                tint = if (info.isHttps && info.sslErrorMessage == null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        },
        title = {
            Text(
                when {
                    !info.sslErrorMessage.isNullOrBlank() -> "Certificate Warning"
                    info.isHttps -> "Connection is Secure (HTTPS)"
                    else -> "Unencrypted Connection (HTTP)"
                },
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow("Title", info.title)
                InfoRow("Host", info.host.ifBlank { "Internal" })
                InfoRow("URL", info.url)
                InfoRow("Encoding", info.charset)
                InfoRow("View Mode", if (info.isDesktopMode) "Desktop User-Agent" else "Mobile User-Agent")
                InfoRow("Blocked Trackers/Ads", "${info.blockedCount} blocked on this tab")
                InfoRow("JavaScript", if (info.javaScriptEnabled) "Allowed" else "Blocked")
                InfoRow("Images", if (info.imagesEnabled) "Loaded" else "Blocked")
                InfoRow("Cookies", if (info.cookiesEnabled) "Allowed" else "Blocked")
                InfoRow("Safe Browsing", if (info.safeBrowsingEnabled) "Active" else "Off")
                if (info.description.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Page Meta Description", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(info.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                }
                if (!info.sslErrorMessage.isNullOrBlank()) {
                    Text(info.sslErrorMessage, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onCopyUrl(info.url) }) { Text("Copy URL") }
                Button(onClick = {
                    onDismiss()
                    onOpenSiteControls()
                }) { Text("Site Settings") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label:",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ReadLaterDialog(
    items: List<ReadLaterItem>,
    canAddCurrentPage: Boolean,
    onAddCurrentPage: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleRead: (ReadLaterItem) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var unreadOnly by remember { mutableStateOf(false) }
    val visible = remember(items, unreadOnly) {
        if (unreadOnly) items.filter { !it.isRead } else items
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Read Later (${items.count { !it.isRead }} unread)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !unreadOnly, onClick = { unreadOnly = false }, label = { Text("All (${items.size})") })
                    FilterChip(selected = unreadOnly, onClick = { unreadOnly = true }, label = { Text("Unread") })
                }
                if (visible.isEmpty()) {
                    Text(
                        "No saved reading items yet. Save articles from the browser menu to read later.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(visible, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onOpenUrl(item.url)
                                        onDismiss()
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isRead,
                                    onCheckedChange = { onToggleRead(item) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (item.isRead) TextDecoration.LineThrough else null,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.url,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDelete(item.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete item", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canAddCurrentPage) {
                Button(
                    onClick = onAddCurrentPage,
                    modifier = Modifier.testTag("read_later_add_current_button")
                ) {
                    Icon(AppIcons.BookmarkAdd(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Current")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun SavedPagesDialog(
    items: List<SavedWebPageItem>,
    canSaveCurrentPage: Boolean,
    onSaveCurrentPage: () -> Unit,
    onOpenSavedPage: (SavedWebPageItem) -> Unit,
    onDeleteSavedPage: (SavedWebPageItem) -> Unit,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saved Offline Pages (${items.size})") },
        text = {
            if (items.isEmpty()) {
                Text(
                    "No offline pages saved yet. Save a webpage to view it anytime without internet.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(items, key = { it.filePath }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSavedPage(item) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${fmt.format(Date(item.savedAtMs))} · ${SecurityUtils.formatByteSize(item.sizeBytes)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSavedPage(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete saved page", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canSaveCurrentPage) {
                Button(
                    onClick = onSaveCurrentPage,
                    modifier = Modifier.testTag("save_current_offline_button")
                ) {
                    Icon(AppIcons.SaveAlt(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Current")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun UserscriptsDialog(
    scripts: List<UserscriptItem>,
    onSaveScript: (id: String?, source: String, enabled: Boolean) -> Unit,
    onToggleEnabled: (UserscriptItem) -> Unit,
    onDeleteScript: (String) -> Unit,
    onImportScriptFile: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingEnabled by remember { mutableStateOf(true) }
    var editorSource by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }

    val defaultTemplate = """
        // ==UserScript==
        // @name Custom Helper Script
        // @version 1.0
        // @description Runs automatically on matching sites
        // @match *://*/*
        // @run-at document-end
        // ==/UserScript==
        console.log('Akash UserScript active on', location.href);
    """.trimIndent()

    val extPopup = LocalHudProfile.current.popup(HudPopupId.EXTENSIONS)
    val workspace = LocalHudWorkspace.current
    val extBg = HudLayoutGeometry.parseHexColorOrNull(extPopup.backgroundHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.surface

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(extPopup.cornerRadiusDp.dp),
        containerColor = extBg,
        title = { Text(if (showEditor) "Edit UserScript" else "UserScripts (${scripts.size})") },
        text = {
            if (showEditor) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Supports @name, @match, @exclude, and @run-at (document-start / document-end).",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedTextField(
                        value = editorSource,
                        onValueChange = { editorSource = it },
                        label = { Text("JavaScript Source") },
                        minLines = 8,
                        maxLines = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("userscript_source_input")
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onImportScriptFile) {
                            Text("Import .user.js", fontSize = 12.sp)
                        }
                        Button(onClick = {
                            editingId = null
                            editingEnabled = true
                            editorSource = defaultTemplate
                            showEditor = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Script", fontSize = 12.sp)
                        }
                    }
                    if (scripts.isEmpty()) {
                        Text(
                            "No UserScripts installed yet. Create or import a .user.js file to customize websites.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            items(scripts, key = { it.id }) { script ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(script.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "v${script.version} · ${script.runAt} · ${script.matchPatterns}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Switch(
                                            checked = script.enabled,
                                            onCheckedChange = { onToggleEnabled(script) }
                                        )
                                        IconButton(onClick = {
                                            editingId = script.id
                                            editingEnabled = script.enabled
                                            editorSource = script.source
                                            showEditor = true
                                        }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit script", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { onDeleteScript(script.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete script", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (showEditor) {
                Button(onClick = {
                    onSaveScript(editingId, editorSource, editingEnabled)
                    showEditor = false
                }) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Script")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (showEditor) {
                TextButton(onClick = { showEditor = false }) { Text("Back") }
            }
        }
    )
}

@Composable
fun LinkContextMenuDialog(
    target: LinkContextTarget,
    onOpenNewTab: (String) -> Unit,
    onOpenBackgroundTab: (String) -> Unit,
    onOpenIncognitoTab: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onDownloadUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val primaryUrl = target.linkUrl?.takeIf { it.isNotBlank() } ?: target.imageUrl.orEmpty()
    val downloadableUrl = target.imageUrl?.takeIf { it.isNotBlank() } ?: primaryUrl

    val ctxPopup = LocalHudProfile.current.popup(HudPopupId.CONTEXT_MENU)
    val workspace = LocalHudWorkspace.current
    val ctxBg = HudLayoutGeometry.parseHexColorOrNull(ctxPopup.backgroundHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.surface

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(ctxPopup.cornerRadiusDp.dp),
        containerColor = ctxBg,
        title = {
            Text(
                text = primaryUrl,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!target.linkUrl.isNullOrBlank()) {
                    LinkActionRow("Open link in new tab", AppIcons.OpenInNew()) {
                        onOpenNewTab(target.linkUrl)
                        onDismiss()
                    }
                    LinkActionRow("Open in background tab", AppIcons.FilterNone()) {
                        onOpenBackgroundTab(target.linkUrl)
                        onDismiss()
                    }
                    LinkActionRow("Open in Incognito tab", AppIcons.PrivacyTip()) {
                        onOpenIncognitoTab(target.linkUrl)
                        onDismiss()
                    }
                }
                if (!target.imageUrl.isNullOrBlank() && target.imageUrl != target.linkUrl) {
                    LinkActionRow("Open image in new tab", AppIcons.Image()) {
                        onOpenNewTab(target.imageUrl)
                        onDismiss()
                    }
                }
                LinkActionRow("Copy URL", AppIcons.ContentCopy()) {
                    onCopyLink(primaryUrl)
                    onDismiss()
                }
                LinkActionRow("Share URL", Icons.Default.Share) {
                    onShareLink(primaryUrl)
                    onDismiss()
                }
                if (downloadableUrl.isNotBlank()) {
                    LinkActionRow(
                        if (!target.imageUrl.isNullOrBlank()) "Download image" else "Download link",
                        AppIcons.Download()
                    ) {
                        onDownloadUrl(downloadableUrl)
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LinkActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp)
    }
}
