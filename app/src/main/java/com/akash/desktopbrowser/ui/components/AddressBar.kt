package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.akash.desktopbrowser.hud.HudAlignment
import com.akash.desktopbrowser.hud.HudFontFamily
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudUrlDisplayMode
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.model.BrowserConstants
import com.akash.desktopbrowser.model.SearchShortcut
import com.akash.desktopbrowser.model.SuggestionItem
import com.akash.desktopbrowser.security.SecurityUtils
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.akash.desktopbrowser.ui.theme.LocalChromePalette
import com.example.R

private class BarPopupPositionProvider(
    private val showAbove: Boolean,
    private val gapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = if (showAbove) {
            (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(0)
        } else {
            (anchorBounds.bottom + gapPx).coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
        }
        return IntOffset(x, y)
    }
}

@Composable
fun AddressBar(
    input: String,
    currentUrl: String,
    searchEngineName: String,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    isCompactChrome: Boolean,
    zoomPercent: Int,
    hasSslError: Boolean,
    suggestions: List<SuggestionItem>,
    showSuggestions: Boolean,
    focusRequester: FocusRequester,
    isBottomBar: Boolean = false,
    gestureSwipeTabSwitchEnabled: Boolean = true,
    onSwipeNextTab: () -> Unit = {},
    onSwipePrevTab: () -> Unit = {},
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onSuggestionSelected: (SuggestionItem) -> Unit,
    onDismissSuggestions: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onZoomClick: () -> Unit,
    onSecurityBadgeClick: () -> Unit,
    onVoiceSearch: () -> Unit = {},
    onCycleSearchEngine: () -> Unit = {},
    pageTitle: String = "",
    modifier: Modifier = Modifier
) {
    val palette = LocalChromePalette.current
    val hudProfile = LocalHudProfile.current
    val workspace = LocalHudWorkspace.current
    val sb = hudProfile.searchBar
    val suggestPopup = hudProfile.popup(HudPopupId.SEARCH_SUGGESTIONS)
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    var isFocused by remember { mutableStateOf(false) }

    val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
    val isHome = currentUrl == BrowserConstants.HOME_URL || currentUrl.isBlank()

    val showShortcutHints = isFocused && input.trimStart().startsWith("@")
    val matchingShortcuts = remember(input) {
        val prefix = input.trimStart().substringBefore(' ').lowercase()
        if (prefix.startsWith("@")) {
            SearchShortcut.entries.filter { it.keyword.startsWith(prefix) }
        } else {
            emptyList()
        }
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }
    var triggeredSwipe by remember { mutableStateOf(false) }

    val swipeModifier = if (gestureSwipeTabSwitchEnabled) {
        Modifier.pointerInput(gestureSwipeTabSwitchEnabled) {
            detectHorizontalDragGestures(
                onDragStart = {
                    dragAccum = 0f
                    triggeredSwipe = false
                },
                onHorizontalDrag = { _, dragAmount ->
                    if (!triggeredSwipe) {
                        dragAccum += dragAmount
                        if (dragAccum > 80f) {
                            triggeredSwipe = true
                            onSwipePrevTab()
                        } else if (dragAccum < -80f) {
                            triggeredSwipe = true
                            onSwipeNextTab()
                        }
                    }
                },
                onDragEnd = {
                    dragAccum = 0f
                    triggeredSwipe = false
                },
                onDragCancel = {
                    dragAccum = 0f
                    triggeredSwipe = false
                }
            )
        }
    } else {
        Modifier
    }

    val popupGapPx = remember(density) { with(density) { 6.dp.roundToPx() } }
    val popupPositionProvider = remember(isBottomBar, popupGapPx) {
        BarPopupPositionProvider(showAbove = isBottomBar, gapPx = popupGapPx)
    }

    val resolvedBg = HudLayoutGeometry.parseHexColorOrNull(sb.backgroundHex, workspace.themeVariables)
        ?: palette.addressBarFill
    val resolvedBorder = HudLayoutGeometry.parseHexColorOrNull(sb.borderHex, workspace.themeVariables)
        ?: palette.addressBarBorder.copy(alpha = 0.65f)
    val resolvedText = HudLayoutGeometry.parseHexColorOrNull(sb.textColorHex, workspace.themeVariables)
        ?: palette.primaryText
    val resolvedFontFamily = when (sb.fontFamily) {
        HudFontFamily.DEFAULT -> FontFamily.Default
        HudFontFamily.SANS -> FontFamily.SansSerif
        HudFontFamily.SERIF -> FontFamily.Serif
        HudFontFamily.MONO -> FontFamily.Monospace
    }
    val resolvedTextAlign = when (sb.textAlignment) {
        HudAlignment.CENTER -> TextAlign.Center
        HudAlignment.END -> TextAlign.End
        else -> TextAlign.Start
    }
    val effectiveHeight = sb.heightDp.coerceIn(32, 64).dp
    val effectiveFontSp = if (sb.fontSizeSp > 0) sb.fontSizeSp.sp else (if (isCompactChrome) 13.sp else 13.5.sp)
    val unfocusedDisplay = remember(input, currentUrl, pageTitle, sb.urlDisplayMode, isHome) {
        if (input.isEmpty() || isHome) ""
        else when (sb.urlDisplayMode) {
            HudUrlDisplayMode.FULL -> input
            HudUrlDisplayMode.HOST_ONLY -> SecurityUtils.extractHost(currentUrl).ifBlank { input }
            HudUrlDisplayMode.TITLE_AND_HOST -> {
                val host = SecurityUtils.extractHost(currentUrl)
                val titleClean = pageTitle.trim()
                if (titleClean.isNotBlank() && host.isNotBlank() && !titleClean.equals(host, true)) {
                    "$titleClean • $host"
                } else {
                    host.ifBlank { input }
                }
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(sb.widthPercent / 100f)
                .height(effectiveHeight)
                .alpha(sb.opacity)
                .then(swipeModifier),
            shape = RoundedCornerShape(sb.cornerRadiusDp.dp),
            color = resolvedBg,
            shadowElevation = sb.elevationDp.dp,
            border = if (sb.borderWidthDp > 0f || isFocused) {
                BorderStroke(
                    width = if (isFocused) (sb.borderWidthDp + 0.5f).coerceAtLeast(1.5f).dp else sb.borderWidthDp.dp,
                    color = if (isFocused) palette.accentBlue else resolvedBorder
                )
            } else {
                null
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sb.paddingDp.coerceIn(6, 20).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sb.showEngineSelector && !sb.engineSelectorOnRight) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentBlue.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCycleSearchEngine)
                            .testTag("search_engine_pill_button")
                    ) {
                        Text(
                            text = searchEngineName.take(6),
                            color = palette.accentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                if (sb.showSecurityIcon) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable(onClick = onSecurityBadgeClick)
                            .testTag("security_badge_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            hasSslError -> Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "SSL certificate error",
                                tint = palette.dangerRed,
                                modifier = Modifier.size(16.dp)
                            )
                            isHome && sb.showSearchIcon && !sb.searchIconOnRight -> Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search or enter URL",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            isHttps -> Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Secure HTTPS connection",
                                tint = palette.secureGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            else -> Icon(
                                imageVector = AppIcons.Language(),
                                contentDescription = "Unencrypted HTTP connection",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else if (sb.showSearchIcon && !sb.searchIconOnRight) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isFocused = it.isFocused },
                    contentAlignment = when (sb.textAlignment) {
                        HudAlignment.CENTER -> Alignment.Center
                        HudAlignment.END -> Alignment.CenterEnd
                        else -> Alignment.CenterStart
                    }
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = stringResource(R.string.address_placeholder, searchEngineName),
                            color = palette.secondaryText,
                            fontSize = effectiveFontSp,
                            fontFamily = resolvedFontFamily,
                            textAlign = resolvedTextAlign,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    BasicTextField(
                        value = if (isFocused) input else unfocusedDisplay,
                        onValueChange = onInputChange,
                        singleLine = true,
                        enabled = sb.enabled,
                        textStyle = TextStyle(
                            color = resolvedText,
                            fontSize = effectiveFontSp,
                            fontFamily = resolvedFontFamily,
                            textAlign = resolvedTextAlign
                        ),
                        cursorBrush = SolidColor(palette.accentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                focusManager.clearFocus()
                                onSubmit(input)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("address_bar_input")
                    )
                }

                if (sb.showClearIcon && input.isNotEmpty() && isFocused) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { onInputChange("") }
                            .testTag("clear_address_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear address bar",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }

                if (sb.showSearchIcon && sb.searchIconOnRight) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { onSubmit(input) }
                            .testTag("address_search_right_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = palette.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (sb.showMicIcon) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable(onClick = onVoiceSearch)
                            .testTag("address_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Mic(),
                            contentDescription = "Voice search",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (sb.showEngineSelector && sb.engineSelectorOnRight) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentBlue.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCycleSearchEngine)
                            .testTag("search_engine_pill_button")
                    ) {
                        Text(
                            text = searchEngineName.take(6),
                            color = palette.accentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                if (sb.showZoomChip && zoomPercent != 100 && !isCompactChrome) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.toolbarBackground,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onZoomClick)
                            .testTag("zoom_pill_button")
                    ) {
                        Text(
                            text = "$zoomPercent%",
                            color = palette.secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (sb.showDesktopTogglePill && !isCompactChrome) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDesktopMode) palette.accentBlue.copy(alpha = 0.14f) else palette.toolbarBackground,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleDesktopMode)
                            .testTag("desktop_mode_toggle_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.DesktopWindows(),
                                contentDescription = if (isDesktopMode) "Desktop user agent active" else "Mobile user agent active",
                                tint = if (isDesktopMode) palette.accentBlue else palette.secondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (isDesktopMode) "PC" else "Mob",
                                color = if (isDesktopMode) palette.accentBlue else palette.secondaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (sb.showBookmarkIcon) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onToggleBookmark)
                            .testTag("bookmark_star_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Star else AppIcons.StarBorder(),
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark this page",
                            tint = if (isBookmarked) palette.accentBlue else palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        val showPopup = (showSuggestions && suggestions.isNotEmpty()) ||
            (showShortcutHints && matchingShortcuts.isNotEmpty())

        if (showPopup && suggestPopup.enabled) {
            Popup(
                popupPositionProvider = popupPositionProvider,
                onDismissRequest = onDismissSuggestions,
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(suggestPopup.cornerRadiusDp.coerceIn(8, 28).dp),
                    color = HudLayoutGeometry.parseHexColorOrNull(suggestPopup.backgroundHex, workspace.themeVariables)
                        ?: palette.menuBackground,
                    shadowElevation = suggestPopup.elevationDp.dp,
                    border = BorderStroke(
                        suggestPopup.borderWidthDp.coerceAtLeast(0.5f).dp,
                        HudLayoutGeometry.parseHexColorOrNull(suggestPopup.borderHex, workspace.themeVariables)
                            ?: palette.dividerColor.copy(alpha = 0.75f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth((suggestPopup.widthPercent / 100f).coerceIn(0.6f, 0.98f))
                        .alpha(suggestPopup.opacity)
                        .padding(horizontal = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        if (matchingShortcuts.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                matchingShortcuts.forEach { sc ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.accentBlue.copy(alpha = 0.14f),
                                        modifier = Modifier.clickable {
                                            onInputChange("${sc.keyword} ")
                                        }
                                    ) {
                                        Text(
                                            text = "${sc.keyword} ${sc.label}",
                                            color = palette.accentBlue,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            if (suggestions.isNotEmpty()) {
                                HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.45f))
                            }
                        }

                        if (showSuggestions) {
                            suggestions.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = sb.suggestionDensityDp.coerceIn(40, 72).dp)
                                        .clickable {
                                            focusManager.clearFocus()
                                            onSuggestionSelected(item)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.url != null) AppIcons.Language() else Icons.Default.Search,
                                        contentDescription = "Suggestion",
                                        tint = if (item.url != null) palette.accentBlue else palette.secondaryText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.text,
                                            color = palette.primaryText,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!item.subtitle.isNullOrBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                color = palette.secondaryText,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (idx < suggestions.lastIndex) {
                                    HorizontalDivider(
                                        color = palette.dividerColor.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
