package com.akash.desktopbrowser.hud

object HudPresetFactory {

    fun defaultActions(
        isDesktopVariant: Boolean,
        preset: HudPresetType = HudPresetType.STANDARD
    ): List<HudActionItemConfig> {
        val topToolbarIds = when (preset) {
            HudPresetType.MINIMAL -> listOf(HudActionId.BACK, HudActionId.RELOAD)
            HudPresetType.COMPACT -> listOf(HudActionId.HOME, HudActionId.RELOAD, HudActionId.SHIELD)
            HudPresetType.TOUCH_FRIENDLY -> listOf(HudActionId.HOME, HudActionId.RELOAD, HudActionId.SHIELD)
            HudPresetType.DESKTOP_PRO, HudPresetType.PRODUCTIVITY, HudPresetType.POWER_USER -> listOf(
                HudActionId.BACK,
                HudActionId.FORWARD,
                HudActionId.RELOAD,
                HudActionId.HOME,
                HudActionId.SHIELD,
                HudActionId.BOOKMARKS,
                HudActionId.DOWNLOADS,
                HudActionId.TRANSLATE
            )
            HudPresetType.STANDARD, HudPresetType.CUSTOM -> if (isDesktopVariant) {
                listOf(
                    HudActionId.BACK,
                    HudActionId.FORWARD,
                    HudActionId.RELOAD,
                    HudActionId.HOME,
                    HudActionId.SHIELD,
                    HudActionId.BOOKMARKS,
                    HudActionId.DOWNLOADS
                )
            } else {
                listOf(HudActionId.HOME, HudActionId.RELOAD, HudActionId.SHIELD)
            }
        }

        val quickActionIds = when (preset) {
            HudPresetType.PRODUCTIVITY -> listOf(
                HudActionId.NEW_TAB,
                HudActionId.BOOKMARKS,
                HudActionId.READ_LATER,
                HudActionId.FIND_IN_PAGE,
                HudActionId.TRANSLATE,
                HudActionId.SCREENSHOT
            )
            HudPresetType.POWER_USER -> listOf(
                HudActionId.NEW_TAB,
                HudActionId.NEW_INCOGNITO,
                HudActionId.BOOKMARK_TOGGLE,
                HudActionId.DESKTOP_MODE,
                HudActionId.USERSCRIPTS,
                HudActionId.VIEW_SOURCE,
                HudActionId.CLEAR_CACHE
            )
            else -> listOf(
                HudActionId.FORWARD,
                HudActionId.BOOKMARK_TOGGLE,
                HudActionId.DESKTOP_MODE,
                HudActionId.RELOAD
            )
        }

        val floatingIds = when (preset) {
            HudPresetType.POWER_USER, HudPresetType.TOUCH_FRIENDLY -> listOf(
                HudActionId.BACK,
                HudActionId.RELOAD,
                HudActionId.TAB_SWITCHER,
                HudActionId.NEW_TAB,
                HudActionId.BOOKMARK_TOGGLE
            )
            else -> listOf(
                HudActionId.BACK,
                HudActionId.RELOAD,
                HudActionId.TAB_SWITCHER,
                HudActionId.HOME
            )
        }

        val secondaryMenuIds = setOf(
            HudActionId.VIEW_SOURCE,
            HudActionId.PAGE_INFO,
            HudActionId.PRINT,
            HudActionId.OPEN_EXTERNAL,
            HudActionId.CLEAR_CACHE,
            HudActionId.USERSCRIPTS
        )

        val hiddenInMinimal = if (preset == HudPresetType.MINIMAL) {
            setOf(
                HudActionId.VIEW_SOURCE,
                HudActionId.USERSCRIPTS,
                HudActionId.PRINT,
                HudActionId.OPEN_EXTERNAL,
                HudActionId.SAVED_PAGES,
                HudActionId.READ_LATER
            )
        } else {
            emptySet()
        }

        return HudActionId.entries.mapIndexed { idx, action ->
            val placement = when {
                action in topToolbarIds -> ActionPlacement.TOOLBAR_TOP
                action in floatingIds && (preset == HudPresetType.POWER_USER || preset == HudPresetType.TOUCH_FRIENDLY) ->
                    ActionPlacement.TOOLBAR_FLOATING
                action in quickActionIds && (preset == HudPresetType.PRODUCTIVITY || preset == HudPresetType.POWER_USER) ->
                    ActionPlacement.QUICK_ACTIONS
                action in secondaryMenuIds -> ActionPlacement.SECONDARY_MENU
                else -> ActionPlacement.MAIN_MENU
            }
            HudActionItemConfig(
                id = action,
                placement = placement,
                visible = action !in hiddenInMinimal,
                enabled = true,
                pinned = action in topToolbarIds,
                orderIndex = idx,
                iconSizeDp = if (preset == HudPresetType.TOUCH_FRIENDLY) 22 else 20,
                fontSizeSp = if (preset == HudPresetType.TOUCH_FRIENDLY) 15 else 14
            )
        }
    }

    fun defaultPopups(isDesktopVariant: Boolean, preset: HudPresetType): Map<HudPopupId, PopupHudConfig> {
        val touchBoost = if (preset == HudPresetType.TOUCH_FRIENDLY) 4 else 0
        val compactReduce = if (preset == HudPresetType.COMPACT) 4 else 0
        return HudPopupId.entries.associateWith { popupId ->
            val baseSlot = when (popupId) {
                HudPopupId.SITE_SHIELD,
                HudPopupId.DOWNLOADS,
                HudPopupId.QUICK_ACTIONS -> HudPositionSlot.BOTTOM
                HudPopupId.MAIN_MENU -> if (preset == HudPresetType.TOUCH_FRIENDLY) HudPositionSlot.BOTTOM else HudPositionSlot.TOP
                else -> HudPositionSlot.CENTER
            }
            val baseWidth = if (isDesktopVariant) {
                when (popupId) {
                    HudPopupId.MAIN_MENU -> 340
                    HudPopupId.SITE_SHIELD, HudPopupId.DOWNLOADS -> 560
                    HudPopupId.SITE_SETTINGS -> 700
                    else -> 540
                }
            } else {
                when (popupId) {
                    HudPopupId.MAIN_MENU -> 300
                    else -> 480
                }
            }
            PopupHudConfig(
                id = popupId,
                enabled = true,
                widthPercent = if (isDesktopVariant) 84f else 95f,
                maxWidthDp = baseWidth,
                maxHeightDp = if (preset == HudPresetType.COMPACT) 440 else 560,
                positionSlot = baseSlot,
                alignment = HudAlignment.CENTER,
                animation = HudPopupAnimation.FADE,
                opacity = 0.99f,
                cornerRadiusDp = when (preset) {
                    HudPresetType.MINIMAL -> 14
                    HudPresetType.DESKTOP_PRO -> 12
                    HudPresetType.TOUCH_FRIENDLY -> 26
                    else -> 20
                },
                paddingDp = (14 + touchBoost - compactReduce / 2).coerceIn(8, 24),
                itemSpacingDp = (6 + touchBoost / 2 - compactReduce / 2).coerceIn(2, 16),
                itemHeightDp = (48 + touchBoost).coerceIn(44, 68),
                iconSizeDp = (20 + touchBoost / 2).coerceIn(16, 28),
                fontSizeSp = (14 + touchBoost / 4).coerceIn(12, 18),
                elevationDp = 8,
                expandSecondarySection = preset == HudPresetType.POWER_USER
            )
        }
    }

    fun createPresetProfile(
        preset: HudPresetType,
        isDesktopVariant: Boolean
    ): BrowserLayoutProfile {
        val touchMode = preset == HudPresetType.TOUCH_FRIENDLY
        val compactMode = preset == HudPresetType.COMPACT || preset == HudPresetType.MINIMAL

        val searchPos = when {
            preset == HudPresetType.TOUCH_FRIENDLY -> HudPositionSlot.BOTTOM
            else -> HudPositionSlot.TOP
        }

        val showTabBar = when (preset) {
            HudPresetType.MINIMAL -> false
            else -> true
        }
        val showBookmarksBar = when {
            preset == HudPresetType.DESKTOP_PRO || preset == HudPresetType.PRODUCTIVITY || preset == HudPresetType.POWER_USER -> true
            preset == HudPresetType.MINIMAL || preset == HudPresetType.COMPACT -> false
            else -> isDesktopVariant
        }
        val showSidePanel = when {
            preset == HudPresetType.DESKTOP_PRO && isDesktopVariant -> true
            preset == HudPresetType.PRODUCTIVITY && isDesktopVariant -> true
            else -> false
        }
        val showFloatingToolbar = preset == HudPresetType.POWER_USER || preset == HudPresetType.TOUCH_FRIENDLY
        val showQuickActionsBar = preset == HudPresetType.PRODUCTIVITY || preset == HudPresetType.POWER_USER
        val showBottomNav = !isDesktopVariant && preset != HudPresetType.MINIMAL

        val toolbarHeight = when {
            touchMode -> 56
            compactMode -> 42
            isDesktopVariant -> 48
            else -> 46
        }

        val topToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.TOP_TOOLBAR,
            visible = searchPos != HudPositionSlot.BOTTOM,
            positionSlot = HudPositionSlot.TOP,
            heightDp = toolbarHeight,
            paddingDp = if (compactMode) 4 else 6,
            itemSpacingDp = if (touchMode) 6 else 4,
            iconSizeDp = if (touchMode) 22 else 19
        )

        val bottomToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.BOTTOM_TOOLBAR,
            visible = searchPos == HudPositionSlot.BOTTOM,
            positionSlot = HudPositionSlot.BOTTOM,
            heightDp = toolbarHeight,
            paddingDp = 6,
            itemSpacingDp = if (touchMode) 6 else 4,
            iconSizeDp = if (touchMode) 22 else 19
        )

        val floatingToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.FLOATING_TOOLBAR,
            visible = showFloatingToolbar,
            positionSlot = HudPositionSlot.FLOATING,
            alignment = HudAlignment.CENTER,
            orientation = HudOrientation.HORIZONTAL,
            heightDp = 48,
            widthPercent = 66f,
            paddingDp = 8,
            itemSpacingDp = 8,
            cornerRadiusDp = 24,
            opacity = 0.94f,
            borderWidthDp = 1f,
            elevationDp = 8,
            iconSizeDp = 20,
            xOffsetDp = 0f,
            yOffsetDp = -74f
        )

        val quickActionsToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.QUICK_ACTIONS_TOOLBAR,
            visible = showQuickActionsBar,
            positionSlot = HudPositionSlot.TOP,
            heightDp = 40,
            paddingDp = 6,
            itemSpacingDp = 6,
            cornerRadiusDp = 12,
            elevationDp = 1,
            iconSizeDp = 17,
            fontSizeSp = 11
        )

        val navToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.NAVIGATION_TOOLBAR,
            visible = showBottomNav,
            positionSlot = HudPositionSlot.BOTTOM,
            heightDp = if (touchMode) 56 else 48,
            paddingDp = 4,
            itemSpacingDp = 4,
            iconSizeDp = if (touchMode) 22 else 19
        )

        val desktopToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.DESKTOP_TOOLBAR,
            visible = isDesktopVariant,
            positionSlot = HudPositionSlot.TOP,
            heightDp = toolbarHeight,
            iconSizeDp = 19
        )

        val mobileToolbar = ToolbarHudConfig(
            toolbarId = HudTargetId.MOBILE_TOOLBAR,
            visible = !isDesktopVariant,
            positionSlot = searchPos,
            heightDp = toolbarHeight,
            iconSizeDp = if (touchMode) 22 else 19
        )

        val searchBar = SearchBarHudConfig(
            visible = true,
            positionSlot = searchPos,
            standaloneBar = preset == HudPresetType.POWER_USER,
            widthPercent = 100f,
            heightDp = when {
                touchMode -> 44
                compactMode -> 34
                else -> 36
            },
            cornerRadiusDp = when (preset) {
                HudPresetType.DESKTOP_PRO -> 10
                HudPresetType.MINIMAL -> 22
                HudPresetType.TOUCH_FRIENDLY -> 24
                else -> 18
            },
            fontSizeSp = if (touchMode) 15 else 13,
            showSearchIcon = true,
            showSecurityIcon = true,
            showBookmarkIcon = preset != HudPresetType.MINIMAL,
            showMicIcon = preset == HudPresetType.PRODUCTIVITY || preset == HudPresetType.TOUCH_FRIENDLY,
            showEngineSelector = preset == HudPresetType.POWER_USER || preset == HudPresetType.PRODUCTIVITY,
            showZoomChip = isDesktopVariant || preset == HudPresetType.POWER_USER,
            showDesktopTogglePill = isDesktopVariant || preset == HudPresetType.POWER_USER,
            urlDisplayMode = if (preset == HudPresetType.MINIMAL) HudUrlDisplayMode.HOST_ONLY else HudUrlDisplayMode.FULL
        )

        val tabBarHeight = when {
            compactMode -> 34
            touchMode -> 46
            isDesktopVariant -> 42
            else -> 38
        }

        val components = buildMap {
            put(
                HudTargetId.TAB_BAR,
                HudComponentConfig(
                    id = HudTargetId.TAB_BAR,
                    visible = showTabBar,
                    positionSlot = HudPositionSlot.TOP,
                    heightDp = tabBarHeight,
                    cornerRadiusDp = if (isDesktopVariant) 10 else 8,
                    fontSizeSp = if (touchMode) 13 else 12,
                    iconSizeDp = 16,
                    orderIndex = 0
                )
            )
            put(
                HudTargetId.TOP_TOOLBAR,
                HudComponentConfig(
                    id = HudTargetId.TOP_TOOLBAR,
                    visible = topToolbar.visible,
                    positionSlot = HudPositionSlot.TOP,
                    heightDp = topToolbar.heightDp,
                    orderIndex = 1
                )
            )
            put(
                HudTargetId.BOOKMARK_BAR,
                HudComponentConfig(
                    id = HudTargetId.BOOKMARK_BAR,
                    visible = showBookmarksBar,
                    positionSlot = HudPositionSlot.TOP,
                    heightDp = 30,
                    fontSizeSp = 11,
                    orderIndex = 2
                )
            )
            put(
                HudTargetId.SEARCH_BAR,
                HudComponentConfig(
                    id = HudTargetId.SEARCH_BAR,
                    visible = searchBar.visible,
                    positionSlot = searchBar.positionSlot,
                    heightDp = searchBar.heightDp,
                    widthPercent = searchBar.widthPercent,
                    cornerRadiusDp = searchBar.cornerRadiusDp,
                    fontSizeSp = searchBar.fontSizeSp,
                    orderIndex = 3
                )
            )
            put(
                HudTargetId.QUICK_ACTIONS_TOOLBAR,
                HudComponentConfig(
                    id = HudTargetId.QUICK_ACTIONS_TOOLBAR,
                    visible = showQuickActionsBar,
                    positionSlot = HudPositionSlot.TOP,
                    heightDp = 40,
                    orderIndex = 4
                )
            )
            put(
                HudTargetId.SIDE_PANEL,
                HudComponentConfig(
                    id = HudTargetId.SIDE_PANEL,
                    visible = showSidePanel,
                    positionSlot = HudPositionSlot.LEFT,
                    heightDp = 0,
                    widthPercent = 28f,
                    cornerRadiusDp = 0,
                    orderIndex = 5
                )
            )
            put(
                HudTargetId.HOMEPAGE,
                HudComponentConfig(
                    id = HudTargetId.HOMEPAGE,
                    visible = true,
                    positionSlot = HudPositionSlot.CENTER,
                    paddingDp = if (compactMode) 12 else 20,
                    itemSpacingDp = if (compactMode) 12 else 18,
                    cornerRadiusDp = if (touchMode) 22 else 16,
                    orderIndex = 6
                )
            )
            put(
                HudTargetId.BOTTOM_TOOLBAR,
                HudComponentConfig(
                    id = HudTargetId.BOTTOM_TOOLBAR,
                    visible = bottomToolbar.visible,
                    positionSlot = HudPositionSlot.BOTTOM,
                    heightDp = bottomToolbar.heightDp,
                    orderIndex = 7
                )
            )
            put(
                HudTargetId.BOTTOM_NAV_BAR,
                HudComponentConfig(
                    id = HudTargetId.BOTTOM_NAV_BAR,
                    visible = showBottomNav,
                    positionSlot = HudPositionSlot.BOTTOM,
                    heightDp = navToolbar.heightDp,
                    orderIndex = 8
                )
            )
            put(
                HudTargetId.FLOATING_TOOLBAR,
                HudComponentConfig(
                    id = HudTargetId.FLOATING_TOOLBAR,
                    visible = showFloatingToolbar,
                    positionSlot = HudPositionSlot.FLOATING,
                    heightDp = 48,
                    widthPercent = 66f,
                    cornerRadiusDp = 24,
                    opacity = 0.94f,
                    elevationDp = 8,
                    xOffsetDp = 0f,
                    yOffsetDp = -74f,
                    orderIndex = 9
                )
            )
            put(
                HudTargetId.FIND_BAR,
                HudComponentConfig(
                    id = HudTargetId.FIND_BAR,
                    visible = true,
                    positionSlot = HudPositionSlot.TOP,
                    heightDp = 48,
                    cornerRadiusDp = 14,
                    orderIndex = 10
                )
            )
            put(
                HudTargetId.STATUS_PROGRESS,
                HudComponentConfig(
                    id = HudTargetId.STATUS_PROGRESS,
                    visible = true,
                    heightDp = 3,
                    orderIndex = 11
                )
            )
            put(
                HudTargetId.FLOATING_ACTION_PILL,
                HudComponentConfig(
                    id = HudTargetId.FLOATING_ACTION_PILL,
                    visible = showFloatingToolbar,
                    positionSlot = HudPositionSlot.FLOATING,
                    cornerRadiusDp = 24,
                    orderIndex = 12
                )
            )
        }

        val regionOrder = if (searchPos == HudPositionSlot.BOTTOM) {
            listOf(
                HudTargetId.TAB_BAR,
                HudTargetId.QUICK_ACTIONS_TOOLBAR,
                HudTargetId.BOOKMARK_BAR,
                HudTargetId.WEB_VIEWPORT,
                HudTargetId.SEARCH_BAR,
                HudTargetId.BOTTOM_TOOLBAR,
                HudTargetId.BOTTOM_NAV_BAR
            )
        } else {
            listOf(
                HudTargetId.TAB_BAR,
                HudTargetId.TOP_TOOLBAR,
                HudTargetId.BOOKMARK_BAR,
                HudTargetId.SEARCH_BAR,
                HudTargetId.QUICK_ACTIONS_TOOLBAR,
                HudTargetId.WEB_VIEWPORT,
                HudTargetId.BOTTOM_NAV_BAR
            )
        }

        return BrowserLayoutProfile(
            name = "${preset.label} (${if (isDesktopVariant) "Desktop" else "Mobile"})",
            isDesktopVariant = isDesktopVariant,
            showTabBar = showTabBar,
            showBookmarkBar = showBookmarksBar,
            showBottomNavBar = showBottomNav,
            showFloatingToolbar = showFloatingToolbar,
            showQuickActionsBar = showQuickActionsBar,
            showSidePanel = showSidePanel,
            sidePanelTab = SidePanelTab.BOOKMARKS,
            sidePanelWidthDp = if (preset == HudPresetType.POWER_USER) 290 else 256,
            sidePanelOnRight = preset == HudPresetType.PRODUCTIVITY,
            gridSnapEnabled = true,
            gridSizeDp = 8,
            preventCollisions = true,
            regionOrder = regionOrder,
            components = components,
            toolbars = mapOf(
                HudTargetId.TOP_TOOLBAR to topToolbar,
                HudTargetId.BOTTOM_TOOLBAR to bottomToolbar,
                HudTargetId.NAVIGATION_TOOLBAR to navToolbar,
                HudTargetId.DESKTOP_TOOLBAR to desktopToolbar,
                HudTargetId.MOBILE_TOOLBAR to mobileToolbar,
                HudTargetId.FLOATING_TOOLBAR to floatingToolbar,
                HudTargetId.QUICK_ACTIONS_TOOLBAR to quickActionsToolbar
            ),
            searchBar = searchBar,
            actions = defaultActions(isDesktopVariant = isDesktopVariant, preset = preset),
            popups = defaultPopups(isDesktopVariant = isDesktopVariant, preset = preset)
        )
    }

    fun createPresetWorkspace(preset: HudPresetType): HudWorkspaceState = HudWorkspaceState(
        activeModeOverride = HudProfileMode.AUTO,
        selectedPreset = preset,
        mobileProfile = createPresetProfile(preset, isDesktopVariant = false),
        desktopProfile = createPresetProfile(preset, isDesktopVariant = true),
        savedLayouts = emptyList(),
        themeVariables = HudWorkspaceState.defaultThemeVariables()
    )
}
