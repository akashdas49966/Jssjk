package com.akash.desktopbrowser

import com.akash.desktopbrowser.hud.HudActionId
import com.akash.desktopbrowser.hud.HudBoxBounds
import com.akash.desktopbrowser.hud.HudCodeEngine
import com.akash.desktopbrowser.hud.HudHistoryController
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupAnimation
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudPresetFactory
import com.akash.desktopbrowser.hud.HudPresetType
import com.akash.desktopbrowser.hud.HudProfileMode
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.HudWorkspaceState
import com.akash.desktopbrowser.hud.PopupHudConfig
import com.akash.desktopbrowser.hud.SidePanelTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HudCustomizationEngineTest {

    @Test
    fun `preset factory creates bounded mobile and desktop profiles for all 8 presets`() {
        HudPresetType.entries.forEach { preset ->
            val mobile = HudPresetFactory.createPresetProfile(preset, isDesktopVariant = false)
            val desktop = HudPresetFactory.createPresetProfile(preset, isDesktopVariant = true)

            assertFalse(mobile.isDesktopVariant)
            assertTrue(desktop.isDesktopVariant)
            assertEquals(HudPopupId.entries.size, mobile.popups.size)
            assertEquals(HudPopupId.entries.size, desktop.popups.size)
            assertEquals(HudActionId.entries.size, mobile.actions.size)
            assertEquals(HudActionId.entries.size, desktop.actions.size)
        }

        val minimal = HudPresetFactory.createPresetProfile(HudPresetType.MINIMAL, isDesktopVariant = false)
        assertFalse(minimal.showTabBar)
        assertFalse(minimal.showBookmarkBar)

        val desktopPro = HudPresetFactory.createPresetProfile(HudPresetType.DESKTOP_PRO, isDesktopVariant = true)
        assertTrue(desktopPro.showBookmarkBar)
        assertTrue(desktopPro.showSidePanel)

        val touchFriendly = HudPresetFactory.createPresetProfile(HudPresetType.TOUCH_FRIENDLY, isDesktopVariant = false)
        assertEquals(HudPositionSlot.BOTTOM, touchFriendly.searchBar.positionSlot)
        assertTrue(touchFriendly.searchBar.heightDp >= 44)

        val powerUser = HudPresetFactory.createPresetProfile(HudPresetType.POWER_USER, isDesktopVariant = true)
        assertTrue(powerUser.showFloatingToolbar)
        assertTrue(powerUser.showQuickActionsBar)
    }

    @Test
    fun `history controller supports undo, redo, capacity limit, and clears redo on new edit`() {
        val history = HudHistoryController(maxHistory = 4)
        val s0 = HudWorkspaceState(selectedPreset = HudPresetType.STANDARD)
        val s1 = s0.copy(selectedPreset = HudPresetType.COMPACT)
        val s2 = s0.copy(selectedPreset = HudPresetType.MINIMAL)
        var current = s0

        history.pushSnapshot(current)
        current = s1
        history.pushSnapshot(current)
        current = s2

        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val undone1 = history.undo(current)
        assertEquals(s1, undone1)
        current = undone1!!
        assertTrue(history.canRedo)

        val redone1 = history.redo(current)
        assertEquals(s2, redone1)
        current = redone1!!

        // New edit wipes redo stack
        val back = history.undo(current)!!
        history.pushSnapshot(back)
        assertFalse(history.canRedo)

        // Bounded capacity test
        history.clear()
        repeat(10) { idx ->
            history.pushSnapshot(s0.copy(themeVariables = mapOf("--step" to idx.toString())))
        }
        var steps = 0
        while (history.canUndo) {
            history.undo(s2)
            steps++
        }
        assertEquals(4, steps)
    }

    @Test
    fun `layout geometry snaps to grid, aligns center guides, prevents collisions, and parses var hex colors`() {
        assertEquals(16f, HudLayoutGeometry.snapValue(14f, snapEnabled = true, gridDp = 8), 0.01f)
        assertEquals(14f, HudLayoutGeometry.snapValue(14f, snapEnabled = false, gridDp = 8), 0.01f)

        val snappedGuide = HudLayoutGeometry.snapDragWithGuides(
            rawX = 3f,
            rawY = 9f,
            snapEnabled = true,
            gridDp = 8
        )
        assertTrue(snappedGuide.showCenterXGuide)
        assertEquals(0f, snappedGuide.xDp, 0.01f)
        assertEquals(8f, snappedGuide.yDp, 0.01f)

        val candidate = HudBoxBounds(
            id = HudTargetId.FLOATING_TOOLBAR,
            leftDp = 16f,
            topDp = 20f,
            widthDp = 180f,
            heightDp = 44f
        )
        val obstacle = HudBoxBounds(
            id = HudTargetId.TOP_TOOLBAR,
            leftDp = 0f,
            topDp = 0f,
            widthDp = 360f,
            heightDp = 52f,
            criticalProtected = true
        )
        val safePos = HudLayoutGeometry.resolveCollisionFreeOffset(
            candidate = candidate,
            obstacles = listOf(obstacle),
            viewportWidthDp = 360f,
            viewportHeightDp = 760f,
            preventCollisions = true
        )
        assertTrue(safePos.second >= 58f)

        val themeVars = mapOf("--accent" to "#1A73E8", "--bad" to "not-a-color")
        assertNotNull(HudLayoutGeometry.parseHexColorOrNull("var(--accent)", themeVars))
        assertNotNull(HudLayoutGeometry.parseHexColorOrNull("#FF4081", themeVars))
        assertNull(HudLayoutGeometry.parseHexColorOrNull("var(--bad)", themeVars))
        assertNull(HudLayoutGeometry.parseHexColorOrNull("#XYZ", themeVars))
    }

    @Test
    fun `code engine round-trips workspace json safely and clamps invalid numeric values`() {
        val base = HudWorkspaceState(
            activeModeOverride = HudProfileMode.DESKTOP,
            selectedPreset = HudPresetType.DESKTOP_PRO,
            mobileProfile = HudPresetFactory.createPresetProfile(HudPresetType.TOUCH_FRIENDLY, isDesktopVariant = false),
            desktopProfile = HudPresetFactory.createPresetProfile(HudPresetType.DESKTOP_PRO, isDesktopVariant = true).copy(
                sidePanelTab = SidePanelTab.HISTORY
            ),
            themeVariables = mapOf("--accent" to "#0B57D0", "--radius" to "22")
        )

        val json = HudCodeEngine.exportWorkspaceToJson(base, pretty = true)
        val decoded = HudCodeEngine.decodeWorkspaceSafe(json)

        assertEquals(HudProfileMode.DESKTOP, decoded.activeModeOverride)
        assertEquals(HudPositionSlot.BOTTOM, decoded.mobileProfile.searchBar.positionSlot)
        assertEquals(SidePanelTab.HISTORY, decoded.desktopProfile.sidePanelTab)
        assertEquals("#0B57D0", decoded.themeVariables["--accent"])

        // Out-of-range CSS values are clamped safely
        val extremeCss = """
            :root {
              --accent: #FF5500;
            }
            searchBar {
              position: bottom;
              height: 9999;
              radius: -50;
              opacity: 0.01;
              standalone: true;
            }
            popup.mainMenu {
              width-percent: 400;
              max-width: 5000;
              radius: 24;
              animation: scale;
            }
        """.trimIndent()

        val result = HudCodeEngine.applyCodeToWorkspace(extremeCss, base, isDesktopTarget = false)
        assertTrue(result.success)
        assertNotNull(result.workspace)
        val patchedSearch = result.workspace!!.mobileProfile.searchBar
        assertEquals(HudPositionSlot.BOTTOM, patchedSearch.positionSlot)
        assertEquals(68, patchedSearch.heightDp) // clamped upper bound
        assertEquals(0, patchedSearch.cornerRadiusDp) // clamped lower bound
        assertEquals(0.25f, patchedSearch.opacity, 0.001f) // clamped lower bound
        assertTrue(patchedSearch.standaloneBar)

        val patchedMenu = result.workspace.mobileProfile.popup(HudPopupId.MAIN_MENU)
        assertEquals(100f, patchedMenu.widthPercent, 0.01f)
        assertEquals(960, patchedMenu.maxWidthDp)
        assertEquals(24, patchedMenu.cornerRadiusDp)
        assertEquals(HudPopupAnimation.SCALE, patchedMenu.animation)
    }

    @Test
    fun `code engine returns line diagnostics on malformed css and json`() {
        val badCss = """
            unknownSelector {
              height: 44;
            }
        """.trimIndent()
        val cssResult = HudCodeEngine.applyCodeToWorkspace(badCss, HudWorkspaceState(), isDesktopTarget = false)
        assertFalse(cssResult.success)
        assertTrue(cssResult.errors.any { it.line == 1 })

        val badJson = "{ \"activeModeOverride\": "
        val jsonResult = HudCodeEngine.applyCodeToWorkspace(badJson, HudWorkspaceState(), isDesktopTarget = false)
        assertFalse(jsonResult.success)
        assertTrue(jsonResult.errors.isNotEmpty())
    }

    @Test
    fun `popup json editor updates single popup without affecting toolbar or other popups`() {
        val basePopup = PopupHudConfig(id = HudPopupId.DOWNLOADS)
        val json = """
            {
              "id": "downloads",
              "widthPercent": 88,
              "maxWidthDp": 440,
              "cornerRadiusDp": 28,
              "opacity": 0.92,
              "expandSecondarySection": true,
              "hiddenItems": ["files_app"],
              "animation": "slide"
            }
        """.trimIndent()

        val (updated, errs) = HudCodeEngine.applyPopupJson(json, basePopup)
        assertTrue(errs.isEmpty())
        assertNotNull(updated)
        assertEquals(88f, updated!!.widthPercent, 0.01f)
        assertEquals(440, updated.maxWidthDp)
        assertEquals(28, updated.cornerRadiusDp)
        assertTrue(updated.expandSecondarySection)
        assertEquals(listOf("files_app"), updated.hiddenItems)
        assertEquals(HudPopupAnimation.SLIDE, updated.animation)

        val exportedCss = HudCodeEngine.exportProfileToCss(
            HudPresetFactory.createPresetProfile(HudPresetType.STANDARD, isDesktopVariant = true),
            HudWorkspaceState.defaultThemeVariables()
        )
        assertTrue(exportedCss.contains("searchBar {"))
        assertTrue(exportedCss.contains("popup.mainMenu {"))
    }
}
