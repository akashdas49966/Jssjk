package com.akash.desktopbrowser.hud.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.ActionPlacement
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudAlignment
import com.akash.desktopbrowser.hud.HudCodeEngine
import com.akash.desktopbrowser.hud.HudPopupAnimation
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudPresetFactory
import com.akash.desktopbrowser.hud.HudPresetType
import com.akash.desktopbrowser.hud.HudWorkspaceState
import com.akash.desktopbrowser.hud.PopupHudConfig
import com.akash.desktopbrowser.ui.theme.AppIcons
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LivePopupEditorModal(
    workspace: HudWorkspaceState,
    initialPopupId: HudPopupId,
    isDesktopEffective: Boolean,
    onApplyPopupConfig: (popupId: HudPopupId, isDesktopTarget: Boolean, config: PopupHudConfig) -> Unit,
    onUpdateMenuActions: ((BrowserLayoutProfile) -> BrowserLayoutProfile) -> Unit,
    onRestorePopupDefault: (popupId: HudPopupId, isDesktopTarget: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var selectedPopupId by remember(initialPopupId) { mutableStateOf(initialPopupId) }
    var previewDesktop by remember(isDesktopEffective) { mutableStateOf(isDesktopEffective) }
    var isAdvancedMode by remember { mutableStateOf(false) }

    val sourceProfile = if (previewDesktop) workspace.desktopProfile else workspace.mobileProfile
    val committedConfig = sourceProfile.popup(selectedPopupId)

    var draft by remember(selectedPopupId, previewDesktop, committedConfig) {
        mutableStateOf(committedConfig)
    }
    val localUndoStack = remember(selectedPopupId, previewDesktop) { mutableStateListOf<PopupHudConfig>() }
    val localRedoStack = remember(selectedPopupId, previewDesktop) { mutableStateListOf<PopupHudConfig>() }

    var selectedPreviewItemKey by remember(selectedPopupId) { mutableStateOf<String?>(null) }
    var jsonText by remember(selectedPopupId, previewDesktop) {
        mutableStateOf(HudCodeEngine.exportPopupToJson(committedConfig, pretty = true))
    }
    var jsonError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(draft) {
        jsonText = HudCodeEngine.exportPopupToJson(draft, pretty = true)
    }

    fun pushDraft(next: PopupHudConfig) {
        val clamped = next.clamped()
        if (clamped == draft) return
        localUndoStack.add(draft)
        if (localUndoStack.size > 25) localUndoStack.removeAt(0)
        localRedoStack.clear()
        draft = clamped
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("live_popup_editor_modal"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("popup_editor_cancel_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Popup Visual Editor", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${selectedPopupId.label} • ${if (previewDesktop) "Desktop" else "Mobile"} Preview",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                if (localUndoStack.isNotEmpty()) {
                                    localRedoStack.add(draft)
                                    draft = localUndoStack.removeAt(localUndoStack.lastIndex)
                                }
                            },
                            enabled = localUndoStack.isNotEmpty(),
                            modifier = Modifier.testTag("popup_editor_undo_button")
                        ) { Text("Undo", fontSize = 12.sp) }
                        TextButton(
                            onClick = {
                                if (localRedoStack.isNotEmpty()) {
                                    localUndoStack.add(draft)
                                    draft = localRedoStack.removeAt(localRedoStack.lastIndex)
                                }
                            },
                            enabled = localRedoStack.isNotEmpty(),
                            modifier = Modifier.testTag("popup_editor_redo_button")
                        ) { Text("Redo", fontSize = 12.sp) }
                    }

                    // Popup Type Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudPopupId.entries.forEach { pid ->
                            FilterChip(
                                selected = selectedPopupId == pid,
                                onClick = { selectedPopupId = pid },
                                label = { Text(pid.label, fontSize = 11.sp) },
                                modifier = Modifier.testTag("popup_select_${pid.id}")
                            )
                        }
                    }

                    // Preview Device & Editor Mode Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !previewDesktop,
                            onClick = { previewDesktop = false },
                            label = { Text("Mobile", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = previewDesktop,
                            onClick = { previewDesktop = true },
                            label = { Text("Desktop", fontSize = 11.sp) }
                        )
                        Spacer(Modifier.weight(1f))
                        FilterChip(
                            selected = !isAdvancedMode,
                            onClick = { isAdvancedMode = false },
                            label = { Text("Visual Mode", fontSize = 11.sp) },
                            modifier = Modifier.testTag("popup_mode_visual")
                        )
                        FilterChip(
                            selected = isAdvancedMode,
                            onClick = { isAdvancedMode = true },
                            label = { Text("Advanced", fontSize = 11.sp) },
                            modifier = Modifier.testTag("popup_mode_advanced")
                        )
                    }
                }
            }

            if (!isAdvancedMode) {
                // Interactive Live Popup Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(10.dp)
                ) {
                    val density = LocalDensity.current
                    val align = popupBoxAlignment(draft.positionSlot, draft.alignment)
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = align
                    ) {
                        Box {
                            HudPopupSurface(
                                config = draft,
                                onDragDelta = { dx, dy ->
                                    pushDraft(
                                        draft.copy(
                                            xOffsetDp = (draft.xOffsetDp + dx).coerceIn(-160f, 160f),
                                            yOffsetDp = (draft.yOffsetDp + dy).coerceIn(-180f, 180f)
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        RoundedCornerShape(draft.cornerRadiusDp.dp)
                                    )
                                    .testTag("live_popup_preview_surface")
                            ) {
                                LivePopupPreviewContents(
                                    popupId = selectedPopupId,
                                    config = draft,
                                    profile = sourceProfile,
                                    selectedItemKey = selectedPreviewItemKey,
                                    onSelectItem = { key -> selectedPreviewItemKey = key },
                                    onToggleExpandSecondary = {
                                        pushDraft(draft.copy(expandSecondarySection = !draft.expandSecondarySection))
                                    }
                                )
                            }

                            // Corner Resize Knob (minimum 48dp hit target)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .pointerInput(selectedPopupId) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val dxDp = dragAmount.x / density.density
                                            val dyDp = dragAmount.y / density.density
                                            pushDraft(
                                                draft.copy(
                                                    maxWidthDp = (draft.maxWidthDp + dxDp.roundToInt()).coerceIn(220, 820),
                                                    maxHeightDp = (draft.maxHeightDp + dyDp.roundToInt()).coerceIn(200, 760)
                                                )
                                            )
                                        }
                                    }
                                    .testTag("live_popup_resize_handle")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.size(16.dp)
                                ) {}
                            }
                        }
                    }
                }

                // Inline Quick Controls & Selected Item Bar
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selectedPreviewItemKey != null) {
                            val itemKey = selectedPreviewItemKey!!
                            val isHidden = itemKey in draft.hiddenItems
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Item: $itemKey",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    onClick = {
                                        val nextHidden = if (isHidden) {
                                            draft.hiddenItems - itemKey
                                        } else {
                                            draft.hiddenItems + itemKey
                                        }
                                        pushDraft(draft.copy(hiddenItems = nextHidden))
                                    }
                                ) {
                                    Text(if (isHidden) "Show" else "Hide", fontSize = 11.sp)
                                }
                                if (selectedPopupId == HudPopupId.MAIN_MENU) {
                                    HudActionId.fromId(itemKey)?.let { actionId ->
                                        OutlinedButton(
                                            onClick = {
                                                onUpdateMenuActions { p ->
                                                    p.copy(actions = p.actions.map { act ->
                                                        if (act.id == actionId) act.copy(placement = ActionPlacement.QUICK_ACTIONS, visible = true)
                                                        else act
                                                    })
                                                }
                                            }
                                        ) {
                                            Text("Promote", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(HudPositionSlot.TOP, HudPositionSlot.CENTER, HudPositionSlot.BOTTOM).forEach { slot ->
                                FilterChip(
                                    selected = draft.positionSlot == slot,
                                    onClick = { pushDraft(draft.copy(positionSlot = slot)) },
                                    label = { Text(slot.label, fontSize = 11.sp) }
                                )
                            }
                            PopupQuickStepChip("-W") { pushDraft(draft.copy(widthPercent = draft.widthPercent - 5f)) }
                            PopupQuickStepChip("+W") { pushDraft(draft.copy(widthPercent = draft.widthPercent + 5f)) }
                            PopupQuickStepChip("-R") { pushDraft(draft.copy(cornerRadiusDp = draft.cornerRadiusDp - 4)) }
                            PopupQuickStepChip("+R") { pushDraft(draft.copy(cornerRadiusDp = draft.cornerRadiusDp + 4)) }
                            PopupQuickStepChip("-Pad") { pushDraft(draft.copy(paddingDp = draft.paddingDp - 2)) }
                            PopupQuickStepChip("+Pad") { pushDraft(draft.copy(paddingDp = draft.paddingDp + 2)) }
                        }
                    }
                }
            } else {
                // Advanced Numeric & Per-Popup JSON Mode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HudSwitchRow("Popup Enabled", draft.enabled) { pushDraft(draft.copy(enabled = it)) }
                    HudSwitchRow("Expand Secondary Section", draft.expandSecondarySection) {
                        pushDraft(draft.copy(expandSecondarySection = it))
                    }

                    Text("Animation Style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudPopupAnimation.entries.forEach { anim ->
                            FilterChip(
                                selected = draft.animation == anim,
                                onClick = { pushDraft(draft.copy(animation = anim)) },
                                label = { Text(anim.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("Alignment", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(HudAlignment.START, HudAlignment.CENTER, HudAlignment.END).forEach { align ->
                            FilterChip(
                                selected = draft.alignment == align,
                                onClick = { pushDraft(draft.copy(alignment = align)) },
                                label = { Text(align.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    HudSliderRow("Width (%)", draft.widthPercent, 45f..100f, "${draft.widthPercent.roundToInt()}%") {
                        pushDraft(draft.copy(widthPercent = it))
                    }
                    HudSliderRow("Max Width (dp)", draft.maxWidthDp.toFloat(), 240f..820f, "${draft.maxWidthDp}dp") {
                        pushDraft(draft.copy(maxWidthDp = it.roundToInt()))
                    }
                    HudSliderRow("Max Height (dp)", draft.maxHeightDp.toFloat(), 200f..780f, "${draft.maxHeightDp}dp") {
                        pushDraft(draft.copy(maxHeightDp = it.roundToInt()))
                    }
                    HudSliderRow("Corner Radius", draft.cornerRadiusDp.toFloat(), 0f..36f, "${draft.cornerRadiusDp}dp") {
                        pushDraft(draft.copy(cornerRadiusDp = it.roundToInt()))
                    }
                    HudSliderRow("Padding", draft.paddingDp.toFloat(), 4f..28f, "${draft.paddingDp}dp") {
                        pushDraft(draft.copy(paddingDp = it.roundToInt()))
                    }
                    HudSliderRow("Item Spacing", draft.itemSpacingDp.toFloat(), 0f..18f, "${draft.itemSpacingDp}dp") {
                        pushDraft(draft.copy(itemSpacingDp = it.roundToInt()))
                    }
                    HudSliderRow("Item Height", draft.itemHeightDp.toFloat(), 40f..68f, "${draft.itemHeightDp}dp") {
                        pushDraft(draft.copy(itemHeightDp = it.roundToInt()))
                    }
                    HudSliderRow("Icon Size", draft.iconSizeDp.toFloat(), 14f..28f, "${draft.iconSizeDp}dp") {
                        pushDraft(draft.copy(iconSizeDp = it.roundToInt()))
                    }
                    HudSliderRow("Font Size", draft.fontSizeSp.toFloat(), 11f..20f, "${draft.fontSizeSp}sp") {
                        pushDraft(draft.copy(fontSizeSp = it.roundToInt()))
                    }
                    HudSliderRow("Opacity", draft.opacity, 0.35f..1f, "${(draft.opacity * 100).roundToInt()}%") {
                        pushDraft(draft.copy(opacity = it))
                    }
                    HudSliderRow("Border Thickness", draft.borderWidthDp, 0f..4f, "${"%.1f".format(draft.borderWidthDp)}dp") {
                        pushDraft(draft.copy(borderWidthDp = it))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.backgroundHex,
                            onValueChange = { pushDraft(draft.copy(backgroundHex = it)) },
                            label = { Text("Bg Hex", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.borderHex,
                            onValueChange = { pushDraft(draft.copy(borderHex = it)) },
                            label = { Text("Border Hex", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()
                    Text("Popup JSON Config", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = {
                            jsonText = it
                            jsonError = null
                        },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
                        minLines = 7,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth()
                    )
                    jsonError?.let { err ->
                        Text(err, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedButton(
                        onClick = {
                            val (parsed, errs) = HudCodeEngine.applyPopupJson(jsonText, draft)
                            if (parsed != null) {
                                pushDraft(parsed)
                                jsonError = null
                            } else {
                                jsonError = errs.firstOrNull()?.message ?: "Invalid JSON"
                            }
                        }
                    ) {
                        Text("Apply JSON to Draft")
                    }
                }
            }

            // Bottom Action Bar: Restore Popup Default / Cancel / Apply
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val defaults = HudPresetFactory.defaultPopups(previewDesktop, HudPresetType.STANDARD)
                            draft = defaults[selectedPopupId] ?: PopupHudConfig(id = selectedPopupId)
                            onRestorePopupDefault(selectedPopupId, previewDesktop)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("popup_editor_restore_default_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Default", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            onApplyPopupConfig(selectedPopupId, previewDesktop, draft)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("popup_editor_apply_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePopupPreviewContents(
    popupId: HudPopupId,
    config: PopupHudConfig,
    profile: BrowserLayoutProfile,
    selectedItemKey: String?,
    onSelectItem: (String) -> Unit,
    onToggleExpandSecondary: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(config.itemSpacingDp.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = when (popupId) {
                    HudPopupId.SITE_SHIELD -> AppIcons.Shield()
                    HudPopupId.DOWNLOADS -> AppIcons.Download()
                    HudPopupId.BOOKMARKS -> AppIcons.Bookmarks()
                    HudPopupId.HISTORY -> AppIcons.History()
                    HudPopupId.EXTENSIONS -> AppIcons.Extension()
                    HudPopupId.PERMISSION_DIALOG -> Icons.Default.Lock
                    else -> Icons.Default.Settings
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(config.iconSizeDp.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = popupId.label,
                fontSize = (config.fontSizeSp + 2).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider()

        val previewItems: List<Pair<String, String>> = when (popupId) {
            HudPopupId.MAIN_MENU -> profile.actionsFor(ActionPlacement.MAIN_MENU).take(6).map { it.id.id to it.id.label }
            HudPopupId.TAB_SWITCHER -> listOf("new_tab" to "+ New Tab", "incognito" to "+ Incognito Tab", "active_tab" to "Active Tab • Example", "reopen" to "Recently Closed")
            HudPopupId.SITE_SHIELD -> listOf("adblock" to "Block Ads & Trackers", "dark_override" to "Page Dark Mode Override", "desktop_ua" to "Desktop User-Agent", "js" to "JavaScript Policy")
            HudPopupId.SITE_SETTINGS -> listOf("camera" to "Camera Permission", "mic" to "Microphone Permission", "location" to "Location Access", "popups" to "Pop-ups & Redirects")
            HudPopupId.DOWNLOADS -> listOf("filter_all" to "All / Active Filter", "item_pdf" to "Report.pdf (Completed)", "files_app" to "Open Files App")
            HudPopupId.BOOKMARKS -> listOf("folder_bar" to "Bookmarks Bar Folder", "bm_google" to "Google", "import_export" to "Import / Export HTML")
            HudPopupId.HISTORY -> listOf("today" to "Today's Visits", "clear_range" to "Clear Browsing History")
            HudPopupId.EXTENSIONS -> listOf("userscripts" to "Active UserScripts", "import_js" to "Import .user.js")
            HudPopupId.SEARCH_SUGGESTIONS -> listOf("suggest_1" to "Search suggestion row", "shortcut_g" to "@g Google Search Shortcut")
            HudPopupId.CONTEXT_MENU -> listOf("open_new_tab" to "Open in New Tab", "open_bg_tab" to "Open in Background Tab", "copy_link" to "Copy Link Address", "download_link" to "Download Target")
            HudPopupId.FLOATING_TOOLBAR -> profile.actionsFor(ActionPlacement.TOOLBAR_FLOATING).map { it.id.id to it.id.label }
            HudPopupId.QUICK_ACTIONS -> profile.actionsFor(ActionPlacement.QUICK_ACTIONS).map { it.id.id to it.id.label }
            HudPopupId.PERMISSION_DIALOG -> listOf("perm_cam" to "Allow Camera", "perm_mic" to "Allow Microphone", "perm_remember" to "Remember Site Choice")
            HudPopupId.BROWSER_DIALOGS -> listOf("translate" to "Translate Webpage", "find" to "Find in Page", "page_info" to "Page Security & Info")
        }

        previewItems.forEach { (key, title) ->
            val hidden = key in config.hiddenItems
            val isSelected = selectedItemKey == key
            Surface(
                shape = RoundedCornerShape((config.cornerRadiusDp / 2).coerceIn(6, 16).dp),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    hidden -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = config.itemHeightDp.dp)
                    .clickable { onSelectItem(key) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = if (hidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(config.iconSizeDp.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (hidden) "$title (Hidden)" else title,
                        fontSize = config.fontSizeSp.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (hidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        TextButton(onClick = onToggleExpandSecondary) {
            Text(
                text = if (config.expandSecondarySection) "Hide Expandable Tools ▲" else "Show Expandable Tools ▼",
                fontSize = (config.fontSizeSp - 1).coerceAtLeast(11).sp
            )
        }
        if (config.expandSecondarySection) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Secondary Expandable Section (Print, Source, Cache, Extra Actions)",
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun PopupQuickStepChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
