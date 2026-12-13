package com.akash.desktopbrowser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.akash.desktopbrowser.model.AppThemeMode

@Immutable
data class ChromeDesktopPalette(
    val isDark: Boolean,
    val isIncognito: Boolean,
    val tabStripBackground: Color,
    val activeTabBackground: Color,
    val inactiveTabHover: Color,
    val toolbarBackground: Color,
    val bookmarkBarBackground: Color,
    val addressBarFill: Color,
    val addressBarBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accentBlue: Color,
    val dividerColor: Color,
    val secureGreen: Color,
    val dangerRed: Color,
    val surfaceCard: Color,
    val windowControlText: Color
)

private val LightChromePalette = ChromeDesktopPalette(
    isDark = false,
    isIncognito = false,
    tabStripBackground = Color(0xFFDEE1E6),
    activeTabBackground = Color(0xFFFFFFFF),
    inactiveTabHover = Color(0xFFD0D4DB),
    toolbarBackground = Color(0xFFFFFFFF),
    bookmarkBarBackground = Color(0xFFFFFFFF),
    addressBarFill = Color(0xFFF1F3F4),
    addressBarBorder = Color(0xFFDADCE0),
    primaryText = Color(0xFF202124),
    secondaryText = Color(0xFF5F6368),
    accentBlue = Color(0xFF1A73E8),
    dividerColor = Color(0xFFDADCE0),
    secureGreen = Color(0xFF1E8E3E),
    dangerRed = Color(0xFFD93025),
    surfaceCard = Color(0xFFF8F9FA),
    windowControlText = Color(0xFF3C4043)
)

private val DarkChromePalette = ChromeDesktopPalette(
    isDark = true,
    isIncognito = false,
    tabStripBackground = Color(0xFF202124),
    activeTabBackground = Color(0xFF35363A),
    inactiveTabHover = Color(0xFF2B2C2F),
    toolbarBackground = Color(0xFF35363A),
    bookmarkBarBackground = Color(0xFF35363A),
    addressBarFill = Color(0xFF202124),
    addressBarBorder = Color(0xFF5F6368),
    primaryText = Color(0xFFE8EAED),
    secondaryText = Color(0xFF9AA0A6),
    accentBlue = Color(0xFF8AB4F8),
    dividerColor = Color(0xFF4A4D52),
    secureGreen = Color(0xFF81C995),
    dangerRed = Color(0xFFF28B82),
    surfaceCard = Color(0xFF292A2D),
    windowControlText = Color(0xFFE8EAED)
)

private val IncognitoChromePalette = ChromeDesktopPalette(
    isDark = true,
    isIncognito = true,
    tabStripBackground = Color(0xFF1B1B1D),
    activeTabBackground = Color(0xFF323336),
    inactiveTabHover = Color(0xFF262729),
    toolbarBackground = Color(0xFF323336),
    bookmarkBarBackground = Color(0xFF323336),
    addressBarFill = Color(0xFF1F2022),
    addressBarBorder = Color(0xFF6B6E75),
    primaryText = Color(0xFFF1F3F4),
    secondaryText = Color(0xFFBDC1C6),
    accentBlue = Color(0xFF8AB4F8),
    dividerColor = Color(0xFF47494E),
    secureGreen = Color(0xFF81C995),
    dangerRed = Color(0xFFF28B82),
    surfaceCard = Color(0xFF252629),
    windowControlText = Color(0xFFF1F3F4)
)

val LocalChromePalette = staticCompositionLocalOf { LightChromePalette }

private val MaterialLightColors = lightColorScheme(
    primary = Color(0xFF1A73E8),
    onPrimary = Color.White,
    secondary = Color(0xFF5F6368),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F3F4),
    onBackground = Color(0xFF202124),
    onSurface = Color(0xFF202124),
    error = Color(0xFFD93025)
)

private val MaterialDarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF202124),
    secondary = Color(0xFF9AA0A6),
    background = Color(0xFF202124),
    surface = Color(0xFF35363A),
    surfaceVariant = Color(0xFF292A2D),
    onBackground = Color(0xFFE8EAED),
    onSurface = Color(0xFFE8EAED),
    error = Color(0xFFF28B82)
)

@Composable
fun AkashDesktopTheme(
    themeMode: AppThemeMode,
    isIncognito: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when {
        isIncognito -> true
        themeMode == AppThemeMode.DARK -> true
        themeMode == AppThemeMode.LIGHT -> false
        else -> systemDark
    }

    val chromePalette = when {
        isIncognito -> IncognitoChromePalette
        useDark -> DarkChromePalette
        else -> LightChromePalette
    }

    CompositionLocalProvider(LocalChromePalette provides chromePalette) {
        MaterialTheme(
            colorScheme = if (useDark) MaterialDarkColors else MaterialLightColors,
            content = content
        )
    }
}
