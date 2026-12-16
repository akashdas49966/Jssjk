package com.akash.desktopbrowser.hud

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt

data class SnapResult(
    val xDp: Float,
    val yDp: Float,
    val showCenterXGuide: Boolean,
    val showCenterYGuide: Boolean
)

data class HudBoxBounds(
    val id: HudTargetId,
    val leftDp: Float,
    val topDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val criticalProtected: Boolean = false
) {
    val rightDp: Float get() = leftDp + widthDp
    val bottomDp: Float get() = topDp + heightDp
}

class HudHistoryController(private val maxHistory: Int = 35) {
    private val undoStack = ArrayDeque<HudWorkspaceState>()
    private val redoStack = ArrayDeque<HudWorkspaceState>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun pushSnapshot(previousState: HudWorkspaceState) {
        if (undoStack.lastOrNull() == previousState) return
        if (undoStack.size >= maxHistory) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previousState)
        redoStack.clear()
    }

    fun undo(currentState: HudWorkspaceState): HudWorkspaceState? {
        val prev = undoStack.removeLastOrNull() ?: return null
        if (redoStack.size >= maxHistory) {
            redoStack.removeFirst()
        }
        redoStack.addLast(currentState)
        return prev
    }

    fun redo(currentState: HudWorkspaceState): HudWorkspaceState? {
        val next = redoStack.removeLastOrNull() ?: return null
        if (undoStack.size >= maxHistory) {
            undoStack.removeFirst()
        }
        undoStack.addLast(currentState)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}

object HudLayoutGeometry {

    fun snapValue(valueDp: Float, snapEnabled: Boolean, gridDp: Int): Float {
        if (!snapEnabled || gridDp <= 1) return valueDp
        return ((valueDp / gridDp).roundToInt() * gridDp).toFloat()
    }

    fun snapDragWithGuides(
        rawX: Float,
        rawY: Float,
        snapEnabled: Boolean,
        gridDp: Int,
        maxX: Float = 240f,
        maxY: Float = 240f
    ): SnapResult {
        val centerThreshold = 8f
        val showCenterX = abs(rawX) <= centerThreshold
        val showCenterY = abs(rawY) <= centerThreshold
        val xSnapped = if (showCenterX) 0f else snapValue(rawX, snapEnabled, gridDp)
        val ySnapped = if (showCenterY) 0f else snapValue(rawY, snapEnabled, gridDp)
        return SnapResult(
            xDp = xSnapped.coerceIn(-maxX, maxX),
            yDp = ySnapped.coerceIn(-maxY, maxY),
            showCenterXGuide = showCenterX,
            showCenterYGuide = showCenterY
        )
    }

    fun clampSize(
        widthPercent: Float,
        heightDp: Int,
        minWidthPercent: Float = 35f,
        maxWidthPercent: Float = 100f,
        minHeightDp: Int = 34,
        maxHeightDp: Int = 240
    ): Pair<Float, Int> =
        widthPercent.coerceIn(minWidthPercent, maxWidthPercent) to
            heightDp.coerceIn(minHeightDp, maxHeightDp)

    /**
     * Prevents a dragged/floating element from covering protected core browser areas
     * (like critical navigation/address controls) when preventCollisions = true.
     */
    fun resolveCollisionFreeOffset(
        candidate: HudBoxBounds,
        obstacles: List<HudBoxBounds>,
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        preventCollisions: Boolean
    ): Pair<Float, Float> {
        var left = candidate.leftDp.coerceIn(4f, (viewportWidthDp - candidate.widthDp - 4f).coerceAtLeast(4f))
        var top = candidate.topDp.coerceIn(4f, (viewportHeightDp - candidate.heightDp - 4f).coerceAtLeast(4f))

        if (!preventCollisions) return left to top

        for (obstacle in obstacles) {
            if (obstacle.id == candidate.id || !obstacle.criticalProtected) continue
            val overlapsX = left < obstacle.rightDp && (left + candidate.widthDp) > obstacle.leftDp
            val overlapsY = top < obstacle.bottomDp && (top + candidate.heightDp) > obstacle.topDp
            if (overlapsX && overlapsY) {
                // Push below top obstacle or above bottom obstacle whichever moves least
                val pushDownTop = obstacle.bottomDp + 6f
                val pushUpTop = obstacle.topDp - candidate.heightDp - 6f
                val canPushDown = pushDownTop + candidate.heightDp <= viewportHeightDp - 4f
                val canPushUp = pushUpTop >= 4f
                top = when {
                    canPushDown && canPushUp -> {
                        if (abs(pushDownTop - top) <= abs(top - pushUpTop)) pushDownTop else pushUpTop
                    }
                    canPushDown -> pushDownTop
                    canPushUp -> pushUpTop
                    else -> top
                }
            }
        }
        return left to top
    }

    fun parseHexColorOrNull(hex: String?, variables: Map<String, String> = emptyMap()): Color? {
        if (hex.isNullOrBlank()) return null
        val trimmed = hex.trim()
        val resolved = if (trimmed.startsWith("var(") && trimmed.endsWith(")")) {
            val key = trimmed.removePrefix("var(").removeSuffix(")").trim()
            variables[key].orEmpty()
        } else if (trimmed.startsWith("--")) {
            variables[trimmed].orEmpty()
        } else {
            trimmed
        }
        val clean = resolved.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return null
        return runCatching {
            val value = clean.toLong(16)
            val argb = if (clean.length == 6) (0xFF000000L or value) else value
            Color(argb)
        }.getOrNull()
    }
}
