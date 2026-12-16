package com.akash.desktopbrowser.hud.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.ActionPlacement
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudOrientation
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.hud.SidePanelTab
import com.akash.desktopbrowser.hud.ToolbarHudConfig
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.DownloadItem
import com.akash.desktopbrowser.model.HistoryItem
import com.akash.desktopbrowser.model.ReadLaterItem
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import kotlin.math.roundToInt

@Composable
fun hudActionIcon(actionId: HudActionId): ImageVector = when (actionId) {
    HudActionId.BACK -> Icons.AutoMirrored.Filled.ArrowBack
    HudActionId.FORWARD -> Icons.AutoMirrored.Filled.ArrowForward
    HudActionId.RELOAD -> Icons.Default.Refresh
    HudActionId.HOME -> Icons.Default.Home
    HudActionId.SHIELD -> AppIcons.Shield()
    HudActionId.BOOKMARK_TOGGLE -> Icons.Default.Star
    HudActionId.DESKTOP_MODE -> AppIcons.DesktopWindows()
    HudActionId.BOOKMARKS -> AppIcons.Bookmarks()
    HudActionId.DOWNLOADS -> AppIcons.Download()
    HudActionId.HISTORY -> AppIcons.History()
    HudActionId.TAB_SWITCHER -> AppIcons.FilterNone()
    HudActionId.NEW_TAB -> Icons.Default.Add
    HudActionId.NEW_INCOGNITO -> AppIcons.PrivacyTip()
    HudActionId.REOPEN_CLOSED -> AppIcons.Restore()
    HudActionId.READ_LATER, HudActionId.ADD_READ_LATER -> AppIcons.BookmarkAdd()
    HudActionId.SAVED_PAGES, HudActionId.SAVE_OFFLINE -> AppIcons.SaveAlt()
    HudActionId.USERSCRIPTS -> AppIcons.Extension()
    HudActionId.FIND_IN_PAGE -> AppIcons.FindInPage()
    HudActionId.TRANSLATE -> AppIcons.Translate()
    HudActionId.FONT_SIZE -> AppIcons.TextFields()
    HudActionId.ZOOM -> AppIcons.Tune()
    HudActionId.LOAD_IMAGES -> AppIcons.Image()
    HudActionId.VIEW_SOURCE -> AppIcons.Code()
    HudActionId.PAGE_INFO -> Icons.Default.Info
    HudActionId.SCREENSHOT -> AppIcons.CropSquare()
    HudActionId.SHARE -> Icons.Default.Share
    HudActionId.COPY_LINK -> AppIcons.ContentCopy()
    HudActionId.PRINT -> AppIcons.Print()
    HudActionId.OPEN_EXTERNAL -> AppIcons.OpenInNew()
    HudActionId.FULLSCREEN -> AppIcons.Fullscreen()
    HudActionId.PIP -> AppIcons.Pip()
    HudActionId.THEME_CYCLE -> AppIcons.Palette()
    HudActionId.CLEAR_CACHE -> AppIcons.Block()
    HudActionId.HUD_STUDIO -> Icons.Default.Build
    HudActionId.POPUP_EDITOR -> Icons.Default.MoreVert
    HudActionId.SETTINGS -> Icons.Default.Settings
}

@Composable
fun HudQuickActionsStrip(
    profile: BrowserLayoutProfile,
    onInvokeAction: (HudActionId) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val workspace = LocalHudWorkspace.current
    val tbConfig = profile.toolbar(HudTargetId.QUICK_ACTIONS_TOOLBAR)
    val actions = profile.actionsFor(ActionPlacement.QUICK_ACTIONS)
    if (!profile.showQuickActionsBar || !tbConfig.visible || actions.isEmpty()) return

    val bg = HudLayoutGeometry.parseHexColorOrNull(tbConfig.backgroundHex, workspace.themeVariables)
        ?: palette.toolbarBackground
    val border = HudLayoutGeometry.parseHexColorOrNull(tbConfig.borderHex, workspace.themeVariables)
        ?: palette.dividerColor.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(tbConfig.cornerRadiusDp.dp),
        color = bg,
        shadowElevation = tbConfig.elevationDp.dp,
        border = BorderStroke(tbConfig.borderWidthDp.coerceAtLeast(0.5f).dp, border),
        modifier = modifier
            .fillMaxWidth(tbConfig.widthPercent / 100f)
            .height(tbConfig.heightDp.dp)
            .alpha(tbConfig.opacity)
            .testTag("hud_quick_actions_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = tbConfig.paddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tbConfig.itemSpacingDp.dp)
        ) {
            actions.forEach { action ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.menuItemContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onInvokeAction(action.id) }
                        .testTag("quick_action_${action.id.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = hudActionIcon(action.id),
                            contentDescription = action.id.label,
                            tint = palette.accentBlue,
                            modifier = Modifier.size(tbConfig.iconSizeDp.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = action.id.label,
                            fontSize = tbConfig.fontSizeSp.sp,
                            color = palette.primaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HudFloatingToolbarOverlay(
    profile: BrowserLayoutProfile,
    onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
    onInvokeAction: (HudActionId) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val workspace = LocalHudWorkspace.current
    val density = LocalDensity.current
    val tbConfig: ToolbarHudConfig = profile.toolbar(HudTargetId.FLOATING_TOOLBAR)
    val actions = profile.actionsFor(ActionPlacement.TOOLBAR_FLOATING).ifEmpty {
        listOf(
            HudActionId.BACK,
            HudActionId.RELOAD,
            HudActionId.TAB_SWITCHER,
            HudActionId.HOME
        ).map { com.akash.desktopbrowser.hud.HudActionItemConfig(id = it, placement = ActionPlacement.TOOLBAR_FLOATING) }
    }
    if (!profile.showFloatingToolbar || !tbConfig.visible) return

    val bg = HudLayoutGeometry.parseHexColorOrNull(tbConfig.backgroundHex, workspace.themeVariables)
        ?: palette.toolbarBackground.copy(alpha = 0.96f)
    val border = HudLayoutGeometry.parseHexColorOrNull(tbConfig.borderHex, workspace.themeVariables)
        ?: palette.accentBlue.copy(alpha = 0.45f)

    val offsetPxX = with(density) { tbConfig.xOffsetDp.dp.roundToPx() }
    val offsetPxY = with(density) { tbConfig.yOffsetDp.dp.roundToPx() }

    Surface(
        shape = RoundedCornerShape(tbConfig.cornerRadiusDp.dp),
        color = bg,
        shadowElevation = tbConfig.elevationDp.dp,
        border = BorderStroke(tbConfig.borderWidthDp.coerceAtLeast(1f).dp, border),
        modifier = modifier
            .offset { IntOffset(offsetPxX, offsetPxY) }
            .alpha(tbConfig.opacity)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x / density.density, dragAmount.y / density.density)
                }
            }
            .testTag("hud_floating_toolbar")
    ) {
        if (tbConfig.orientation == HudOrientation.VERTICAL) {
            Column(
                modifier = Modifier.padding(tbConfig.paddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(tbConfig.itemSpacingDp.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                actions.forEach { item ->
                    IconButton(
                        onClick = { onInvokeAction(item.id) },
                        modifier = Modifier.testTag("floating_action_${item.id.id}")
                    ) {
                        Icon(
                            imageVector = hudActionIcon(item.id),
                            contentDescription = item.id.label,
                            tint = palette.primaryText,
                            modifier = Modifier.size(tbConfig.iconSizeDp.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = tbConfig.paddingDp.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(tbConfig.itemSpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions.forEach { item ->
                    IconButton(
                        onClick = { onInvokeAction(item.id) },
                        modifier = Modifier.testTag("floating_action_${item.id.id}")
                    ) {
                        Icon(
                            imageVector = hudActionIcon(item.id),
                            contentDescription = item.id.label,
                            tint = palette.primaryText,
                            modifier = Modifier.size(tbConfig.iconSizeDp.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HudDesktopSidePanel(
    profile: BrowserLayoutProfile,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    downloads: List<DownloadItem>,
    readLaterItems: List<ReadLaterItem>,
    onSelectTab: (SidePanelTab) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCloseSidePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    Surface(
        color = palette.toolbarBackground,
        border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.6f)),
        modifier = modifier
            .width(profile.sidePanelWidthDp.coerceIn(190, 360).dp)
            .fillMaxHeight()
            .testTag("hud_desktop_side_panel")
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.sidePanelTab.label,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = palette.primaryText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCloseSidePanel, modifier = Modifier.testTag("side_panel_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close Side Panel")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SidePanelTab.entries.forEach { tab ->
                    FilterChip(
                        selected = profile.sidePanelTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(tab.label, fontSize = 10.5.sp) }
                    )
                }
            }
            HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.5f))
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (profile.sidePanelTab) {
                    SidePanelTab.BOOKMARKS -> {
                        items(bookmarks, key = { it.id }) { bm ->
                            SidePanelRow(bm.title, bm.url) { onOpenUrl(bm.url) }
                        }
                    }
                    SidePanelTab.HISTORY -> {
                        items(history.take(60), key = { it.id }) { h ->
                            SidePanelRow(h.title.ifBlank { h.url }, h.url) { onOpenUrl(h.url) }
                        }
                    }
                    SidePanelTab.DOWNLOADS -> {
                        items(downloads.take(40), key = { it.id }) { dl ->
                            SidePanelRow(dl.fileName, "${dl.state.name} • ${dl.sourceHost}") {}
                        }
                    }
                    SidePanelTab.READ_LATER -> {
                        items(readLaterItems, key = { it.id }) { item ->
                            SidePanelRow(item.title, item.url) { onOpenUrl(item.url) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidePanelRow(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalChromePalette.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.menuItemContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
