package com.akash.desktopbrowser.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.model.AppThemeMode
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import com.example.R

@Composable
fun BrowserTabBar(
    tabs: List<BrowserTab>,
    activeTabId: String,
    favicons: Map<String, Bitmap>,
    isIncognitoSession: Boolean,
    themeMode: AppThemeMode,
    isCompactChrome: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onTabSearch: () -> Unit,
    onCycleTheme: () -> Unit,
    onMinimizeWindow: () -> Unit,
    onSmallWindowPip: () -> Unit,
    onToggleBigRestore: () -> Unit,
    onFullscreenToggle: () -> Unit,
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val scrollState = rememberScrollState()
    var overflowControlsOpen by remember { mutableStateOf(false) }

    val themeIcon = when (themeMode) {
        AppThemeMode.LIGHT -> AppIcons.LightMode()
        AppThemeMode.DARK -> AppIcons.DarkMode()
        AppThemeMode.SYSTEM -> AppIcons.BrightnessAuto()
    }
    val bigRestoreIcon = if (isCompactChrome) AppIcons.CropSquare() else AppIcons.FilterNone()
    val bigRestoreLabel = if (isCompactChrome) {
        stringResource(R.string.window_ctrl_big)
    } else {
        stringResource(R.string.window_ctrl_restore)
    }

    val hudProfile = LocalHudProfile.current
    val workspace = LocalHudWorkspace.current
    val tabComp = hudProfile.component(HudTargetId.TAB_BAR)
    val tabBarHeight = tabComp.heightDp.takeIf { it > 0 }?.coerceIn(30, 64)?.dp
        ?: if (isCompactChrome) 38.dp else 42.dp
    val tabBg = HudLayoutGeometry.parseHexColorOrNull(tabComp.backgroundHex, workspace.themeVariables)
        ?: palette.tabStripBackground

    Surface(
        modifier = modifier
            .fillMaxWidth((tabComp.widthPercent / 100f).coerceIn(0.4f, 1f))
            .height(tabBarHeight)
            .alpha(tabComp.opacity),
        color = tabBg
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val collapseWindowControls = maxWidth < 480.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = onTabSearch,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.CenterVertically)
                        .testTag("tab_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Search open tabs",
                        tint = palette.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isIncognitoSession) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.menuItemContainer,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.PrivacyTip(),
                                contentDescription = "Incognito mode active",
                                tint = palette.primaryText,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Private",
                                color = palette.primaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(scrollState),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    tabs.forEach { tab ->
                        val isActive = tab.id == activeTabId
                        DesktopTabChip(
                            tab = tab,
                            isActive = isActive,
                            favicon = favicons[tab.id],
                            isCompact = isCompactChrome,
                            onSelect = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) }
                        )
                    }

                    IconButton(
                        onClick = onNewTab,
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.CenterVertically)
                            .testTag("new_tab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New tab",
                            tint = palette.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (collapseWindowControls) {
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        WindowControlTooltipButton(
                            icon = AppIcons.MoreHoriz(),
                            label = stringResource(R.string.window_ctrl_overflow),
                            testTag = "window_controls_overflow_button",
                            tint = palette.windowControlText,
                            onClick = { overflowControlsOpen = true }
                        )
                        DropdownMenu(
                            expanded = overflowControlsOpen,
                            onDismissRequest = { overflowControlsOpen = false },
                            containerColor = palette.menuBackground,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Theme: ${themeMode.label}", color = palette.primaryText) },
                                leadingIcon = { Icon(themeIcon, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onCycleTheme()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.window_ctrl_minimize), color = palette.primaryText) },
                                leadingIcon = { Icon(AppIcons.Minimize(), contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onMinimizeWindow()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.window_ctrl_pip), color = palette.primaryText) },
                                leadingIcon = { Icon(AppIcons.Pip(), contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onSmallWindowPip()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(bigRestoreLabel, color = palette.primaryText) },
                                leadingIcon = { Icon(bigRestoreIcon, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onToggleBigRestore()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.window_ctrl_fullscreen), color = palette.primaryText) },
                                leadingIcon = { Icon(AppIcons.Fullscreen(), contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onFullscreenToggle()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.window_ctrl_close), color = palette.dangerRed) },
                                leadingIcon = { Icon(Icons.Default.Close, contentDescription = null, tint = palette.dangerRed, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    overflowControlsOpen = false
                                    onCloseWindow()
                                }
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WindowControlTooltipButton(
                            icon = themeIcon,
                            label = stringResource(R.string.window_ctrl_theme_toggle),
                            testTag = "window_theme_toggle_button",
                            tint = palette.windowControlText,
                            onClick = onCycleTheme
                        )
                        WindowControlTooltipButton(
                            icon = AppIcons.Minimize(),
                            label = stringResource(R.string.window_ctrl_minimize),
                            testTag = "window_minimize_button",
                            tint = palette.windowControlText,
                            onClick = onMinimizeWindow
                        )
                        WindowControlTooltipButton(
                            icon = AppIcons.Pip(),
                            label = stringResource(R.string.window_ctrl_pip),
                            testTag = "window_pip_button",
                            tint = palette.windowControlText,
                            onClick = onSmallWindowPip
                        )
                        WindowControlTooltipButton(
                            icon = bigRestoreIcon,
                            label = bigRestoreLabel,
                            testTag = "window_maximize_button",
                            tint = palette.windowControlText,
                            onClick = onToggleBigRestore
                        )
                        WindowControlTooltipButton(
                            icon = AppIcons.Fullscreen(),
                            label = stringResource(R.string.window_ctrl_fullscreen),
                            testTag = "window_fullscreen_button",
                            tint = palette.windowControlText,
                            onClick = onFullscreenToggle
                        )
                        WindowControlTooltipButton(
                            icon = Icons.Default.Close,
                            label = stringResource(R.string.window_ctrl_close),
                            testTag = "window_close_button",
                            tint = palette.windowControlText,
                            onClick = onCloseWindow
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WindowControlTooltipButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    tint: Color,
    onClick: () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .width(38.dp)
                .height(34.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DesktopTabChip(
    tab: BrowserTab,
    isActive: Boolean,
    favicon: Bitmap?,
    isCompact: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalChromePalette.current
    val bgColor = if (isActive) palette.activeTabBackground else palette.inactiveTabHover.copy(alpha = 0.45f)

    Surface(
        modifier = Modifier
            .widthIn(min = if (isCompact) 98.dp else 132.dp, max = if (isCompact) 168.dp else 216.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .clickable(onClick = onSelect)
            .testTag("tab_chip_${tab.id}"),
        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
        color = bgColor
    ) {
        Box(modifier = Modifier.fillMaxHeight()) {
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(palette.accentBlue)
                )
            }
            Row(
                modifier = Modifier
                    .padding(start = 10.dp, end = 6.dp)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    tab.isLoading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = palette.accentBlue
                        )
                    }
                    tab.isIncognito -> {
                        Icon(
                            imageVector = AppIcons.PrivacyTip(),
                            contentDescription = "Incognito tab",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    favicon != null -> {
                        Image(
                            bitmap = favicon.asImageBitmap(),
                            contentDescription = "Site icon",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = AppIcons.Language(),
                            contentDescription = "Webpage icon",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(Modifier.width(7.dp))

                Text(
                    text = tab.title.ifBlank { "New Tab" },
                    color = if (isActive) palette.primaryText else palette.secondaryText,
                    fontSize = if (isCompact) 11.5.sp else 12.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(4.dp))

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(onClick = onClose)
                        .testTag("close_tab_${tab.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tab ${tab.title}",
                        tint = palette.secondaryText,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
