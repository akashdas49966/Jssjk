package com.akash.desktopbrowser.hud

import com.akash.desktopbrowser.hud.JsonArr as JSONArray
import com.akash.desktopbrowser.hud.JsonObj as JSONObject

data class HudCodeDiagnostic(
    val line: Int,
    val message: String
)

data class HudCodeApplyResult(
    val success: Boolean,
    val workspace: HudWorkspaceState? = null,
    val errors: List<HudCodeDiagnostic> = emptyList(),
    val warnings: List<String> = emptyList()
)

object HudCodeEngine {

    private val CSS_DECL_REGEX = Regex("""^\s*([a-zA-Z0-9_-]+)\s*:\s*([^;]+?)\s*;?\s*$""")
    private val HEX_COLOR_REGEX = Regex("""^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$""")

    fun exportWorkspaceToJson(workspace: HudWorkspaceState, pretty: Boolean = true): String {
        val root = JSONObject().apply {
            put("schemaVersion", 1)
            put("activeModeOverride", workspace.activeModeOverride.id)
            put("selectedPreset", workspace.selectedPreset.id)
            put("themeVariables", JSONObject().apply {
                workspace.themeVariables.forEach { (k, v) -> put(k, v) }
            })
            put("mobileProfile", profileToJson(workspace.mobileProfile))
            put("desktopProfile", profileToJson(workspace.desktopProfile))
            put("savedLayouts", JSONArray().apply {
                workspace.savedLayouts.forEach { saved ->
                    put(JSONObject().apply {
                        put("id", saved.id)
                        put("name", saved.name)
                        put("createdAtMs", saved.createdAtMs)
                        put("themeVariables", JSONObject().apply {
                            saved.themeVariables.forEach { (k, v) -> put(k, v) }
                        })
                        put("mobileProfile", profileToJson(saved.mobileProfile))
                        put("desktopProfile", profileToJson(saved.desktopProfile))
                    })
                }
            })
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    fun exportProfileToJson(profile: BrowserLayoutProfile, pretty: Boolean = true): String {
        val obj = profileToJson(profile)
        return if (pretty) obj.toString(2) else obj.toString()
    }

    fun exportPopupToJson(popup: PopupHudConfig, pretty: Boolean = true): String {
        val obj = popupToJson(popup)
        return if (pretty) obj.toString(2) else obj.toString()
    }

    fun exportProfileToCss(
        profile: BrowserLayoutProfile,
        themeVariables: Map<String, String> = emptyMap()
    ): String = buildString {
        if (themeVariables.isNotEmpty()) {
            appendLine(":root {")
            themeVariables.forEach { (k, v) ->
                if (v.isNotBlank()) appendLine("  $k: $v;")
            }
            appendLine("}")
            appendLine()
        }
        val sb = profile.searchBar
        appendLine("searchBar {")
        appendLine("  visible: ${sb.visible};")
        appendLine("  position: ${sb.positionSlot.id};")
        appendLine("  standalone: ${sb.standaloneBar};")
        appendLine("  width: ${sb.widthPercent.toInt()}%;")
        appendLine("  height: ${sb.heightDp}px;")
        appendLine("  border-radius: ${sb.cornerRadiusDp}px;")
        appendLine("  padding: ${sb.paddingDp}px;")
        appendLine("  margin: ${sb.marginDp}px;")
        appendLine("  opacity: ${sb.opacity};")
        appendLine("  font-size: ${sb.fontSizeSp}sp;")
        appendLine("  font-family: ${sb.fontFamily.id};")
        appendLine("  text-align: ${sb.textAlignment.id};")
        appendLine("  border-width: ${sb.borderWidthDp}px;")
        appendLine("  elevation: ${sb.elevationDp}px;")
        appendLine("  url-mode: ${sb.urlDisplayMode.id};")
        if (sb.backgroundHex.isNotBlank()) appendLine("  background: ${sb.backgroundHex};")
        if (sb.borderHex.isNotBlank()) appendLine("  border-color: ${sb.borderHex};")
        if (sb.textColorHex.isNotBlank()) appendLine("  color: ${sb.textColorHex};")
        appendLine("}")
        appendLine()
        profile.toolbars.values.forEach { tb ->
            appendLine("${tb.toolbarId.id} {")
            appendLine("  visible: ${tb.visible};")
            appendLine("  position: ${tb.positionSlot.id};")
            appendLine("  orientation: ${tb.orientation.id};")
            appendLine("  width: ${tb.widthPercent.toInt()}%;")
            appendLine("  height: ${tb.heightDp}px;")
            appendLine("  padding: ${tb.paddingDp}px;")
            appendLine("  gap: ${tb.itemSpacingDp}px;")
            appendLine("  border-radius: ${tb.cornerRadiusDp}px;")
            appendLine("  opacity: ${tb.opacity};")
            appendLine("  icon-size: ${tb.iconSizeDp}px;")
            appendLine("  font-size: ${tb.fontSizeSp}sp;")
            if (tb.backgroundHex.isNotBlank()) appendLine("  background: ${tb.backgroundHex};")
            if (tb.borderHex.isNotBlank()) appendLine("  border-color: ${tb.borderHex};")
            appendLine("}")
            appendLine()
        }
        profile.components[HudTargetId.TAB_BAR]?.let { tab ->
            appendLine("tabBar {")
            appendLine("  visible: ${tab.visible};")
            appendLine("  height: ${tab.heightDp}px;")
            appendLine("  border-radius: ${tab.cornerRadiusDp}px;")
            appendLine("  font-size: ${tab.fontSizeSp}sp;")
            appendLine("  opacity: ${tab.opacity};")
            if (tab.backgroundHex.isNotBlank()) appendLine("  background: ${tab.backgroundHex};")
            appendLine("}")
            appendLine()
        }
        profile.popups.values.forEach { pop ->
            appendLine("popup.${pop.id.id} {")
            appendLine("  enabled: ${pop.enabled};")
            appendLine("  width-percent: ${pop.widthPercent.toInt()}%;")
            appendLine("  max-width: ${pop.maxWidthDp}px;")
            appendLine("  max-height: ${pop.maxHeightDp}px;")
            appendLine("  border-radius: ${pop.cornerRadiusDp}px;")
            appendLine("  padding: ${pop.paddingDp}px;")
            appendLine("  opacity: ${pop.opacity};")
            appendLine("  animation: ${pop.animation.id};")
            if (pop.backgroundHex.isNotBlank()) appendLine("  background: ${pop.backgroundHex};")
            if (pop.borderHex.isNotBlank()) appendLine("  border-color: ${pop.borderHex};")
            appendLine("}")
            appendLine()
        }
    }

    fun decodeWorkspaceSafe(json: String?): HudWorkspaceState {
        if (json.isNullOrBlank()) return HudPresetFactory.createPresetWorkspace(HudPresetType.STANDARD)
        val result = applyCodeToWorkspace(
            rawCode = json,
            currentWorkspace = HudPresetFactory.createPresetWorkspace(HudPresetType.STANDARD),
            isDesktopTarget = false
        )
        return result.workspace ?: HudPresetFactory.createPresetWorkspace(HudPresetType.STANDARD)
    }

    fun applyCodeToWorkspace(
        rawCode: String,
        currentWorkspace: HudWorkspaceState,
        isDesktopTarget: Boolean
    ): HudCodeApplyResult {
        val trimmed = rawCode.trim()
        if (trimmed.isEmpty()) {
            return HudCodeApplyResult(
                success = false,
                errors = listOf(HudCodeDiagnostic(1, "Configuration cannot be empty"))
            )
        }
        return if (trimmed.startsWith("{")) {
            parseJsonConfig(trimmed, currentWorkspace, isDesktopTarget)
        } else {
            parseCssConfig(trimmed, currentWorkspace, isDesktopTarget)
        }
    }

    fun applyPopupJson(
        rawJson: String,
        currentPopup: PopupHudConfig
    ): Pair<PopupHudConfig?, List<HudCodeDiagnostic>> {
        return runCatching {
            val obj = JSONObject(rawJson)
            jsonToPopup(obj, currentPopup).clamped() to emptyList<HudCodeDiagnostic>()
        }.getOrElse { err ->
            null to listOf(HudCodeDiagnostic(1, err.message ?: "Invalid popup JSON"))
        }
    }

    private fun parseJsonConfig(
        rawJson: String,
        current: HudWorkspaceState,
        isDesktopTarget: Boolean
    ): HudCodeApplyResult {
        val errors = mutableListOf<HudCodeDiagnostic>()
        val warnings = mutableListOf<String>()
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            return HudCodeApplyResult(
                success = false,
                errors = listOf(HudCodeDiagnostic(1, "JSON syntax error: ${e.message ?: "malformed JSON"}"))
            )
        }

        val vars = current.themeVariables.toMutableMap()
        root.optJSONObject("themeVariables")?.let { varsObj ->
            varsObj.keys().forEach { key ->
                vars[key] = varsObj.optString(key, "")
            }
        }

        // Case A: Full workspace JSON
        if (root.has("mobileProfile") || root.has("desktopProfile") || root.has("schemaVersion")) {
            val mobile = root.optJSONObject("mobileProfile")?.let {
                jsonToProfile(it, current.mobileProfile, isDesktop = false, vars = vars, warnings = warnings)
            } ?: current.mobileProfile
            val desktop = root.optJSONObject("desktopProfile")?.let {
                jsonToProfile(it, current.desktopProfile, isDesktop = true, vars = vars, warnings = warnings)
            } ?: current.desktopProfile

            val savedList = mutableListOf<SavedCustomLayout>()
            val savedArr = root.optJSONArray("savedLayouts")
            if (savedArr != null) {
                for (i in 0 until savedArr.length().coerceAtMost(40)) {
                    val item = savedArr.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { "saved_$i" }
                    val name = item.optString("name").ifBlank { "Layout ${i + 1}" }
                    val itemVars = mutableMapOf<String, String>()
                    item.optJSONObject("themeVariables")?.let { vo ->
                        vo.keys().forEach { k -> itemVars[k] = vo.optString(k, "") }
                    }
                    val mProf = item.optJSONObject("mobileProfile")?.let {
                        jsonToProfile(it, mobile, isDesktop = false, vars = vars, warnings = warnings)
                    } ?: mobile
                    val dProf = item.optJSONObject("desktopProfile")?.let {
                        jsonToProfile(it, desktop, isDesktop = true, vars = vars, warnings = warnings)
                    } ?: desktop
                    savedList += SavedCustomLayout(
                        id = id,
                        name = name,
                        createdAtMs = item.optLong("createdAtMs", System.currentTimeMillis()),
                        mobileProfile = mProf,
                        desktopProfile = dProf,
                        themeVariables = itemVars
                    )
                }
            } else {
                savedList.addAll(current.savedLayouts)
            }

            return HudCodeApplyResult(
                success = true,
                workspace = current.copy(
                    activeModeOverride = HudProfileMode.fromId(root.optString("activeModeOverride", current.activeModeOverride.id)),
                    selectedPreset = HudPresetType.fromId(root.optString("selectedPreset", current.selectedPreset.id)),
                    mobileProfile = mobile,
                    desktopProfile = desktop,
                    savedLayouts = savedList,
                    themeVariables = vars
                ),
                errors = errors,
                warnings = warnings
            )
        }

        // Case B: Component snippet {"component":"searchBar", ...}
        if (root.has("component")) {
            val compName = root.optString("component")
            val targetId = HudTargetId.fromId(compName)
            if (targetId == null) {
                return HudCodeApplyResult(
                    success = false,
                    errors = listOf(HudCodeDiagnostic(1, "Unknown component '$compName'"))
                )
            }
            val updated = if (isDesktopTarget) {
                current.copy(
                    desktopProfile = applySnippetToProfile(current.desktopProfile, targetId, root, vars, warnings),
                    selectedPreset = HudPresetType.CUSTOM,
                    themeVariables = vars
                )
            } else {
                current.copy(
                    mobileProfile = applySnippetToProfile(current.mobileProfile, targetId, root, vars, warnings),
                    selectedPreset = HudPresetType.CUSTOM,
                    themeVariables = vars
                )
            }
            return HudCodeApplyResult(success = true, workspace = updated, warnings = warnings)
        }

        // Case C: Single profile JSON
        val baseProfile = if (isDesktopTarget) current.desktopProfile else current.mobileProfile
        val updatedProfile = jsonToProfile(root, baseProfile, isDesktopTarget, vars, warnings)
        val updatedWorkspace = if (isDesktopTarget) {
            current.copy(desktopProfile = updatedProfile, selectedPreset = HudPresetType.CUSTOM, themeVariables = vars)
        } else {
            current.copy(mobileProfile = updatedProfile, selectedPreset = HudPresetType.CUSTOM, themeVariables = vars)
        }
        return HudCodeApplyResult(success = true, workspace = updatedWorkspace, warnings = warnings)
    }

    private fun parseCssConfig(
        rawCss: String,
        current: HudWorkspaceState,
        isDesktopTarget: Boolean
    ): HudCodeApplyResult {
        val errors = mutableListOf<HudCodeDiagnostic>()
        val warnings = mutableListOf<String>()
        val vars = current.themeVariables.toMutableMap()

        var activeProfile = if (isDesktopTarget) current.desktopProfile else current.mobileProfile
        var currentSelector: String? = null
        var currentBlockLine = 1
        val currentProps = mutableMapOf<String, String>()

        val lines = rawCss.lines()
        lines.forEachIndexed { idx, rawLine ->
            val lineNum = idx + 1
            val cleanLine = rawLine.substringBefore("//").substringBefore("/*").trim()
            if (cleanLine.isEmpty()) return@forEachIndexed

            if (currentSelector == null) {
                if (cleanLine.endsWith("{")) {
                    currentSelector = cleanLine.removeSuffix("{").trim()
                    currentBlockLine = lineNum
                    currentProps.clear()
                } else {
                    errors += HudCodeDiagnostic(lineNum, "Expected selector block '<name> {'")
                }
            } else if (cleanLine == "}") {
                val selector = currentSelector
                when {
                    selector.equals(":root", ignoreCase = true) || selector.equals("theme", ignoreCase = true) -> {
                        currentProps.forEach { (k, v) -> vars[k] = v }
                    }
                    selector.startsWith("popup.", ignoreCase = true) -> {
                        val popupId = HudPopupId.fromId(selector.substringAfter("."))
                        if (popupId == null) {
                            errors += HudCodeDiagnostic(currentBlockLine, "Unknown popup '$selector'")
                        } else {
                            val existingPopup = activeProfile.popup(popupId)
                            val updatedPopup = applyCssPropsToPopup(existingPopup, currentProps, vars, warnings)
                            activeProfile = activeProfile.copy(
                                popups = activeProfile.popups + (popupId to updatedPopup.clamped())
                            )
                        }
                    }
                    else -> {
                        val targetId = HudTargetId.fromId(selector)
                        if (targetId == null) {
                            errors += HudCodeDiagnostic(currentBlockLine, "Unknown component selector '$selector'")
                        } else {
                            activeProfile = applyCssPropsToProfile(activeProfile, targetId, currentProps, vars, warnings)
                        }
                    }
                }
                currentSelector = null
                currentProps.clear()
            } else {
                val match = CSS_DECL_REGEX.matchEntire(cleanLine)
                if (match == null) {
                    errors += HudCodeDiagnostic(lineNum, "Invalid CSS property syntax: '$cleanLine'")
                } else {
                    val propName = match.groupValues[1].trim()
                    val propVal = match.groupValues[2].trim().trim('"', '\'')
                    if ((propName.contains("color", ignoreCase = true) ||
                            propName.equals("background", ignoreCase = true) ||
                            propName.equals("border-color", ignoreCase = true)) &&
                        propVal.isNotBlank() &&
                        !propVal.startsWith("var(") &&
                        !propVal.startsWith("--") &&
                        !HEX_COLOR_REGEX.matches(propVal)
                    ) {
                        errors += HudCodeDiagnostic(lineNum, "Invalid hex color '$propVal' (use #RRGGBB or #AARRGGBB)")
                    } else {
                        currentProps[propName] = propVal
                    }
                }
            }
        }

        if (currentSelector != null) {
            errors += HudCodeDiagnostic(currentBlockLine, "Unclosed block for selector '$currentSelector' (missing '}')")
        }

        if (errors.isNotEmpty()) {
            return HudCodeApplyResult(success = false, errors = errors, warnings = warnings)
        }

        val updatedWorkspace = if (isDesktopTarget) {
            current.copy(desktopProfile = activeProfile, selectedPreset = HudPresetType.CUSTOM, themeVariables = vars)
        } else {
            current.copy(mobileProfile = activeProfile, selectedPreset = HudPresetType.CUSTOM, themeVariables = vars)
        }
        return HudCodeApplyResult(success = true, workspace = updatedWorkspace, warnings = warnings)
    }

    private fun applyCssPropsToProfile(
        profile: BrowserLayoutProfile,
        targetId: HudTargetId,
        props: Map<String, String>,
        vars: Map<String, String>,
        warnings: MutableList<String>
    ): BrowserLayoutProfile {
        fun resolve(raw: String): String {
            val t = raw.trim()
            return if (t.startsWith("var(") && t.endsWith(")")) {
                vars[t.removePrefix("var(").removeSuffix(")").trim()] ?: t
            } else if (t.startsWith("--")) {
                vars[t] ?: t
            } else {
                t
            }
        }

        fun parseNum(raw: String): Float? = resolve(raw)
            .replace("px", "", ignoreCase = true)
            .replace("dp", "", ignoreCase = true)
            .replace("sp", "", ignoreCase = true)
            .replace("%", "", ignoreCase = true)
            .trim()
            .toFloatOrNull()

        if (targetId == HudTargetId.SEARCH_BAR) {
            var sb = profile.searchBar
            props.forEach { (k, rawV) ->
                val v = resolve(rawV)
                when (k.lowercase()) {
                    "visible" -> sb = sb.copy(visible = v.toBooleanStrictOrNull() ?: sb.visible)
                    "position", "slot" -> sb = sb.copy(positionSlot = HudPositionSlot.fromId(v))
                    "standalone" -> sb = sb.copy(standaloneBar = v.toBooleanStrictOrNull() ?: sb.standaloneBar)
                    "width" -> parseNum(v)?.let { sb = sb.copy(widthPercent = it) }
                    "height" -> parseNum(v)?.toInt()?.let { sb = sb.copy(heightDp = it) }
                    "border-radius", "radius", "corner-radius" -> parseNum(v)?.toInt()?.let { sb = sb.copy(cornerRadiusDp = it) }
                    "padding" -> parseNum(v)?.toInt()?.let { sb = sb.copy(paddingDp = it) }
                    "margin" -> parseNum(v)?.toInt()?.let { sb = sb.copy(marginDp = it) }
                    "opacity", "alpha" -> parseNum(v)?.let { sb = sb.copy(opacity = it) }
                    "font-size" -> parseNum(v)?.toInt()?.let { sb = sb.copy(fontSizeSp = it) }
                    "font-family" -> sb = sb.copy(fontFamily = HudFontFamily.fromId(v))
                    "text-align", "alignment" -> sb = sb.copy(textAlignment = HudAlignment.fromId(v))
                    "border-width" -> parseNum(v)?.let { sb = sb.copy(borderWidthDp = it) }
                    "elevation" -> parseNum(v)?.toInt()?.let { sb = sb.copy(elevationDp = it) }
                    "url-mode" -> sb = sb.copy(urlDisplayMode = HudUrlDisplayMode.fromId(v))
                    "background", "background-color" -> sb = sb.copy(backgroundHex = v)
                    "border-color" -> sb = sb.copy(borderHex = v)
                    "color", "text-color" -> sb = sb.copy(textColorHex = v)
                    "show-mic" -> sb = sb.copy(showMicIcon = v.toBooleanStrictOrNull() ?: sb.showMicIcon)
                    "show-bookmark" -> sb = sb.copy(showBookmarkIcon = v.toBooleanStrictOrNull() ?: sb.showBookmarkIcon)
                    "show-security" -> sb = sb.copy(showSecurityIcon = v.toBooleanStrictOrNull() ?: sb.showSecurityIcon)
                    "show-search-icon" -> sb = sb.copy(showSearchIcon = v.toBooleanStrictOrNull() ?: sb.showSearchIcon)
                    "show-engine" -> sb = sb.copy(showEngineSelector = v.toBooleanStrictOrNull() ?: sb.showEngineSelector)
                    else -> warnings += "Ignored unknown searchBar property '$k'"
                }
            }
            val clampedSb = sb.clamped()
            val comp = profile.component(HudTargetId.SEARCH_BAR).copy(
                visible = clampedSb.visible,
                positionSlot = clampedSb.positionSlot,
                widthPercent = clampedSb.widthPercent,
                heightDp = clampedSb.heightDp,
                cornerRadiusDp = clampedSb.cornerRadiusDp,
                opacity = clampedSb.opacity,
                fontSizeSp = clampedSb.fontSizeSp
            ).clamped()
            return profile.copy(
                searchBar = clampedSb,
                components = profile.components + (HudTargetId.SEARCH_BAR to comp)
            )
        }

        if (targetId in profile.toolbars || targetId in listOf(
                HudTargetId.TOP_TOOLBAR, HudTargetId.BOTTOM_TOOLBAR, HudTargetId.FLOATING_TOOLBAR,
                HudTargetId.QUICK_ACTIONS_TOOLBAR, HudTargetId.NAVIGATION_TOOLBAR,
                HudTargetId.DESKTOP_TOOLBAR, HudTargetId.MOBILE_TOOLBAR
            )
        ) {
            var tb = profile.toolbar(targetId)
            props.forEach { (k, rawV) ->
                val v = resolve(rawV)
                when (k.lowercase()) {
                    "visible" -> tb = tb.copy(visible = v.toBooleanStrictOrNull() ?: tb.visible)
                    "position" -> tb = tb.copy(positionSlot = HudPositionSlot.fromId(v))
                    "orientation" -> tb = tb.copy(orientation = HudOrientation.fromId(v))
                    "width" -> parseNum(v)?.let { tb = tb.copy(widthPercent = it) }
                    "height" -> parseNum(v)?.toInt()?.let { tb = tb.copy(heightDp = it) }
                    "padding" -> parseNum(v)?.toInt()?.let { tb = tb.copy(paddingDp = it) }
                    "margin" -> parseNum(v)?.toInt()?.let { tb = tb.copy(marginDp = it) }
                    "gap", "spacing" -> parseNum(v)?.toInt()?.let { tb = tb.copy(itemSpacingDp = it) }
                    "border-radius", "radius" -> parseNum(v)?.toInt()?.let { tb = tb.copy(cornerRadiusDp = it) }
                    "opacity" -> parseNum(v)?.let { tb = tb.copy(opacity = it) }
                    "icon-size" -> parseNum(v)?.toInt()?.let { tb = tb.copy(iconSizeDp = it) }
                    "font-size" -> parseNum(v)?.toInt()?.let { tb = tb.copy(fontSizeSp = it) }
                    "elevation" -> parseNum(v)?.toInt()?.let { tb = tb.copy(elevationDp = it) }
                    "background", "background-color" -> tb = tb.copy(backgroundHex = v)
                    "border-color" -> tb = tb.copy(borderHex = v)
                    else -> warnings += "Ignored unknown ${targetId.id} property '$k'"
                }
            }
            val clampedTb = tb.clamped()
            val showFloating = if (targetId == HudTargetId.FLOATING_TOOLBAR) clampedTb.visible else profile.showFloatingToolbar
            val showQuick = if (targetId == HudTargetId.QUICK_ACTIONS_TOOLBAR) clampedTb.visible else profile.showQuickActionsBar
            return profile.copy(
                showFloatingToolbar = showFloating,
                showQuickActionsBar = showQuick,
                toolbars = profile.toolbars + (targetId to clampedTb)
            )
        }

        var comp = profile.component(targetId)
        props.forEach { (k, rawV) ->
            val v = resolve(rawV)
            when (k.lowercase()) {
                "visible" -> comp = comp.copy(visible = v.toBooleanStrictOrNull() ?: comp.visible)
                "position" -> comp = comp.copy(positionSlot = HudPositionSlot.fromId(v))
                "width" -> parseNum(v)?.let { comp = comp.copy(widthPercent = it) }
                "height" -> parseNum(v)?.toInt()?.let { comp = comp.copy(heightDp = it) }
                "padding" -> parseNum(v)?.toInt()?.let { comp = comp.copy(paddingDp = it) }
                "margin" -> parseNum(v)?.toInt()?.let { comp = comp.copy(marginDp = it) }
                "border-radius", "radius" -> parseNum(v)?.toInt()?.let { comp = comp.copy(cornerRadiusDp = it) }
                "opacity" -> parseNum(v)?.let { comp = comp.copy(opacity = it) }
                "font-size" -> parseNum(v)?.toInt()?.let { comp = comp.copy(fontSizeSp = it) }
                "icon-size" -> parseNum(v)?.toInt()?.let { comp = comp.copy(iconSizeDp = it) }
                "background", "background-color" -> comp = comp.copy(backgroundHex = v)
                "border-color" -> comp = comp.copy(borderHex = v)
                else -> warnings += "Ignored unknown ${targetId.id} property '$k'"
            }
        }
        val clamped = comp.clamped()
        return profile.copy(
            showTabBar = if (targetId == HudTargetId.TAB_BAR) clamped.visible else profile.showTabBar,
            showBookmarkBar = if (targetId == HudTargetId.BOOKMARK_BAR) clamped.visible else profile.showBookmarkBar,
            showBottomNavBar = if (targetId == HudTargetId.BOTTOM_NAV_BAR) clamped.visible else profile.showBottomNavBar,
            showSidePanel = if (targetId == HudTargetId.SIDE_PANEL) clamped.visible else profile.showSidePanel,
            components = profile.components + (targetId to clamped)
        )
    }

    private fun applyCssPropsToPopup(
        popup: PopupHudConfig,
        props: Map<String, String>,
        vars: Map<String, String>,
        warnings: MutableList<String>
    ): PopupHudConfig {
        fun resolve(raw: String): String =
            if (raw.startsWith("var(") && raw.endsWith(")")) vars[raw.removePrefix("var(").removeSuffix(")").trim()] ?: raw else raw
        fun num(raw: String): Float? = resolve(raw)
            .replace("px", "", ignoreCase = true)
            .replace("dp", "", ignoreCase = true)
            .replace("%", "", ignoreCase = true)
            .replace("sp", "", ignoreCase = true)
            .trim()
            .toFloatOrNull()

        var out = popup
        props.forEach { (k, rawV) ->
            val v = resolve(rawV)
            when (k.lowercase()) {
                "visible", "enabled" -> out = out.copy(enabled = v.toBooleanStrictOrNull() ?: out.enabled)
                "width", "width-percent" -> num(v)?.let { out = out.copy(widthPercent = it) }
                "max-width" -> num(v)?.toInt()?.let { out = out.copy(maxWidthDp = it) }
                "max-height", "height" -> num(v)?.toInt()?.let { out = out.copy(maxHeightDp = it) }
                "position" -> out = out.copy(positionSlot = HudPositionSlot.fromId(v))
                "animation" -> out = out.copy(animation = HudPopupAnimation.fromId(v))
                "border-radius", "radius" -> num(v)?.toInt()?.let { out = out.copy(cornerRadiusDp = it) }
                "padding" -> num(v)?.toInt()?.let { out = out.copy(paddingDp = it) }
                "gap", "spacing" -> num(v)?.toInt()?.let { out = out.copy(itemSpacingDp = it) }
                "item-height" -> num(v)?.toInt()?.let { out = out.copy(itemHeightDp = it) }
                "opacity" -> num(v)?.let { out = out.copy(opacity = it) }
                "font-size" -> num(v)?.toInt()?.let { out = out.copy(fontSizeSp = it) }
                "icon-size" -> num(v)?.toInt()?.let { out = out.copy(iconSizeDp = it) }
                "expand-secondary" -> out = out.copy(expandSecondarySection = v.toBooleanStrictOrNull() ?: out.expandSecondarySection)
                "background", "background-color" -> out = out.copy(backgroundHex = v)
                "border-color" -> out = out.copy(borderHex = v)
                else -> warnings += "Ignored popup property '$k'"
            }
        }
        return out
    }

    private fun applySnippetToProfile(
        profile: BrowserLayoutProfile,
        targetId: HudTargetId,
        obj: JSONObject,
        vars: Map<String, String>,
        warnings: MutableList<String>
    ): BrowserLayoutProfile {
        val map = mutableMapOf<String, String>()
        obj.keys().forEach { k ->
            if (k != "component") map[k] = obj.opt(k)?.toString().orEmpty()
        }
        return applyCssPropsToProfile(profile, targetId, map, vars, warnings)
    }

    private fun profileToJson(profile: BrowserLayoutProfile): JSONObject = JSONObject().apply {
        put("name", profile.name)
        put("isDesktopVariant", profile.isDesktopVariant)
        put("showTabBar", profile.showTabBar)
        put("showBookmarkBar", profile.showBookmarkBar)
        put("showBottomNavBar", profile.showBottomNavBar)
        put("showFloatingToolbar", profile.showFloatingToolbar)
        put("showQuickActionsBar", profile.showQuickActionsBar)
        put("showSidePanel", profile.showSidePanel)
        put("sidePanelTab", profile.sidePanelTab.id)
        put("sidePanelWidthDp", profile.sidePanelWidthDp)
        put("sidePanelOnRight", profile.sidePanelOnRight)
        put("gridSnapEnabled", profile.gridSnapEnabled)
        put("gridSizeDp", profile.gridSizeDp)
        put("preventCollisions", profile.preventCollisions)
        put("regionOrder", JSONArray(profile.regionOrder.map { it.id }))
        put("searchBar", searchBarToJson(profile.searchBar))
        put("components", JSONObject().apply {
            profile.components.forEach { (id, comp) -> put(id.id, componentToJson(comp)) }
        })
        put("toolbars", JSONObject().apply {
            profile.toolbars.forEach { (id, tb) -> put(id.id, toolbarToJson(tb)) }
        })
        put("actions", JSONArray().apply {
            profile.actions.forEach { put(actionToJson(it)) }
        })
        put("popups", JSONObject().apply {
            profile.popups.forEach { (id, popup) -> put(id.id, popupToJson(popup)) }
        })
    }

    private fun jsonToProfile(
        obj: JSONObject,
        fallback: BrowserLayoutProfile,
        isDesktop: Boolean,
        vars: Map<String, String>,
        warnings: MutableList<String>
    ): BrowserLayoutProfile {
        val searchObj = obj.optJSONObject("searchBar")
        val sb = if (searchObj != null) jsonToSearchBar(searchObj, fallback.searchBar) else fallback.searchBar

        val comps = fallback.components.toMutableMap()
        obj.optJSONObject("components")?.let { compsObj ->
            compsObj.keys().forEach { key ->
                val targetId = HudTargetId.fromId(key) ?: return@forEach
                val itemObj = compsObj.optJSONObject(key) ?: return@forEach
                comps[targetId] = jsonToComponent(targetId, itemObj, comps[targetId] ?: HudComponentConfig(targetId))
            }
        }

        val toolbars = fallback.toolbars.toMutableMap()
        obj.optJSONObject("toolbars")?.let { tbObj ->
            tbObj.keys().forEach { key ->
                val targetId = HudTargetId.fromId(key) ?: return@forEach
                val itemObj = tbObj.optJSONObject(key) ?: return@forEach
                toolbars[targetId] = jsonToToolbar(targetId, itemObj, toolbars[targetId] ?: ToolbarHudConfig(targetId))
            }
        }

        val actions = obj.optJSONArray("actions")?.let { arr ->
            val list = mutableListOf<HudActionItemConfig>()
            val seen = mutableSetOf<HudActionId>()
            for (i in 0 until arr.length()) {
                val aObj = arr.optJSONObject(i) ?: continue
                val aid = HudActionId.fromId(aObj.optString("id")) ?: continue
                seen += aid
                val base = fallback.action(aid) ?: HudActionItemConfig(id = aid)
                list += jsonToAction(aid, aObj, base)
            }
            fallback.actions.filter { it.id !in seen }.forEach { list += it }
            list
        } ?: fallback.actions

        val popups = fallback.popups.toMutableMap()
        obj.optJSONObject("popups")?.let { popObj ->
            popObj.keys().forEach { key ->
                val pid = HudPopupId.fromId(key) ?: return@forEach
                val itemObj = popObj.optJSONObject(key) ?: return@forEach
                popups[pid] = jsonToPopup(itemObj, popups[pid] ?: PopupHudConfig(id = pid)).clamped()
            }
        }

        val regionOrder = obj.optJSONArray("regionOrder")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    HudTargetId.fromId(arr.optString(i))?.let { add(it) }
                }
            }.ifEmpty { fallback.regionOrder }
        } ?: fallback.regionOrder

        return fallback.copy(
            name = obj.optString("name", fallback.name),
            isDesktopVariant = obj.optBoolean("isDesktopVariant", isDesktop),
            showTabBar = obj.optBoolean("showTabBar", fallback.showTabBar),
            showBookmarkBar = obj.optBoolean("showBookmarkBar", fallback.showBookmarkBar),
            showBottomNavBar = obj.optBoolean("showBottomNavBar", fallback.showBottomNavBar),
            showFloatingToolbar = obj.optBoolean("showFloatingToolbar", fallback.showFloatingToolbar),
            showQuickActionsBar = obj.optBoolean("showQuickActionsBar", fallback.showQuickActionsBar),
            showSidePanel = obj.optBoolean("showSidePanel", fallback.showSidePanel),
            sidePanelTab = SidePanelTab.fromId(obj.optString("sidePanelTab", fallback.sidePanelTab.id)),
            sidePanelWidthDp = obj.optInt("sidePanelWidthDp", fallback.sidePanelWidthDp).coerceIn(180, 420),
            sidePanelOnRight = obj.optBoolean("sidePanelOnRight", fallback.sidePanelOnRight),
            gridSnapEnabled = obj.optBoolean("gridSnapEnabled", fallback.gridSnapEnabled),
            gridSizeDp = obj.optInt("gridSizeDp", fallback.gridSizeDp).coerceIn(4, 24),
            preventCollisions = obj.optBoolean("preventCollisions", fallback.preventCollisions),
            regionOrder = regionOrder,
            searchBar = sb.clamped(),
            components = comps,
            toolbars = toolbars,
            actions = actions,
            popups = popups
        )
    }

    private fun componentToJson(c: HudComponentConfig): JSONObject = JSONObject().apply {
        put("id", c.id.id)
        put("visible", c.visible)
        put("enabled", c.enabled)
        put("pinned", c.pinned)
        put("expanded", c.expanded)
        put("positionSlot", c.positionSlot.id)
        put("alignment", c.alignment.id)
        put("orientation", c.orientation.id)
        put("widthPercent", c.widthPercent.toDouble())
        put("heightDp", c.heightDp)
        put("scale", c.scale.toDouble())
        put("xOffsetDp", c.xOffsetDp.toDouble())
        put("yOffsetDp", c.yOffsetDp.toDouble())
        put("paddingDp", c.paddingDp)
        put("marginDp", c.marginDp)
        put("itemSpacingDp", c.itemSpacingDp)
        put("opacity", c.opacity.toDouble())
        put("cornerRadiusDp", c.cornerRadiusDp)
        put("backgroundHex", c.backgroundHex)
        put("borderHex", c.borderHex)
        put("borderWidthDp", c.borderWidthDp.toDouble())
        put("elevationDp", c.elevationDp)
        put("fontSizeSp", c.fontSizeSp)
        put("iconSizeDp", c.iconSizeDp)
        put("fontFamily", c.fontFamily.id)
        put("orderIndex", c.orderIndex)
    }

    private fun jsonToComponent(id: HudTargetId, o: JSONObject, f: HudComponentConfig): HudComponentConfig =
        f.copy(
            id = id,
            visible = o.optBoolean("visible", f.visible),
            enabled = o.optBoolean("enabled", f.enabled),
            pinned = o.optBoolean("pinned", f.pinned),
            expanded = o.optBoolean("expanded", f.expanded),
            positionSlot = HudPositionSlot.fromId(o.optString("positionSlot", f.positionSlot.id)),
            alignment = HudAlignment.fromId(o.optString("alignment", f.alignment.id)),
            orientation = HudOrientation.fromId(o.optString("orientation", f.orientation.id)),
            widthPercent = o.optDouble("widthPercent", f.widthPercent.toDouble()).toFloat(),
            heightDp = o.optInt("heightDp", f.heightDp),
            scale = o.optDouble("scale", f.scale.toDouble()).toFloat(),
            xOffsetDp = o.optDouble("xOffsetDp", f.xOffsetDp.toDouble()).toFloat(),
            yOffsetDp = o.optDouble("yOffsetDp", f.yOffsetDp.toDouble()).toFloat(),
            paddingDp = o.optInt("paddingDp", f.paddingDp),
            marginDp = o.optInt("marginDp", f.marginDp),
            itemSpacingDp = o.optInt("itemSpacingDp", f.itemSpacingDp),
            opacity = o.optDouble("opacity", f.opacity.toDouble()).toFloat(),
            cornerRadiusDp = o.optInt("cornerRadiusDp", f.cornerRadiusDp),
            backgroundHex = o.optString("backgroundHex", f.backgroundHex),
            borderHex = o.optString("borderHex", f.borderHex),
            borderWidthDp = o.optDouble("borderWidthDp", f.borderWidthDp.toDouble()).toFloat(),
            elevationDp = o.optInt("elevationDp", f.elevationDp),
            fontSizeSp = o.optInt("fontSizeSp", f.fontSizeSp),
            iconSizeDp = o.optInt("iconSizeDp", f.iconSizeDp),
            fontFamily = HudFontFamily.fromId(o.optString("fontFamily", f.fontFamily.id)),
            orderIndex = o.optInt("orderIndex", f.orderIndex)
        ).clamped()

    private fun searchBarToJson(s: SearchBarHudConfig): JSONObject = JSONObject().apply {
        put("visible", s.visible)
        put("enabled", s.enabled)
        put("positionSlot", s.positionSlot.id)
        put("standaloneBar", s.standaloneBar)
        put("widthPercent", s.widthPercent.toDouble())
        put("heightDp", s.heightDp)
        put("cornerRadiusDp", s.cornerRadiusDp)
        put("paddingDp", s.paddingDp)
        put("marginDp", s.marginDp)
        put("opacity", s.opacity.toDouble())
        put("borderWidthDp", s.borderWidthDp.toDouble())
        put("elevationDp", s.elevationDp)
        put("backgroundHex", s.backgroundHex)
        put("borderHex", s.borderHex)
        put("textColorHex", s.textColorHex)
        put("fontSizeSp", s.fontSizeSp)
        put("fontFamily", s.fontFamily.id)
        put("textAlignment", s.textAlignment.id)
        put("showSearchIcon", s.showSearchIcon)
        put("searchIconOnRight", s.searchIconOnRight)
        put("showSecurityIcon", s.showSecurityIcon)
        put("showBookmarkIcon", s.showBookmarkIcon)
        put("showMicIcon", s.showMicIcon)
        put("showClearIcon", s.showClearIcon)
        put("showEngineSelector", s.showEngineSelector)
        put("engineSelectorOnRight", s.engineSelectorOnRight)
        put("showZoomChip", s.showZoomChip)
        put("showDesktopTogglePill", s.showDesktopTogglePill)
        put("urlDisplayMode", s.urlDisplayMode.id)
        put("suggestionDensityDp", s.suggestionDensityDp)
    }

    private fun jsonToSearchBar(o: JSONObject, f: SearchBarHudConfig): SearchBarHudConfig =
        f.copy(
            visible = o.optBoolean("visible", f.visible),
            enabled = o.optBoolean("enabled", f.enabled),
            positionSlot = HudPositionSlot.fromId(o.optString("positionSlot", f.positionSlot.id)),
            standaloneBar = o.optBoolean("standaloneBar", f.standaloneBar),
            widthPercent = o.optDouble("widthPercent", f.widthPercent.toDouble()).toFloat(),
            heightDp = o.optInt("heightDp", f.heightDp),
            cornerRadiusDp = o.optInt("cornerRadiusDp", f.cornerRadiusDp),
            paddingDp = o.optInt("paddingDp", f.paddingDp),
            marginDp = o.optInt("marginDp", f.marginDp),
            opacity = o.optDouble("opacity", f.opacity.toDouble()).toFloat(),
            borderWidthDp = o.optDouble("borderWidthDp", f.borderWidthDp.toDouble()).toFloat(),
            elevationDp = o.optInt("elevationDp", f.elevationDp),
            backgroundHex = o.optString("backgroundHex", f.backgroundHex),
            borderHex = o.optString("borderHex", f.borderHex),
            textColorHex = o.optString("textColorHex", f.textColorHex),
            fontSizeSp = o.optInt("fontSizeSp", f.fontSizeSp),
            fontFamily = HudFontFamily.fromId(o.optString("fontFamily", f.fontFamily.id)),
            textAlignment = HudAlignment.fromId(o.optString("textAlignment", f.textAlignment.id)),
            showSearchIcon = o.optBoolean("showSearchIcon", f.showSearchIcon),
            searchIconOnRight = o.optBoolean("searchIconOnRight", f.searchIconOnRight),
            showSecurityIcon = o.optBoolean("showSecurityIcon", f.showSecurityIcon),
            showBookmarkIcon = o.optBoolean("showBookmarkIcon", f.showBookmarkIcon),
            showMicIcon = o.optBoolean("showMicIcon", f.showMicIcon),
            showClearIcon = o.optBoolean("showClearIcon", f.showClearIcon),
            showEngineSelector = o.optBoolean("showEngineSelector", f.showEngineSelector),
            engineSelectorOnRight = o.optBoolean("engineSelectorOnRight", f.engineSelectorOnRight),
            showZoomChip = o.optBoolean("showZoomChip", f.showZoomChip),
            showDesktopTogglePill = o.optBoolean("showDesktopTogglePill", f.showDesktopTogglePill),
            urlDisplayMode = HudUrlDisplayMode.fromId(o.optString("urlDisplayMode", f.urlDisplayMode.id)),
            suggestionDensityDp = o.optInt("suggestionDensityDp", f.suggestionDensityDp)
        ).clamped()

    private fun toolbarToJson(t: ToolbarHudConfig): JSONObject = JSONObject().apply {
        put("toolbarId", t.toolbarId.id)
        put("visible", t.visible)
        put("enabled", t.enabled)
        put("pinned", t.pinned)
        put("expanded", t.expanded)
        put("positionSlot", t.positionSlot.id)
        put("alignment", t.alignment.id)
        put("orientation", t.orientation.id)
        put("heightDp", t.heightDp)
        put("widthPercent", t.widthPercent.toDouble())
        put("paddingDp", t.paddingDp)
        put("marginDp", t.marginDp)
        put("itemSpacingDp", t.itemSpacingDp)
        put("cornerRadiusDp", t.cornerRadiusDp)
        put("opacity", t.opacity.toDouble())
        put("backgroundHex", t.backgroundHex)
        put("borderHex", t.borderHex)
        put("borderWidthDp", t.borderWidthDp.toDouble())
        put("elevationDp", t.elevationDp)
        put("iconSizeDp", t.iconSizeDp)
        put("fontSizeSp", t.fontSizeSp)
        put("xOffsetDp", t.xOffsetDp.toDouble())
        put("yOffsetDp", t.yOffsetDp.toDouble())
    }

    private fun jsonToToolbar(id: HudTargetId, o: JSONObject, f: ToolbarHudConfig): ToolbarHudConfig =
        f.copy(
            toolbarId = id,
            visible = o.optBoolean("visible", f.visible),
            enabled = o.optBoolean("enabled", f.enabled),
            pinned = o.optBoolean("pinned", f.pinned),
            expanded = o.optBoolean("expanded", f.expanded),
            positionSlot = HudPositionSlot.fromId(o.optString("positionSlot", f.positionSlot.id)),
            alignment = HudAlignment.fromId(o.optString("alignment", f.alignment.id)),
            orientation = HudOrientation.fromId(o.optString("orientation", f.orientation.id)),
            heightDp = o.optInt("heightDp", f.heightDp),
            widthPercent = o.optDouble("widthPercent", f.widthPercent.toDouble()).toFloat(),
            paddingDp = o.optInt("paddingDp", f.paddingDp),
            marginDp = o.optInt("marginDp", f.marginDp),
            itemSpacingDp = o.optInt("itemSpacingDp", f.itemSpacingDp),
            cornerRadiusDp = o.optInt("cornerRadiusDp", f.cornerRadiusDp),
            opacity = o.optDouble("opacity", f.opacity.toDouble()).toFloat(),
            backgroundHex = o.optString("backgroundHex", f.backgroundHex),
            borderHex = o.optString("borderHex", f.borderHex),
            borderWidthDp = o.optDouble("borderWidthDp", f.borderWidthDp.toDouble()).toFloat(),
            elevationDp = o.optInt("elevationDp", f.elevationDp),
            iconSizeDp = o.optInt("iconSizeDp", f.iconSizeDp),
            fontSizeSp = o.optInt("fontSizeSp", f.fontSizeSp),
            xOffsetDp = o.optDouble("xOffsetDp", f.xOffsetDp.toDouble()).toFloat(),
            yOffsetDp = o.optDouble("yOffsetDp", f.yOffsetDp.toDouble()).toFloat()
        ).clamped()

    private fun actionToJson(a: HudActionItemConfig): JSONObject = JSONObject().apply {
        put("id", a.id.id)
        put("placement", a.placement.id)
        put("visible", a.visible)
        put("enabled", a.enabled)
        put("pinned", a.pinned)
        put("orderIndex", a.orderIndex)
        put("iconSizeDp", a.iconSizeDp)
        put("fontSizeSp", a.fontSizeSp)
        put("customBgHex", a.customBgHex)
        put("customTintHex", a.customTintHex)
    }

    private fun jsonToAction(id: HudActionId, o: JSONObject, f: HudActionItemConfig): HudActionItemConfig =
        f.copy(
            id = id,
            placement = ActionPlacement.fromId(o.optString("placement", f.placement.id)),
            visible = o.optBoolean("visible", f.visible),
            enabled = o.optBoolean("enabled", f.enabled),
            pinned = o.optBoolean("pinned", f.pinned),
            orderIndex = o.optInt("orderIndex", f.orderIndex),
            iconSizeDp = o.optInt("iconSizeDp", f.iconSizeDp),
            fontSizeSp = o.optInt("fontSizeSp", f.fontSizeSp),
            customBgHex = o.optString("customBgHex", f.customBgHex),
            customTintHex = o.optString("customTintHex", f.customTintHex)
        ).clamped()

    private fun popupToJson(p: PopupHudConfig): JSONObject = JSONObject().apply {
        put("id", p.id.id)
        put("enabled", p.enabled)
        put("widthPercent", p.widthPercent.toDouble())
        put("maxWidthDp", p.maxWidthDp)
        put("maxHeightDp", p.maxHeightDp)
        put("positionSlot", p.positionSlot.id)
        put("alignment", p.alignment.id)
        put("xOffsetDp", p.xOffsetDp.toDouble())
        put("yOffsetDp", p.yOffsetDp.toDouble())
        put("animation", p.animation.id)
        put("opacity", p.opacity.toDouble())
        put("cornerRadiusDp", p.cornerRadiusDp)
        put("paddingDp", p.paddingDp)
        put("itemSpacingDp", p.itemSpacingDp)
        put("itemHeightDp", p.itemHeightDp)
        put("iconSizeDp", p.iconSizeDp)
        put("fontSizeSp", p.fontSizeSp)
        put("backgroundHex", p.backgroundHex)
        put("borderHex", p.borderHex)
        put("borderWidthDp", p.borderWidthDp.toDouble())
        put("elevationDp", p.elevationDp)
        put("expandSecondarySection", p.expandSecondarySection)
        put("showHeaderCustomizeChip", p.showHeaderCustomizeChip)
        put("hiddenItems", JSONArray(p.hiddenItems))
        put("itemOrder", JSONArray(p.itemOrder))
    }

    private fun jsonToPopup(o: JSONObject, f: PopupHudConfig): PopupHudConfig {
        val hidden = o.optJSONArray("hiddenItems")?.let { arr ->
            buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
        } ?: f.hiddenItems
        val order = o.optJSONArray("itemOrder")?.let { arr ->
            buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
        } ?: f.itemOrder
        return f.copy(
            enabled = o.optBoolean("enabled", f.enabled),
            widthPercent = o.optDouble("widthPercent", f.widthPercent.toDouble()).toFloat(),
            maxWidthDp = o.optInt("maxWidthDp", f.maxWidthDp),
            maxHeightDp = o.optInt("maxHeightDp", f.maxHeightDp),
            positionSlot = HudPositionSlot.fromId(o.optString("positionSlot", f.positionSlot.id)),
            alignment = HudAlignment.fromId(o.optString("alignment", f.alignment.id)),
            xOffsetDp = o.optDouble("xOffsetDp", f.xOffsetDp.toDouble()).toFloat(),
            yOffsetDp = o.optDouble("yOffsetDp", f.yOffsetDp.toDouble()).toFloat(),
            animation = HudPopupAnimation.fromId(o.optString("animation", f.animation.id)),
            opacity = o.optDouble("opacity", f.opacity.toDouble()).toFloat(),
            cornerRadiusDp = o.optInt("cornerRadiusDp", f.cornerRadiusDp),
            paddingDp = o.optInt("paddingDp", f.paddingDp),
            itemSpacingDp = o.optInt("itemSpacingDp", f.itemSpacingDp),
            itemHeightDp = o.optInt("itemHeightDp", f.itemHeightDp),
            iconSizeDp = o.optInt("iconSizeDp", f.iconSizeDp),
            fontSizeSp = o.optInt("fontSizeSp", f.fontSizeSp),
            backgroundHex = o.optString("backgroundHex", f.backgroundHex),
            borderHex = o.optString("borderHex", f.borderHex),
            borderWidthDp = o.optDouble("borderWidthDp", f.borderWidthDp.toDouble()).toFloat(),
            elevationDp = o.optInt("elevationDp", f.elevationDp),
            expandSecondarySection = o.optBoolean("expandSecondarySection", f.expandSecondarySection),
            showHeaderCustomizeChip = o.optBoolean("showHeaderCustomizeChip", f.showHeaderCustomizeChip),
            hiddenItems = hidden,
            itemOrder = order
        )
    }
}
