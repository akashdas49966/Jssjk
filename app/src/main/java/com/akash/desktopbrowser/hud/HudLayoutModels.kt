package com.akash.desktopbrowser.hud

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

enum class HudProfileMode(val id: String, val label: String) {
    AUTO("auto", "Auto (Match Mode)"),
    MOBILE("mobile", "Mobile UI"),
    DESKTOP("desktop", "Desktop UI");

    companion object {
        fun fromId(id: String?): HudProfileMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

enum class HudPresetType(val id: String, val label: String, val subtitle: String) {
    MINIMAL("minimal", "Minimal", "Distraction-free chrome with essential controls"),
    COMPACT("compact", "Compact", "Space-saving bars maximized for small screens"),
    STANDARD("standard", "Standard", "Balanced default Mobile and Desktop browser layout"),
    DESKTOP_PRO("desktop_pro", "Desktop Pro", "Full workstation bar, side panel, and bookmarks"),
    PRODUCTIVITY("productivity", "Productivity", "Quick actions strip, side tools, pinned utilities"),
    POWER_USER("power_user", "Power User", "All toolbars, floating controls, and dense actions"),
    TOUCH_FRIENDLY("touch_friendly", "Touch Friendly", "Large hit targets, bottom search, easy one-hand reach"),
    CUSTOM("custom", "Custom", "Your personalized HUD layout");

    companion object {
        fun fromId(id: String?): HudPresetType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STANDARD
    }
}

enum class HudPositionSlot(val id: String, val label: String) {
    TOP("top", "Top"),
    MIDDLE("middle", "Middle"),
    BOTTOM("bottom", "Bottom"),
    FLOATING("floating", "Floating"),
    LEFT("left", "Left"),
    RIGHT("right", "Right"),
    CENTER("center", "Center"),
    DEFAULT("default", "Default");

    companion object {
        fun fromId(id: String?): HudPositionSlot =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
    }
}

enum class HudAlignment(val id: String, val label: String) {
    START("start", "Start"),
    CENTER("center", "Center"),
    END("end", "End"),
    SPACE_BETWEEN("space_between", "Space Between"),
    SPACE_EVENLY("space_evenly", "Space Evenly");

    companion object {
        fun fromId(id: String?): HudAlignment =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CENTER
    }
}

enum class HudOrientation(val id: String, val label: String) {
    HORIZONTAL("horizontal", "Horizontal"),
    VERTICAL("vertical", "Vertical");

    companion object {
        fun fromId(id: String?): HudOrientation =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HORIZONTAL
    }
}

enum class HudFontFamily(val id: String, val label: String) {
    DEFAULT("default", "System"),
    SANS("sans", "Sans Serif"),
    SERIF("serif", "Serif"),
    MONO("mono", "Monospace");

    companion object {
        fun fromId(id: String?): HudFontFamily =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
    }
}

enum class HudUrlDisplayMode(val id: String, val label: String) {
    FULL("full", "Full URL"),
    HOST_ONLY("host_only", "Domain Only"),
    TITLE_AND_HOST("title_and_host", "Title & Domain");

    companion object {
        fun fromId(id: String?): HudUrlDisplayMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FULL
    }
}

enum class HudPopupAnimation(val id: String, val label: String) {
    FADE("fade", "Fade"),
    SLIDE("slide", "Slide"),
    SCALE("scale", "Scale"),
    NONE("none", "Instant");

    companion object {
        fun fromId(id: String?): HudPopupAnimation =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FADE
    }
}

enum class HudTargetId(val id: String, val label: String) {
    TAB_BAR("tabBar", "Tab Strip"),
    TOP_TOOLBAR("topToolbar", "Top Toolbar"),
    BOTTOM_TOOLBAR("bottomToolbar", "Bottom Toolbar"),
    NAVIGATION_TOOLBAR("navigationToolbar", "Navigation Toolbar"),
    DESKTOP_TOOLBAR("desktopToolbar", "Desktop Toolbar"),
    MOBILE_TOOLBAR("mobileToolbar", "Mobile Toolbar"),
    FLOATING_TOOLBAR("floatingToolbar", "Floating Toolbar"),
    QUICK_ACTIONS_TOOLBAR("quickActionsToolbar", "Quick Actions Bar"),
    SEARCH_BAR("searchBar", "Search & Address Bar"),
    SUGGESTIONS_LIST("suggestionsList", "Search Suggestions"),
    BOOKMARK_BAR("bookmarkBar", "Bookmarks Strip"),
    SIDE_PANEL("sidePanel", "Desktop Side Panel"),
    HOMEPAGE("homepage", "Homepage Canvas"),
    MENU_DRAWER("menuDrawer", "Browser Menu"),
    BOTTOM_NAV_BAR("bottomNavBar", "Bottom Nav Bar"),
    WEB_VIEWPORT("webViewport", "Web Viewport"),
    FLOATING_ACTION_PILL("floatingActionPill", "Floating Action Pill"),
    FIND_BAR("findBar", "Find in Page Bar"),
    STATUS_PROGRESS("statusProgress", "Loading Progress");

    companion object {
        fun fromId(id: String?): HudTargetId? =
            entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true)
            }
    }
}

enum class HudPopupId(val id: String, val label: String) {
    MAIN_MENU("mainMenu", "Three-Dot Browser Menu"),
    TAB_SWITCHER("tabSwitcher", "Tab Switcher"),
    SITE_SHIELD("siteShield", "Site Shield & Controls"),
    SITE_SETTINGS("siteSettings", "Site Settings & Permissions"),
    DOWNLOADS("downloads", "Downloads Sheet"),
    BOOKMARKS("bookmarks", "Bookmarks Manager"),
    HISTORY("history", "History Manager"),
    EXTENSIONS("extensions", "UserScripts & Add-ons"),
    SEARCH_SUGGESTIONS("searchSuggestions", "Search Suggestions Popup"),
    CONTEXT_MENU("contextMenu", "Link Context Menu"),
    FLOATING_TOOLBAR("floatingToolbar", "Floating Toolbar Popup"),
    QUICK_ACTIONS("quickActions", "Quick Actions Sheet"),
    PERMISSION_DIALOG("permissionDialog", "Permission Prompt Dialog"),
    BROWSER_DIALOGS("browserDialogs", "Browser Tools & Dialogs");

    companion object {
        fun fromId(id: String?): HudPopupId? =
            entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true)
            }
    }
}

enum class ActionPlacement(val id: String, val label: String) {
    TOOLBAR_TOP("toolbar_top", "Top Toolbar"),
    TOOLBAR_BOTTOM("toolbar_bottom", "Bottom Toolbar"),
    TOOLBAR_FLOATING("toolbar_floating", "Floating Bar"),
    QUICK_ACTIONS("quick_actions", "Quick Actions Strip"),
    MAIN_MENU("main_menu", "Main Menu"),
    SECONDARY_MENU("secondary_menu", "More Section"),
    HIDDEN("hidden", "Hidden");

    companion object {
        fun fromId(id: String?): ActionPlacement =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MAIN_MENU
    }
}

enum class HudActionId(
    val id: String,
    val label: String,
    val isNavEssential: Boolean = false
) {
    BACK("back", "Back", isNavEssential = true),
    FORWARD("forward", "Forward", isNavEssential = true),
    RELOAD("reload", "Reload / Stop", isNavEssential = true),
    HOME("home", "Home"),
    SHIELD("shield", "Site Shield"),
    BOOKMARK_TOGGLE("bookmark_toggle", "Bookmark Page"),
    DESKTOP_MODE("desktop_mode", "Desktop / Mobile UA"),
    BOOKMARKS("bookmarks", "Bookmarks"),
    DOWNLOADS("downloads", "Downloads"),
    HISTORY("history", "History"),
    TAB_SWITCHER("tab_switcher", "Tab Switcher"),
    NEW_TAB("new_tab", "New Tab"),
    NEW_INCOGNITO("new_incognito", "New Incognito Tab"),
    REOPEN_CLOSED("reopen_closed", "Reopen Closed Tab"),
    READ_LATER("read_later", "Read Later"),
    ADD_READ_LATER("add_read_later", "Add to Read Later"),
    SAVED_PAGES("saved_pages", "Saved Pages"),
    SAVE_OFFLINE("save_offline", "Save Webpage Offline"),
    USERSCRIPTS("userscripts", "UserScripts"),
    FIND_IN_PAGE("find_in_page", "Find in Page"),
    TRANSLATE("translate", "Translate Page"),
    FONT_SIZE("font_size", "Font Size"),
    ZOOM("zoom", "Page Zoom"),
    LOAD_IMAGES("load_images", "Load Images"),
    VIEW_SOURCE("view_source", "View Webpage Source"),
    PAGE_INFO("page_info", "Webpage Info"),
    SCREENSHOT("screenshot", "Take Screenshot"),
    SHARE("share", "Share Page"),
    COPY_LINK("copy_link", "Copy Link"),
    PRINT("print", "Print Page"),
    OPEN_EXTERNAL("open_external", "Open in External App"),
    FULLSCREEN("fullscreen", "Fullscreen"),
    PIP("pip", "Floating Window (PiP)"),
    THEME_CYCLE("theme_cycle", "Cycle Theme"),
    CLEAR_CACHE("clear_cache", "Clear Cache"),
    HUD_STUDIO("hud_studio", "Customize UI & HUD"),
    POPUP_EDITOR("popup_editor", "Live Popup Editor"),
    SETTINGS("settings", "Settings");

    companion object {
        fun fromId(id: String?): HudActionId? =
            entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true)
            }
    }
}

enum class SidePanelTab(val id: String, val label: String) {
    BOOKMARKS("bookmarks", "Bookmarks"),
    HISTORY("history", "History"),
    DOWNLOADS("downloads", "Downloads"),
    READ_LATER("read_later", "Read Later");

    companion object {
        fun fromId(id: String?): SidePanelTab =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BOOKMARKS
    }
}

@Immutable
data class HudComponentConfig(
    val id: HudTargetId,
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val pinned: Boolean = false,
    val expanded: Boolean = true,
    val positionSlot: HudPositionSlot = HudPositionSlot.DEFAULT,
    val alignment: HudAlignment = HudAlignment.CENTER,
    val orientation: HudOrientation = HudOrientation.HORIZONTAL,
    val widthPercent: Float = 100f,
    val heightDp: Int = 46,
    val scale: Float = 1f,
    val xOffsetDp: Float = 0f,
    val yOffsetDp: Float = 0f,
    val paddingDp: Int = 6,
    val marginDp: Int = 0,
    val itemSpacingDp: Int = 6,
    val opacity: Float = 1f,
    val cornerRadiusDp: Int = 0,
    val backgroundHex: String = "",
    val borderHex: String = "",
    val borderWidthDp: Float = 0f,
    val elevationDp: Int = 0,
    val fontSizeSp: Int = 13,
    val iconSizeDp: Int = 19,
    val fontFamily: HudFontFamily = HudFontFamily.DEFAULT,
    val orderIndex: Int = 0
) {
    fun clamped(): HudComponentConfig = copy(
        widthPercent = widthPercent.coerceIn(25f, 100f),
        heightDp = heightDp.coerceIn(0, 480),
        scale = scale.coerceIn(0.65f, 1.5f),
        xOffsetDp = xOffsetDp.coerceIn(-260f, 260f),
        yOffsetDp = yOffsetDp.coerceIn(-260f, 260f),
        paddingDp = paddingDp.coerceIn(0, 32),
        marginDp = marginDp.coerceIn(0, 24),
        itemSpacingDp = itemSpacingDp.coerceIn(0, 28),
        opacity = opacity.coerceIn(0.2f, 1f),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 40),
        borderWidthDp = borderWidthDp.coerceIn(0f, 6f),
        elevationDp = elevationDp.coerceIn(0, 24),
        fontSizeSp = fontSizeSp.coerceIn(10, 26),
        iconSizeDp = iconSizeDp.coerceIn(14, 36)
    )
}

@Immutable
data class SearchBarHudConfig(
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val positionSlot: HudPositionSlot = HudPositionSlot.TOP,
    val standaloneBar: Boolean = false,
    val widthPercent: Float = 100f,
    val heightDp: Int = 36,
    val cornerRadiusDp: Int = 18,
    val paddingDp: Int = 10,
    val marginDp: Int = 4,
    val opacity: Float = 1f,
    val borderWidthDp: Float = 1f,
    val elevationDp: Int = 0,
    val backgroundHex: String = "",
    val borderHex: String = "",
    val textColorHex: String = "",
    val fontSizeSp: Int = 13,
    val fontFamily: HudFontFamily = HudFontFamily.DEFAULT,
    val textAlignment: HudAlignment = HudAlignment.START,
    val showSearchIcon: Boolean = true,
    val searchIconOnRight: Boolean = false,
    val showSecurityIcon: Boolean = true,
    val showBookmarkIcon: Boolean = true,
    val showMicIcon: Boolean = false,
    val showClearIcon: Boolean = true,
    val showEngineSelector: Boolean = false,
    val engineSelectorOnRight: Boolean = false,
    val showZoomChip: Boolean = true,
    val showDesktopTogglePill: Boolean = true,
    val urlDisplayMode: HudUrlDisplayMode = HudUrlDisplayMode.FULL,
    val suggestionDensityDp: Int = 46
) {
    fun clamped(): SearchBarHudConfig = copy(
        positionSlot = when (positionSlot) {
            HudPositionSlot.TOP, HudPositionSlot.MIDDLE, HudPositionSlot.BOTTOM -> positionSlot
            else -> HudPositionSlot.TOP
        },
        widthPercent = widthPercent.coerceIn(45f, 100f),
        heightDp = heightDp.coerceIn(30, 68),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 34),
        paddingDp = paddingDp.coerceIn(4, 24),
        marginDp = marginDp.coerceIn(0, 24),
        opacity = opacity.coerceIn(0.25f, 1f),
        borderWidthDp = borderWidthDp.coerceIn(0f, 4f),
        elevationDp = elevationDp.coerceIn(0, 20),
        fontSizeSp = fontSizeSp.coerceIn(11, 22),
        suggestionDensityDp = suggestionDensityDp.coerceIn(36, 72)
    )
}

@Immutable
data class ToolbarHudConfig(
    val toolbarId: HudTargetId,
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val pinned: Boolean = true,
    val expanded: Boolean = true,
    val positionSlot: HudPositionSlot = HudPositionSlot.TOP,
    val alignment: HudAlignment = HudAlignment.START,
    val orientation: HudOrientation = HudOrientation.HORIZONTAL,
    val heightDp: Int = 48,
    val widthPercent: Float = 100f,
    val paddingDp: Int = 6,
    val marginDp: Int = 0,
    val itemSpacingDp: Int = 4,
    val cornerRadiusDp: Int = 0,
    val opacity: Float = 1f,
    val backgroundHex: String = "",
    val borderHex: String = "",
    val borderWidthDp: Float = 0f,
    val elevationDp: Int = 0,
    val iconSizeDp: Int = 19,
    val fontSizeSp: Int = 12,
    val xOffsetDp: Float = 0f,
    val yOffsetDp: Float = 0f
) {
    fun clamped(): ToolbarHudConfig = copy(
        heightDp = heightDp.coerceIn(34, 88),
        widthPercent = widthPercent.coerceIn(30f, 100f),
        paddingDp = paddingDp.coerceIn(0, 24),
        marginDp = marginDp.coerceIn(0, 24),
        itemSpacingDp = itemSpacingDp.coerceIn(0, 20),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        opacity = opacity.coerceIn(0.25f, 1f),
        borderWidthDp = borderWidthDp.coerceIn(0f, 4f),
        elevationDp = elevationDp.coerceIn(0, 24),
        iconSizeDp = iconSizeDp.coerceIn(14, 32),
        fontSizeSp = fontSizeSp.coerceIn(10, 20),
        xOffsetDp = xOffsetDp.coerceIn(-240f, 240f),
        yOffsetDp = yOffsetDp.coerceIn(-240f, 240f)
    )
}

@Immutable
data class HudActionItemConfig(
    val id: HudActionId,
    val placement: ActionPlacement = ActionPlacement.MAIN_MENU,
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val pinned: Boolean = false,
    val orderIndex: Int = 0,
    val iconSizeDp: Int = 20,
    val fontSizeSp: Int = 14,
    val customBgHex: String = "",
    val customTintHex: String = ""
) {
    fun clamped(): HudActionItemConfig = copy(
        iconSizeDp = iconSizeDp.coerceIn(14, 32),
        fontSizeSp = fontSizeSp.coerceIn(11, 20)
    )
}

@Immutable
data class PopupHudConfig(
    val id: HudPopupId,
    val enabled: Boolean = true,
    val widthPercent: Float = 94f,
    val maxWidthDp: Int = 520,
    val maxHeightDp: Int = 540,
    val positionSlot: HudPositionSlot = HudPositionSlot.CENTER,
    val alignment: HudAlignment = HudAlignment.CENTER,
    val xOffsetDp: Float = 0f,
    val yOffsetDp: Float = 0f,
    val animation: HudPopupAnimation = HudPopupAnimation.FADE,
    val opacity: Float = 0.99f,
    val cornerRadiusDp: Int = 20,
    val paddingDp: Int = 14,
    val itemSpacingDp: Int = 6,
    val itemHeightDp: Int = 48,
    val iconSizeDp: Int = 20,
    val fontSizeSp: Int = 14,
    val backgroundHex: String = "",
    val borderHex: String = "",
    val borderWidthDp: Float = 1f,
    val elevationDp: Int = 8,
    val expandSecondarySection: Boolean = false,
    val showHeaderCustomizeChip: Boolean = true,
    val hiddenItems: List<String> = emptyList(),
    val itemOrder: List<String> = emptyList()
) {
    fun clamped(): PopupHudConfig = copy(
        widthPercent = widthPercent.coerceIn(45f, 100f),
        maxWidthDp = maxWidthDp.coerceIn(220, 960),
        maxHeightDp = maxHeightDp.coerceIn(180, 920),
        xOffsetDp = xOffsetDp.coerceIn(-200f, 200f),
        yOffsetDp = yOffsetDp.coerceIn(-220f, 220f),
        opacity = opacity.coerceIn(0.35f, 1f),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        paddingDp = paddingDp.coerceIn(4, 28),
        itemSpacingDp = itemSpacingDp.coerceIn(0, 20),
        itemHeightDp = itemHeightDp.coerceIn(40, 76),
        iconSizeDp = iconSizeDp.coerceIn(14, 32),
        fontSizeSp = fontSizeSp.coerceIn(11, 20),
        borderWidthDp = borderWidthDp.coerceIn(0f, 4f),
        elevationDp = elevationDp.coerceIn(0, 24)
    )
}

@Immutable
data class BrowserLayoutProfile(
    val name: String = "Standard",
    val isDesktopVariant: Boolean = false,
    val showTabBar: Boolean = true,
    val showBookmarkBar: Boolean = true,
    val showBottomNavBar: Boolean = true,
    val showFloatingToolbar: Boolean = false,
    val showQuickActionsBar: Boolean = false,
    val showSidePanel: Boolean = false,
    val sidePanelTab: SidePanelTab = SidePanelTab.BOOKMARKS,
    val sidePanelWidthDp: Int = 260,
    val sidePanelOnRight: Boolean = false,
    val gridSnapEnabled: Boolean = true,
    val gridSizeDp: Int = 8,
    val preventCollisions: Boolean = true,
    val regionOrder: List<HudTargetId> = listOf(
        HudTargetId.TAB_BAR,
        HudTargetId.TOP_TOOLBAR,
        HudTargetId.BOOKMARK_BAR,
        HudTargetId.SEARCH_BAR,
        HudTargetId.QUICK_ACTIONS_TOOLBAR,
        HudTargetId.WEB_VIEWPORT,
        HudTargetId.BOTTOM_TOOLBAR,
        HudTargetId.BOTTOM_NAV_BAR
    ),
    val components: Map<HudTargetId, HudComponentConfig> = emptyMap(),
    val toolbars: Map<HudTargetId, ToolbarHudConfig> = emptyMap(),
    val searchBar: SearchBarHudConfig = SearchBarHudConfig(),
    val actions: List<HudActionItemConfig> = emptyList(),
    val popups: Map<HudPopupId, PopupHudConfig> = emptyMap()
) {
    fun component(id: HudTargetId): HudComponentConfig =
        components[id] ?: HudComponentConfig(id = id)

    fun toolbar(id: HudTargetId): ToolbarHudConfig =
        toolbars[id] ?: ToolbarHudConfig(toolbarId = id)

    fun popup(id: HudPopupId): PopupHudConfig =
        popups[id] ?: PopupHudConfig(id = id)

    fun action(id: HudActionId): HudActionItemConfig? =
        actions.firstOrNull { it.id == id }

    fun actionsFor(placement: ActionPlacement): List<HudActionItemConfig> =
        actions.filter { it.placement == placement && it.visible }
            .sortedWith(compareBy<HudActionItemConfig> { !it.pinned }.thenBy { it.orderIndex })
}

@Immutable
data class SavedCustomLayout(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val mobileProfile: BrowserLayoutProfile,
    val desktopProfile: BrowserLayoutProfile,
    val themeVariables: Map<String, String> = emptyMap()
)

@Immutable
data class HudWorkspaceState(
    val activeModeOverride: HudProfileMode = HudProfileMode.AUTO,
    val selectedPreset: HudPresetType = HudPresetType.STANDARD,
    val mobileProfile: BrowserLayoutProfile = HudPresetFactory.createPresetProfile(
        preset = HudPresetType.STANDARD,
        isDesktopVariant = false
    ),
    val desktopProfile: BrowserLayoutProfile = HudPresetFactory.createPresetProfile(
        preset = HudPresetType.STANDARD,
        isDesktopVariant = true
    ),
    val savedLayouts: List<SavedCustomLayout> = emptyList(),
    val themeVariables: Map<String, String> = defaultThemeVariables(),
    val isLiveVisualEditMode: Boolean = false,
    val selectedEditTarget: HudTargetId? = null,
    val livePopupEditId: HudPopupId? = null
) {
    fun resolveProfile(isDesktopEffective: Boolean): BrowserLayoutProfile = when (activeModeOverride) {
        HudProfileMode.MOBILE -> mobileProfile
        HudProfileMode.DESKTOP -> desktopProfile
        HudProfileMode.AUTO -> if (isDesktopEffective) desktopProfile else mobileProfile
    }

    fun updateActiveProfile(
        isDesktopEffective: Boolean,
        transform: (BrowserLayoutProfile) -> BrowserLayoutProfile
    ): HudWorkspaceState {
        val targetDesktop = when (activeModeOverride) {
            HudProfileMode.MOBILE -> false
            HudProfileMode.DESKTOP -> true
            HudProfileMode.AUTO -> isDesktopEffective
        }
        return if (targetDesktop) {
            copy(desktopProfile = transform(desktopProfile), selectedPreset = HudPresetType.CUSTOM)
        } else {
            copy(mobileProfile = transform(mobileProfile), selectedPreset = HudPresetType.CUSTOM)
        }
    }

    companion object {
        fun defaultThemeVariables(): Map<String, String> = mapOf(
            "--accent" to "#1A73E8",
            "--bg" to "",
            "--surface" to "",
            "--border" to "",
            "--radius" to "18"
        )
    }
}

val LocalHudWorkspace = compositionLocalOf { HudWorkspaceState() }
val LocalHudProfile = compositionLocalOf {
    HudPresetFactory.createPresetProfile(HudPresetType.STANDARD, isDesktopVariant = false)
}
