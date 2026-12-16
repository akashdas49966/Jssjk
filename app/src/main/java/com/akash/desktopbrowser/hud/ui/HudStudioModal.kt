package com.akash.desktopbrowser.hud.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.akash.desktopbrowser.hud.ActionPlacement
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudCodeApplyResult
import com.akash.desktopbrowser.hud.HudOrientation
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudPresetType
import com.akash.desktopbrowser.hud.HudProfileMode
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.HudWorkspaceState
import com.akash.desktopbrowser.hud.SidePanelTab
import kotlin.math.roundToInt

@Composable
fun HudStudioModal(
    workspace: HudWorkspaceState,
    isDesktopEffective: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    initialTab: Int = 0,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSetProfileMode: (HudProfileMode) -> Unit,
    onApplyPreset: (HudPresetType) -> Unit,
    onUpdateProfile: (isDesktopTarget: Boolean, (BrowserLayoutProfile) -> BrowserLayoutProfile) -> Unit,
    onUpdateThemeVars: (Map<String, String>) -> Unit,
    onApplyCode: (String, Boolean) -> HudCodeApplyResult,
    onSaveLayoutProfile: (String) -> Unit,
    onLoadLayoutProfile: (String) -> Unit,
    onDeleteLayoutProfile: (String) -> Unit,
    onResetProfile: () -> Unit,
    onEnterLiveDragMode: () -> Unit,
    onOpenPopupEditor: (HudPopupId) -> Unit,
    onExportConfigJson: () -> Unit,
    onImportConfigJson: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var editingDesktopTarget by remember(workspace.activeModeOverride, isDesktopEffective) {
        mutableStateOf(
            when (workspace.activeModeOverride) {
                HudProfileMode.MOBILE -> false
                HudProfileMode.DESKTOP -> true
                HudProfileMode.AUTO -> isDesktopEffective
            }
        )
    }

    val targetProfile = if (editingDesktopTarget) workspace.desktopProfile else workspace.mobileProfile

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hud_studio_modal"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("hud_studio_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close HUD Studio")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("UI & HUD Studio", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Editing ${if (editingDesktopTarget) "Desktop UI" else "Mobile UI"} • ${workspace.selectedPreset.label}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.testTag("hud_studio_undo_button")
                        ) {
                            Text("Undo", fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.testTag("hud_studio_redo_button")
                        ) {
                            Text("Redo", fontSize = 12.sp)
                        }
                    }

                    // Dual Mobile/Desktop Profile Bar + Live Mode + Popup Editor CTAs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !editingDesktopTarget,
                            onClick = { editingDesktopTarget = false },
                            label = { Text("Mobile Profile", fontSize = 11.5.sp) },
                            modifier = Modifier.testTag("hud_profile_mobile_chip")
                        )
                        FilterChip(
                            selected = editingDesktopTarget,
                            onClick = { editingDesktopTarget = true },
                            label = { Text("Desktop Profile", fontSize = 11.5.sp) },
                            modifier = Modifier.testTag("hud_profile_desktop_chip")
                        )
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { onOpenPopupEditor(HudPopupId.MAIN_MENU) },
                            modifier = Modifier.testTag("hud_open_popup_editor_button")
                        ) {
                            Text("Popups", fontSize = 11.5.sp)
                        }
                    }

                    val tabs = listOf("Layout & Presets", "Components", "Toolbars & Menu", "Code")
                    TabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { idx, label ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("hud_tab_$idx")
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> HudLayoutAndPresetsTab(
                        workspace = workspace,
                        profile = targetProfile,
                        editingDesktopTarget = editingDesktopTarget,
                        onSetProfileMode = onSetProfileMode,
                        onApplyPreset = onApplyPreset,
                        onUpdateProfile = { transform -> onUpdateProfile(editingDesktopTarget, transform) },
                        onSaveLayout = onSaveLayoutProfile,
                        onLoadLayout = onLoadLayoutProfile,
                        onDeleteLayout = onDeleteLayoutProfile,
                        onResetProfile = onResetProfile,
                        onEnterLiveDragMode = onEnterLiveDragMode
                    )

                    1 -> HudComponentInspectorTab(
                        profile = targetProfile,
                        initialTarget = workspace.selectedEditTarget,
                        onUpdateProfile = { transform -> onUpdateProfile(editingDesktopTarget, transform) }
                    )

                    2 -> HudToolbarAndMenuBuilderTab(
                        profile = targetProfile,
                        onUpdateProfile = { transform -> onUpdateProfile(editingDesktopTarget, transform) },
                        onOpenPopupEditor = onOpenPopupEditor
                    )

                    3 -> HudCodeEditorPanel(
                        workspace = workspace,
                        editingDesktopProfile = editingDesktopTarget,
                        onApplyCode = onApplyCode,
                        onUpdateThemeVars = onUpdateThemeVars,
                        onResetProfile = onResetProfile,
                        onExportConfigJson = onExportConfigJson,
                        onImportConfigJson = onImportConfigJson
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HudLayoutAndPresetsTab(
    workspace: HudWorkspaceState,
    profile: BrowserLayoutProfile,
    editingDesktopTarget: Boolean,
    onSetProfileMode: (HudProfileMode) -> Unit,
    onApplyPreset: (HudPresetType) -> Unit,
    onUpdateProfile: ((BrowserLayoutProfile) -> BrowserLayoutProfile) -> Unit,
    onSaveLayout: (String) -> Unit,
    onLoadLayout: (String) -> Unit,
    onDeleteLayout: (String) -> Unit,
    onResetProfile: () -> Unit,
    onEnterLiveDragMode: () -> Unit
) {
    var newLayoutName by remember { mutableStateOf("") }

    Button(
        onClick = onEnterLiveDragMode,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("hud_enter_live_drag_button")
    ) {
        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Start On-Screen Drag & Resize Mode")
    }

    // Active Mode Override
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("UI Profile Activation", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudProfileMode.entries.forEach { mode ->
                    FilterChip(
                        selected = workspace.activeModeOverride == mode,
                        onClick = { onSetProfileMode(mode) },
                        label = { Text(mode.label, fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("hud_mode_${mode.id}")
                    )
                }
            }
        }
    }

    // Presets
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Built-in Layout Presets", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            HudPresetType.entries.filter { it != HudPresetType.CUSTOM }.forEach { preset ->
                val selected = workspace.selectedPreset == preset
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onApplyPreset(preset) }
                        .testTag("hud_preset_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(preset.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    // Section Visibility, Side Panel & Grid Controls
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Chrome & Workspace Sections (${if (editingDesktopTarget) "Desktop" else "Mobile"})",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            HudSwitchRow("Tab Strip Bar", profile.showTabBar) { onUpdateProfile { p -> p.copy(showTabBar = it) } }
            HudSwitchRow("Bookmarks Strip", profile.showBookmarkBar) { onUpdateProfile { p -> p.copy(showBookmarkBar = it) } }
            HudSwitchRow("Quick Actions Bar", profile.showQuickActionsBar) {
                onUpdateProfile { p ->
                    p.copy(
                        showQuickActionsBar = it,
                        toolbars = p.toolbars + (HudTargetId.QUICK_ACTIONS_TOOLBAR to p.toolbar(HudTargetId.QUICK_ACTIONS_TOOLBAR).copy(visible = it))
                    )
                }
            }
            HudSwitchRow("Floating Action Toolbar", profile.showFloatingToolbar) {
                onUpdateProfile { p ->
                    p.copy(
                        showFloatingToolbar = it,
                        toolbars = p.toolbars + (HudTargetId.FLOATING_TOOLBAR to p.toolbar(HudTargetId.FLOATING_TOOLBAR).copy(visible = it))
                    )
                }
            }
            HudSwitchRow("Bottom Nav Bar", profile.showBottomNavBar) {
                onUpdateProfile { p -> p.copy(showBottomNavBar = it) }
            }
            HudSwitchRow("Snap to Grid (${profile.gridSizeDp}dp)", profile.gridSnapEnabled) {
                onUpdateProfile { p -> p.copy(gridSnapEnabled = it) }
            }
            HudSwitchRow("Prevent Critical Overlaps", profile.preventCollisions) {
                onUpdateProfile { p -> p.copy(preventCollisions = it) }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            HudSwitchRow("Desktop Side Panel (Bookmarks/History/Downloads)", profile.showSidePanel) {
                onUpdateProfile { p -> p.copy(showSidePanel = it) }
            }
            if (profile.showSidePanel) {
                HudSwitchRow("Dock Side Panel on Right", profile.sidePanelOnRight) {
                    onUpdateProfile { p -> p.copy(sidePanelOnRight = it) }
                }
                HudSliderRow("Side Panel Width", profile.sidePanelWidthDp.toFloat(), 190f..360f, "${profile.sidePanelWidthDp}dp") {
                    onUpdateProfile { p -> p.copy(sidePanelWidthDp = it.roundToInt()) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SidePanelTab.entries.forEach { sp ->
                        FilterChip(
                            selected = profile.sidePanelTab == sp,
                            onClick = { onUpdateProfile { p -> p.copy(sidePanelTab = sp) } },
                            label = { Text(sp.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    }

    // Saved Custom Profiles
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Saved Custom Layouts", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newLayoutName,
                    onValueChange = { newLayoutName = it },
                    placeholder = { Text("Profile name…", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hud_save_layout_input")
                )
                Button(
                    onClick = {
                        onSaveLayout(newLayoutName)
                        newLayoutName = ""
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hud_save_layout_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
            workspace.savedLayouts.forEach { saved ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(saved.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onLoadLayout(saved.id) }) { Text("Apply", fontSize = 12.sp) }
                    IconButton(onClick = { onDeleteLayout(saved.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete ${saved.name}", modifier = Modifier.size(18.dp))
                    }
                }
            }
            OutlinedButton(
                onClick = onResetProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("hud_reset_profile_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset Active Profile to Standard")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HudToolbarAndMenuBuilderTab(
    profile: BrowserLayoutProfile,
    onUpdateProfile: ((BrowserLayoutProfile) -> BrowserLayoutProfile) -> Unit,
    onOpenPopupEditor: (HudPopupId) -> Unit
) {
    val editableToolbars = listOf(
        HudTargetId.TOP_TOOLBAR,
        HudTargetId.BOTTOM_TOOLBAR,
        HudTargetId.FLOATING_TOOLBAR,
        HudTargetId.QUICK_ACTIONS_TOOLBAR,
        HudTargetId.NAVIGATION_TOOLBAR
    )
    var selectedToolbarId by remember { mutableStateOf(HudTargetId.TOP_TOOLBAR) }
    val tb = profile.toolbar(selectedToolbarId)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Toolbar Builder", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onOpenPopupEditor(HudPopupId.MAIN_MENU) }) {
                    Text("Edit Menu Visually", fontSize = 12.sp)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                editableToolbars.forEach { tid ->
                    FilterChip(
                        selected = selectedToolbarId == tid,
                        onClick = { selectedToolbarId = tid },
                        label = { Text(tid.label, fontSize = 11.sp) }
                    )
                }
            }
            HudSwitchRow("Show ${selectedToolbarId.label}", tb.visible) { vis ->
                onUpdateProfile { p ->
                    val nextTb = tb.copy(visible = vis).clamped()
                    p.copy(
                        showFloatingToolbar = if (selectedToolbarId == HudTargetId.FLOATING_TOOLBAR) vis else p.showFloatingToolbar,
                        showQuickActionsBar = if (selectedToolbarId == HudTargetId.QUICK_ACTIONS_TOOLBAR) vis else p.showQuickActionsBar,
                        toolbars = p.toolbars + (selectedToolbarId to nextTb)
                    )
                }
            }
            HudSliderRow("Toolbar Height", tb.heightDp.toFloat(), 36f..76f, "${tb.heightDp}dp") { h ->
                onUpdateProfile { p ->
                    p.copy(toolbars = p.toolbars + (selectedToolbarId to tb.copy(heightDp = h.roundToInt()).clamped()))
                }
            }
            HudSliderRow("Icon Size", tb.iconSizeDp.toFloat(), 14f..28f, "${tb.iconSizeDp}dp") { sz ->
                onUpdateProfile { p ->
                    p.copy(toolbars = p.toolbars + (selectedToolbarId to tb.copy(iconSizeDp = sz.roundToInt()).clamped()))
                }
            }
            HudSliderRow("Corner Radius", tb.cornerRadiusDp.toFloat(), 0f..32f, "${tb.cornerRadiusDp}dp") { r ->
                onUpdateProfile { p ->
                    p.copy(toolbars = p.toolbars + (selectedToolbarId to tb.copy(cornerRadiusDp = r.roundToInt()).clamped()))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = tb.orientation == orient,
                        onClick = {
                            onUpdateProfile { p ->
                                p.copy(toolbars = p.toolbars + (selectedToolbarId to tb.copy(orientation = orient)))
                            }
                        },
                        label = { Text(orient.label, fontSize = 11.5.sp) }
                    )
                }
            }
        }
    }

    // Action Items Placement & Reorder
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Menu & Toolbar Action Organizer", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Reorder buttons, promote menu options onto toolbars, or collapse options into the More section.",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.secondary
            )
            val orderedActions = profile.actions.sortedBy { it.orderIndex }
            orderedActions.forEachIndexed { idx, action ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = action.id.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        onUpdateProfile { p ->
                                            val mutable = p.actions.sortedBy { it.orderIndex }.toMutableList()
                                            val curItem = mutable.removeAt(idx)
                                            mutable.add(idx - 1, curItem)
                                            p.copy(actions = mutable.mapIndexed { i, it -> it.copy(orderIndex = i) })
                                        }
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < orderedActions.lastIndex) {
                                        onUpdateProfile { p ->
                                            val mutable = p.actions.sortedBy { it.orderIndex }.toMutableList()
                                            val curItem = mutable.removeAt(idx)
                                            mutable.add(idx + 1, curItem)
                                            p.copy(actions = mutable.mapIndexed { i, it -> it.copy(orderIndex = i) })
                                        }
                                    }
                                },
                                enabled = idx < orderedActions.lastIndex
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                ActionPlacement.TOOLBAR_TOP,
                                ActionPlacement.TOOLBAR_FLOATING,
                                ActionPlacement.QUICK_ACTIONS,
                                ActionPlacement.MAIN_MENU,
                                ActionPlacement.SECONDARY_MENU,
                                ActionPlacement.HIDDEN
                            ).forEach { targetPlacement ->
                                FilterChip(
                                    selected = action.placement == targetPlacement && action.visible,
                                    onClick = {
                                        onUpdateProfile { p ->
                                            val next = p.actions.map { item ->
                                                if (item.id == action.id) {
                                                    item.copy(
                                                        placement = targetPlacement,
                                                        visible = targetPlacement != ActionPlacement.HIDDEN
                                                    )
                                                } else {
                                                    item
                                                }
                                            }
                                            p.copy(actions = next)
                                        }
                                    },
                                    label = { Text(targetPlacement.label, fontSize = 10.sp) },
                                    modifier = Modifier.testTag("hud_action_${action.id.id}_${targetPlacement.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
