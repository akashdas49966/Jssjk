package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.manager.IncognitoManager
import com.akash.desktopbrowser.model.BookmarkItem
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.HistoryItem
import com.akash.desktopbrowser.model.HomepageBackground
import com.akash.desktopbrowser.model.ShortcutItem
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette

import com.akash.desktopbrowser.model.WallpaperScale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopHomepage(
    isIncognito: Boolean,
    settings: BrowserSettings,
    shortcuts: List<ShortcutItem>,
    bookmarks: List<BookmarkItem>,
    recentHistory: List<HistoryItem>,
    customBackgroundBitmap: ImageBitmap?,
    onSearchSubmit: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddShortcut: () -> Unit,
    onDeleteShortcut: (String) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenGoogleApps: () -> Unit,
    onOpenIncognitoInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    var searchQuery by remember { mutableStateOf("") }
    val scroll = rememberScrollState()

    val hasCustomWallpaper = !isIncognito &&
        settings.homepageBackground == HomepageBackground.CUSTOM_IMAGE &&
        customBackgroundBitmap != null

    val isDarkCanvas = isIncognito || settings.homepageBackground.isDark || palette.isDark || hasCustomWallpaper
    val bgColor = when {
        palette.isAmoledBlack -> Color(0xFF000000)
        isIncognito -> Color(0xFF202124)
        palette.isDark && settings.homepageBackground == HomepageBackground.CLEAN_WHITE -> palette.activeTabBackground
        settings.homepageBackground != HomepageBackground.CUSTOM_IMAGE -> Color(settings.homepageBackground.colorHex)
        else -> palette.activeTabBackground
    }
    val textColor = if (isDarkCanvas) Color(0xFFE8EAED) else Color(0xFF202124)
    val subTextColor = if (isDarkCanvas) Color(0xFFD2D5DB) else Color(0xFF5F6368)
    val cardBg = when {
        palette.isAmoledBlack -> Color(0xFF0B0B0D)
        hasCustomWallpaper -> Color(0xFF1E1F22).copy(alpha = 0.86f)
        isDarkCanvas -> Color(0xFF292A2D).copy(alpha = 0.92f)
        else -> Color(0xFFF8F9FA).copy(alpha = 0.96f)
    }

    val wallpaperScale = when (settings.wallpaperScale) {
        WallpaperScale.COVER -> ContentScale.Crop
        WallpaperScale.CONTAIN -> ContentScale.Fit
        WallpaperScale.CENTER -> ContentScale.None
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (hasCustomWallpaper) {
            Image(
                bitmap = customBackgroundBitmap!!,
                contentDescription = "Custom homepage background",
                contentScale = wallpaperScale,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isIncognito) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF35363A),
                        modifier = Modifier
                            .clickable(onClick = onOpenIncognitoInfo)
                            .testTag("incognito_disclosure_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.PrivacyTip(),
                                contentDescription = "Incognito notice",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Private Session Info", color = Color.White, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = "Gmail",
                    color = textColor,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenUrl("https://mail.google.com") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("home_gmail_link")
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Images",
                    color = textColor,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenUrl("https://www.google.com/imghp") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("home_images_link")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onOpenGoogleApps,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("home_apps_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Apps(),
                        contentDescription = "Google Apps",
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            if (isIncognito) {
                Icon(
                    imageVector = AppIcons.PrivacyTip(),
                    contentDescription = "Incognito icon",
                    tint = Color(0xFFE8EAED),
                    modifier = Modifier.size(54.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "You've gone Incognito",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = IncognitoManager.PRIVACY_LIMITATION_SUMMARY,
                    color = Color(0xFFBDC1C6),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 540.dp)
                )
            } else {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("A") }
                        withStyle(SpanStyle(color = Color(0xFFEA4335))) { append("K") }
                        withStyle(SpanStyle(color = Color(0xFFFBBC05))) { append("A") }
                        withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("S") }
                        withStyle(SpanStyle(color = Color(0xFF34A853))) { append("H") }
                    },
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "DESKTOP BROWSER",
                    color = subTextColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.5.sp
                )
            }

            Spacer(Modifier.height(22.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                color = if (isDarkCanvas) Color(0xFF303134) else Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, if (isDarkCanvas) Color(0xFF47494E) else Color(0xFFDADCE0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = subTextColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search ${settings.searchEngine.displayName} or type a URL",
                                color = subTextColor,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = textColor, fontSize = 14.sp),
                            cursorBrush = SolidColor(palette.accentBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchQuery.isNotBlank()) {
                                        onSearchSubmit(searchQuery)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )
                    }
                    IconButton(
                        onClick = onVoiceSearch,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("home_voice_search_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Mic(),
                            contentDescription = "Voice search",
                            tint = palette.accentBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            if (settings.showHomepageShortcuts && !isIncognito) {
                FlowRow(
                    modifier = Modifier.widthIn(max = 580.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    shortcuts.forEach { shortcut ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenUrl(shortcut.url) }
                                .padding(6.dp)
                                .testTag("shortcut_tile_${shortcut.id}")
                        ) {
                            Box(modifier = Modifier.size(46.dp)) {
                                Surface(
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    color = cardBg,
                                    border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.5f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = shortcut.title.take(1).uppercase(),
                                            color = palette.accentBlue,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(Alignment.TopEnd)
                                        .clickable { onDeleteShortcut(shortcut.id) },
                                    shape = CircleShape,
                                    color = palette.dividerColor
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove shortcut ${shortcut.title}",
                                            tint = textColor,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = shortcut.title,
                                color = textColor,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onAddShortcut)
                            .padding(6.dp)
                            .testTag("add_shortcut_tile")
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = cardBg,
                            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.5f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add shortcut",
                                    tint = textColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Add shortcut",
                            color = textColor,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!isIncognito && (bookmarks.isNotEmpty() || (settings.showRecentlyVisited && recentHistory.isNotEmpty()))) {
                Spacer(Modifier.height(22.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (bookmarks.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = AppIcons.Bookmarks(),
                                        contentDescription = "Bookmarks",
                                        tint = palette.accentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Pinned Bookmarks",
                                        color = textColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    bookmarks.take(8).forEach { bm ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isDarkCanvas) Color(0xFF35363A) else Color.White,
                                            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.5f)),
                                            modifier = Modifier.clickable { onOpenUrl(bm.url) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Language(),
                                                    contentDescription = null,
                                                    tint = subTextColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = bm.title,
                                                    color = textColor,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 150.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (settings.showRecentlyVisited && recentHistory.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, palette.dividerColor.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = AppIcons.History(),
                                        contentDescription = "Recently visited",
                                        tint = palette.accentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Recently Visited",
                                        color = textColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                recentHistory.distinctBy { it.url }.take(5).forEach { h ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onOpenUrl(h.url) }
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = h.title,
                                            color = textColor,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = h.url.removePrefix("https://").removePrefix("http://"),
                                            color = subTextColor,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 180.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(68.dp))
        }

        if (!isIncognito) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, palette.dividerColor),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenDownloads)
                        .testTag("home_downloads_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.Download(),
                            contentDescription = "Downloads",
                            tint = palette.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Downloads", color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, palette.dividerColor),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenCustomize)
                        .testTag("home_customize_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.Palette(),
                            contentDescription = "Customize homepage",
                            tint = palette.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Customize", color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
