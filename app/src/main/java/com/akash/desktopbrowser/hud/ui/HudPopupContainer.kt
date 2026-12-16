package com.akash.desktopbrowser.hud.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.HudAlignment
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupAnimation
import com.akash.desktopbrowser.hud.HudPositionSlot
import com.akash.desktopbrowser.hud.HudTargetId
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.hud.PopupHudConfig
import kotlin.math.roundToInt

fun popupEnterTransition(animation: HudPopupAnimation): EnterTransition = when (animation) {
    HudPopupAnimation.FADE -> fadeIn(tween(180))
    HudPopupAnimation.SLIDE -> fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 5 }
    HudPopupAnimation.SCALE -> fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.92f)
    HudPopupAnimation.NONE -> EnterTransition.None
}

fun popupExitTransition(animation: HudPopupAnimation): ExitTransition = when (animation) {
    HudPopupAnimation.FADE -> fadeOut(tween(140))
    HudPopupAnimation.SLIDE -> fadeOut(tween(140)) + slideOutVertically(tween(150)) { it / 5 }
    HudPopupAnimation.SCALE -> fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.94f)
    HudPopupAnimation.NONE -> ExitTransition.None
}

fun popupBoxAlignment(positionSlot: HudPositionSlot, alignment: HudAlignment): Alignment {
    val vertical = when (positionSlot) {
        HudPositionSlot.TOP -> Alignment.TopCenter
        HudPositionSlot.BOTTOM -> Alignment.BottomCenter
        else -> Alignment.Center
    }
    return when {
        vertical == Alignment.TopCenter && alignment == HudAlignment.START -> Alignment.TopStart
        vertical == Alignment.TopCenter && alignment == HudAlignment.END -> Alignment.TopEnd
        vertical == Alignment.BottomCenter && alignment == HudAlignment.START -> Alignment.BottomStart
        vertical == Alignment.BottomCenter && alignment == HudAlignment.END -> Alignment.BottomEnd
        vertical == Alignment.Center && alignment == HudAlignment.START -> Alignment.CenterStart
        vertical == Alignment.Center && alignment == HudAlignment.END -> Alignment.CenterEnd
        else -> vertical
    }
}

@Composable
fun HudPopupSurface(
    config: PopupHudConfig,
    modifier: Modifier = Modifier,
    onDragDelta: ((dxDp: Float, dyDp: Float) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val workspace = LocalHudWorkspace.current
    val density = LocalDensity.current
    val bgColor = HudLayoutGeometry.parseHexColorOrNull(config.backgroundHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.surface
    val borderColor = HudLayoutGeometry.parseHexColorOrNull(config.borderHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)

    val offsetPxX = with(density) { config.xOffsetDp.dp.roundToPx() }
    val offsetPxY = with(density) { config.yOffsetDp.dp.roundToPx() }

    val dragMod = if (onDragDelta != null) {
        Modifier.pointerInput(config.id, onDragDelta) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                onDragDelta(dragAmount.x / density.density, dragAmount.y / density.density)
            }
        }
    } else {
        Modifier
    }

    Surface(
        shape = RoundedCornerShape(config.cornerRadiusDp.dp),
        color = bgColor,
        shadowElevation = config.elevationDp.dp,
        border = if (config.borderWidthDp > 0f) BorderStroke(config.borderWidthDp.dp, borderColor) else null,
        modifier = modifier
            .offset { IntOffset(offsetPxX, offsetPxY) }
            .fillMaxWidth(config.widthPercent / 100f)
            .widthIn(max = config.maxWidthDp.dp)
            .heightIn(max = config.maxHeightDp.dp)
            .alpha(config.opacity)
            .then(dragMod)
    ) {
        Column(
            modifier = Modifier.padding(config.paddingDp.dp)
        ) {
            content()
        }
    }
}

@Composable
fun HudInteractiveChromeWrapper(
    targetId: HudTargetId,
    isLiveEditMode: Boolean,
    isSelected: Boolean,
    onSelectTarget: (HudTargetId) -> Unit,
    onOpenInspector: (HudTargetId) -> Unit = {},
    onDragOffset: (dxDp: Float, dyDp: Float) -> Unit = { _, _ -> },
    onResizeDelta: (dwPercent: Float, dhDp: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Box(modifier = modifier) {
        content()
        if (isLiveEditMode) {
            val borderColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else Color.Transparent
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelectTarget(targetId) }
                    .pointerInput(targetId, isLiveEditMode) {
                        detectDragGestures(
                            onDragStart = {
                                dragAccumX = 0f
                                dragAccumY = 0f
                                onSelectTarget(targetId)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x / density.density
                                dragAccumY += dragAmount.y / density.density
                                onDragOffset(dragAmount.x / density.density, dragAmount.y / density.density)
                            }
                        )
                    }
                    .testTag("hud_edit_overlay_${targetId.id}")
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                        .clickable {
                            onSelectTarget(targetId)
                            onOpenInspector(targetId)
                        }
                ) {
                    Text(
                        text = targetId.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (isSelected) {
                    // Bottom-Right Resize Handle (minimum 48dp hit box, compact visual knob)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .pointerInput(targetId) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dw = (dragAmount.x / density.density) * 0.25f
                                    val dh = (dragAmount.y / density.density).roundToInt()
                                    if (dw != 0f || dh != 0) {
                                        onResizeDelta(dw, dh)
                                    }
                                }
                            }
                            .testTag("hud_resize_handle_${targetId.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(16.dp)
                        ) {}
                    }
                }
            }
        }
    }
}

@Composable
fun HudLiveEditFloatingBanner(
    selectedTarget: HudTargetId?,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenStudio: () -> Unit,
    onResetProfile: () -> Unit,
    onAdjustHeight: (Int) -> Unit,
    onAdjustWidth: (Float) -> Unit,
    onToggleVisibility: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 12.dp)
            .testTag("hud_live_edit_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Visual HUD Edit Mode",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedTarget?.let { "Selected: ${it.label} (drag or use handles)" }
                            ?: "Tap any bar to select, drag to move, or drag corner knob to resize",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("hud_live_undo_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Undo HUD change")
                }
                IconButton(
                    onClick = onResetProfile,
                    modifier = Modifier.testTag("hud_live_reset_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Reset layout")
                }
                TextButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("hud_live_done_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }

            if (selectedTarget != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniStepChip(label = "-H", onClick = { onAdjustHeight(-4) })
                    MiniStepChip(label = "+H", onClick = { onAdjustHeight(4) })
                    MiniStepChip(label = "-W", onClick = { onAdjustWidth(-5f) })
                    MiniStepChip(label = "+W", onClick = { onAdjustWidth(5f) })
                    MiniStepChip(label = "Hide", onClick = onToggleVisibility)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onOpenStudio) {
                        Text("Inspector", fontSize = 12.sp)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onRedo, enabled = canRedo) {
                        Text("Redo", fontSize = 12.sp)
                    }
                    TextButton(onClick = onOpenStudio) {
                        Text("Open Full Studio", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStepChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
