package com.akash.desktopbrowser.hud.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudAlignment
import com.akash.desktopbrowser.hud.HudComponentConfig
import com.akash.desktopbrowser.hud.HudFontFamily
import com.akash.desktopbrowser.hud.HudOrientation
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.HudUrlDisplayMode
import com.akash.desktopbrowser.hud.SearchBarHudConfig
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudComponentInspectorTab(
    profile: BrowserLayoutProfile,
    initialTarget: HudTargetId? = null,
    onUpdateProfile: ((BrowserLayoutProfile) -> BrowserLayoutProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTarget by remember(initialTarget) {
        mutableStateOf(initialTarget ?: HudTargetId.SEARCH_BAR)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Select Any UI Component", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HudTargetId.entries.forEach { target ->
                FilterChip(
                    selected = selectedTarget == target,
                    onClick = { selectedTarget = target },
                    label = { Text(target.label, fontSize = 11.5.sp) },
                    modifier = Modifier.testTag("hud_comp_chip_${target.id}")
                )
            }
        }

        if (selectedTarget == HudTargetId.SEARCH_BAR) {
            SearchBarStudioSection(
                searchBar = profile.searchBar,
                onChange = { next ->
                    val clamped = next.clamped()
                    onUpdateProfile { cur ->
                        cur.copy(
                            searchBar = clamped,
                            components = cur.components + (
                                HudTargetId.SEARCH_BAR to cur.component(HudTargetId.SEARCH_BAR).copy(
                                    visible = clamped.visible,
                                    enabled = clamped.enabled,
                                    positionSlot = clamped.positionSlot,
                                    widthPercent = clamped.widthPercent,
                                    heightDp = clamped.heightDp,
                                    cornerRadiusDp = clamped.cornerRadiusDp,
                                    opacity = clamped.opacity,
                                    fontSizeSp = clamped.fontSizeSp
                                ).clamped()
                            )
                        )
                    }
                }
            )
        }

        val comp = profile.component(selectedTarget)
        ComponentPropertyCard(
            config = comp,
            onChange = { next ->
                val clamped = next.clamped()
                onUpdateProfile { cur ->
                    var updated = cur.copy(components = cur.components + (selectedTarget to clamped))
                    when (selectedTarget) {
                        HudTargetId.TAB_BAR -> updated = updated.copy(showTabBar = clamped.visible)
                        HudTargetId.BOOKMARK_BAR -> updated = updated.copy(showBookmarkBar = clamped.visible)
                        HudTargetId.BOTTOM_NAV_BAR -> updated = updated.copy(showBottomNavBar = clamped.visible)
                        HudTargetId.FLOATING_TOOLBAR -> {
                            val tb = updated.toolbar(HudTargetId.FLOATING_TOOLBAR).copy(
                                visible = clamped.visible,
                                widthPercent = clamped.widthPercent,
                                heightDp = clamped.heightDp.coerceIn(36, 88),
                                cornerRadiusDp = clamped.cornerRadiusDp,
                                opacity = clamped.opacity
                            ).clamped()
                            updated = updated.copy(
                                showFloatingToolbar = clamped.visible,
                                toolbars = updated.toolbars + (HudTargetId.FLOATING_TOOLBAR to tb)
                            )
                        }
                        HudTargetId.QUICK_ACTIONS_TOOLBAR -> {
                            val tb = updated.toolbar(HudTargetId.QUICK_ACTIONS_TOOLBAR).copy(
                                visible = clamped.visible,
                                heightDp = clamped.heightDp.coerceIn(34, 80)
                            ).clamped()
                            updated = updated.copy(
                                showQuickActionsBar = clamped.visible,
                                toolbars = updated.toolbars + (HudTargetId.QUICK_ACTIONS_TOOLBAR to tb)
                            )
                        }
                        HudTargetId.SIDE_PANEL -> updated = updated.copy(showSidePanel = clamped.visible)
                        else -> Unit
                    }
                    updated
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchBarStudioSection(
    searchBar: SearchBarHudConfig,
    onChange: (SearchBarHudConfig) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Search & Address Bar Studio",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            HudSwitchRow("Show Search / Address Bar", searchBar.visible) {
                onChange(searchBar.copy(visible = it))
            }
            HudSwitchRow("Standalone Dedicated Search Bar", searchBar.standaloneBar) {
                onChange(searchBar.copy(standaloneBar = it))
            }

            Text("Search Bar Placement", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(HudPositionSlot.TOP, HudPositionSlot.MIDDLE, HudPositionSlot.BOTTOM).forEach { slot ->
                    FilterChip(
                        selected = searchBar.positionSlot == slot,
                        onClick = { onChange(searchBar.copy(positionSlot = slot)) },
                        label = { Text(slot.label, fontSize = 12.sp) },
                        modifier = Modifier.testTag("hud_search_pos_${slot.id}")
                    )
                }
            }

            HudSliderRow("Width (%)", searchBar.widthPercent, 50f..100f, "${searchBar.widthPercent.roundToInt()}%") {
                onChange(searchBar.copy(widthPercent = it))
            }
            HudSliderRow("Height (dp)", searchBar.heightDp.toFloat(), 32f..64f, "${searchBar.heightDp}dp") {
                onChange(searchBar.copy(heightDp = it.roundToInt()))
            }
            HudSliderRow("Corner Radius", searchBar.cornerRadiusDp.toFloat(), 0f..32f, "${searchBar.cornerRadiusDp}dp") {
                onChange(searchBar.copy(cornerRadiusDp = it.roundToInt()))
            }
            HudSliderRow("Font Size", searchBar.fontSizeSp.toFloat(), 11f..20f, "${searchBar.fontSizeSp}sp") {
                onChange(searchBar.copy(fontSizeSp = it.roundToInt()))
            }
            HudSliderRow("Border Thickness", searchBar.borderWidthDp, 0f..4f, "${"%.1f".format(searchBar.borderWidthDp)}dp") {
                onChange(searchBar.copy(borderWidthDp = it))
            }
            HudSliderRow("Shadow Elevation", searchBar.elevationDp.toFloat(), 0f..16f, "${searchBar.elevationDp}dp") {
                onChange(searchBar.copy(elevationDp = it.roundToInt()))
            }
            HudSliderRow("Opacity", searchBar.opacity, 0.35f..1f, "${(searchBar.opacity * 100).roundToInt()}%") {
                onChange(searchBar.copy(opacity = it))
            }
            HudSliderRow("Suggestion Row Height", searchBar.suggestionDensityDp.toFloat(), 36f..68f, "${searchBar.suggestionDensityDp}dp") {
                onChange(searchBar.copy(suggestionDensityDp = it.roundToInt()))
            }

            Text("URL Display Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudUrlDisplayMode.entries.forEach { mode ->
                    FilterChip(
                        selected = searchBar.urlDisplayMode == mode,
                        onClick = { onChange(searchBar.copy(urlDisplayMode = mode)) },
                        label = { Text(mode.label, fontSize = 11.5.sp) }
                    )
                }
            }

            Text("Font Family & Alignment", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudFontFamily.entries.forEach { ff ->
                    FilterChip(
                        selected = searchBar.fontFamily == ff,
                        onClick = { onChange(searchBar.copy(fontFamily = ff)) },
                        label = { Text(ff.label, fontSize = 11.5.sp) }
                    )
                }
                listOf(HudAlignment.START, HudAlignment.CENTER, HudAlignment.END).forEach { align ->
                    FilterChip(
                        selected = searchBar.textAlignment == align,
                        onClick = { onChange(searchBar.copy(textAlignment = align)) },
                        label = { Text("Align: ${align.label}", fontSize = 11.5.sp) }
                    )
                }
            }

            HorizontalDivider()
            Text("Search Bar Icons & Pills", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            HudSwitchRow("Show Search Icon", searchBar.showSearchIcon) {
                onChange(searchBar.copy(showSearchIcon = it))
            }
            HudSwitchRow("Place Search Icon on Right", searchBar.searchIconOnRight) {
                onChange(searchBar.copy(searchIconOnRight = it))
            }
            HudSwitchRow("Show Security Badge", searchBar.showSecurityIcon) {
                onChange(searchBar.copy(showSecurityIcon = it))
            }
            HudSwitchRow("Show Bookmark Star", searchBar.showBookmarkIcon) {
                onChange(searchBar.copy(showBookmarkIcon = it))
            }
            HudSwitchRow("Show Voice Mic Button", searchBar.showMicIcon) {
                onChange(searchBar.copy(showMicIcon = it))
            }
            HudSwitchRow("Show Search Engine Pill", searchBar.showEngineSelector) {
                onChange(searchBar.copy(showEngineSelector = it))
            }
            HudSwitchRow("Engine Selector on Right", searchBar.engineSelectorOnRight) {
                onChange(searchBar.copy(engineSelectorOnRight = it))
            }
            HudSwitchRow("Show Desktop / Mobile Pill", searchBar.showDesktopTogglePill) {
                onChange(searchBar.copy(showDesktopTogglePill = it))
            }
            HudSwitchRow("Show Zoom Chip", searchBar.showZoomChip) {
                onChange(searchBar.copy(showZoomChip = it))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchBar.backgroundHex,
                    onValueChange = { onChange(searchBar.copy(backgroundHex = it)) },
                    label = { Text("Bg Hex", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = searchBar.borderHex,
                    onValueChange = { onChange(searchBar.copy(borderHex = it)) },
                    label = { Text("Border Hex", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = searchBar.textColorHex,
                    onValueChange = { onChange(searchBar.copy(textColorHex = it)) },
                    label = { Text("Text Hex", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComponentPropertyCard(
    config: HudComponentConfig,
    onChange: (HudComponentConfig) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${config.id.label} Properties",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            HudSwitchRow("Visible", config.visible) { onChange(config.copy(visible = it)) }
            HudSwitchRow("Enabled", config.enabled) { onChange(config.copy(enabled = it)) }
            HudSwitchRow("Pinned", config.pinned) { onChange(config.copy(pinned = it)) }
            HudSwitchRow("Expanded", config.expanded) { onChange(config.copy(expanded = it)) }

            Text("Position & Alignment", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    HudPositionSlot.DEFAULT,
                    HudPositionSlot.TOP,
                    HudPositionSlot.MIDDLE,
                    HudPositionSlot.BOTTOM,
                    HudPositionSlot.FLOATING,
                    HudPositionSlot.LEFT,
                    HudPositionSlot.RIGHT
                ).forEach { slot ->
                    FilterChip(
                        selected = config.positionSlot == slot,
                        onClick = { onChange(config.copy(positionSlot = slot)) },
                        label = { Text(slot.label, fontSize = 11.sp) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudAlignment.entries.forEach { align ->
                    FilterChip(
                        selected = config.alignment == align,
                        onClick = { onChange(config.copy(alignment = align)) },
                        label = { Text(align.label, fontSize = 11.sp) }
                    )
                }
                HudOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = config.orientation == orient,
                        onClick = { onChange(config.copy(orientation = orient)) },
                        label = { Text(orient.label, fontSize = 11.sp) }
                    )
                }
            }

            HudSliderRow("Width (%)", config.widthPercent, 30f..100f, "${config.widthPercent.roundToInt()}%") {
                onChange(config.copy(widthPercent = it))
            }
            HudSliderRow("Height (dp)", config.heightDp.toFloat(), 28f..140f, "${config.heightDp}dp") {
                onChange(config.copy(heightDp = it.roundToInt()))
            }
            HudSliderRow("Scale", config.scale, 0.7f..1.4f, "${"%.2f".format(config.scale)}x") {
                onChange(config.copy(scale = it))
            }
            HudSliderRow("Padding (dp)", config.paddingDp.toFloat(), 0f..28f, "${config.paddingDp}dp") {
                onChange(config.copy(paddingDp = it.roundToInt()))
            }
            HudSliderRow("Margin (dp)", config.marginDp.toFloat(), 0f..20f, "${config.marginDp}dp") {
                onChange(config.copy(marginDp = it.roundToInt()))
            }
            HudSliderRow("Item Spacing", config.itemSpacingDp.toFloat(), 0f..20f, "${config.itemSpacingDp}dp") {
                onChange(config.copy(itemSpacingDp = it.roundToInt()))
            }
            HudSliderRow("Corner Radius", config.cornerRadiusDp.toFloat(), 0f..36f, "${config.cornerRadiusDp}dp") {
                onChange(config.copy(cornerRadiusDp = it.roundToInt()))
            }
            HudSliderRow("Opacity", config.opacity, 0.25f..1f, "${(config.opacity * 100).roundToInt()}%") {
                onChange(config.copy(opacity = it))
            }
            HudSliderRow("Font Size", config.fontSizeSp.toFloat(), 10f..24f, "${config.fontSizeSp}sp") {
                onChange(config.copy(fontSizeSp = it.roundToInt()))
            }
            HudSliderRow("Icon Size", config.iconSizeDp.toFloat(), 14f..32f, "${config.iconSizeDp}dp") {
                onChange(config.copy(iconSizeDp = it.roundToInt()))
            }
            HudSliderRow("X Offset (dp)", config.xOffsetDp, -180f..180f, "${config.xOffsetDp.roundToInt()}dp") {
                onChange(config.copy(xOffsetDp = it))
            }
            HudSliderRow("Y Offset (dp)", config.yOffsetDp, -180f..180f, "${config.yOffsetDp.roundToInt()}dp") {
                onChange(config.copy(yOffsetDp = it))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.backgroundHex,
                    onValueChange = { onChange(config.copy(backgroundHex = it)) },
                    label = { Text("Bg Hex (#RRGGBB)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.borderHex,
                    onValueChange = { onChange(config.copy(borderHex = it)) },
                    label = { Text("Border Hex", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun HudSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun HudSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
