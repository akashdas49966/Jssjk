package com.akash.desktopbrowser.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.model.BrowserTab
import com.akash.desktopbrowser.ui.theme.LocalChromePalette

@Composable
fun BrowserTabBar(
    tabs: List<BrowserTab>,
    activeTabId: String,
    favicons: Map<String, Bitmap>,
    isIncognitoSession: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onTabSearch: () -> Unit,
    onMinimizeWindow: () -> Unit,
    onMaximizeWindow: () -> Unit,
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        color = palette.tabStripBackground
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = onTabSearch,
                modifier = Modifier
                    .size(28.dp)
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
                    color = Color(0xFF424347),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = "Incognito mode active",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Incognito",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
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
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEach { tab ->
                    val isActive = tab.id == activeTabId
                    DesktopTabChip(
                        tab = tab,
                        isActive = isActive,
                        favicon = favicons[tab.id],
                        onSelect = { onSelectTab(tab.id) },
                        onClose = { onCloseTab(tab.id) }
                    )
                }

                IconButton(
                    onClick = onNewTab,
                    modifier = Modifier
                        .size(28.dp)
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

            Row(
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DesktopWindowButton(
                    symbol = "─",
                    contentDescription = "Minimize browser window",
                    testTag = "window_minimize_button",
                    onClick = onMinimizeWindow
                )
                DesktopWindowButton(
                    symbol = "□",
                    contentDescription = "Maximize or restore browser window",
                    testTag = "window_maximize_button",
                    onClick = onMaximizeWindow
                )
                DesktopWindowButton(
                    symbol = "✕",
                    contentDescription = "Close active tab or window",
                    testTag = "window_close_button",
                    isClose = true,
                    onClick = onCloseWindow
                )
            }
        }
    }
}

@Composable
private fun DesktopTabChip(
    tab: BrowserTab,
    isActive: Boolean,
    favicon: Bitmap?,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalChromePalette.current
    val bgColor = if (isActive) palette.activeTabBackground else Color.Transparent

    Surface(
        modifier = Modifier
            .widthIn(min = 128.dp, max = 210.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp))
            .clickable(onClick = onSelect)
            .testTag("tab_chip_${tab.id}"),
        shape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp),
        color = bgColor
    ) {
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
                        imageVector = Icons.Default.PrivacyTip,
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
                        imageVector = Icons.Default.Language,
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
                fontSize = 12.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(10.dp))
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

@Composable
private fun DesktopWindowButton(
    symbol: String,
    contentDescription: String,
    testTag: String,
    isClose: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalChromePalette.current
    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 26.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isClose) Color.Transparent else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (isClose) palette.windowControlText else palette.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
