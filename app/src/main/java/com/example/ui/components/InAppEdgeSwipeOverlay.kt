package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.EdgeZoneEntity
import com.example.data.local.PadSlotEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.GestureMode
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType
import com.example.data.preferences.EdgePadSettings
import com.example.launcher.LaunchOutcome
import kotlin.math.roundToInt

data class ActivePadSession(
    val currentPad: PadWithSlots,
    val anchorEdge: ScreenEdge,
    val anchorOffset: Offset,
    val isPinnedOpen: Boolean
)

@Composable
fun InAppEdgeSwipeContainer(
    padsWithSlots: List<PadWithSlots>,
    edgeZones: List<EdgeZoneEntity>,
    settings: EdgePadSettings,
    isTorchOn: Boolean,
    programmaticOpenPadId: Long?,
    onProgrammaticOpenConsumed: () -> Unit,
    onExecuteSlot: (PadSlotEntity) -> LaunchOutcome,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var session by remember { mutableStateOf<ActivePadSession?>(null) }
    val padHistoryStack = remember { mutableStateListOf<PadWithSlots>() }
    var hoveredSlotIndex by remember { mutableIntStateOf(-1) }
    var hasEnteredSlotInDrag by remember { mutableStateOf(false) }
    val slotBoundsMap = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(programmaticOpenPadId, padsWithSlots) {
        if (programmaticOpenPadId != null) {
            val target = padsWithSlots.firstOrNull { it.pad.id == programmaticOpenPadId }
            if (target != null) {
                padHistoryStack.clear()
                hoveredSlotIndex = -1
                hasEnteredSlotInDrag = false
                session = ActivePadSession(
                    currentPad = target,
                    anchorEdge = ScreenEdge.RIGHT,
                    anchorOffset = Offset.Zero,
                    isPinnedOpen = true
                )
            }
            onProgrammaticOpenConsumed()
        }
    }

    fun closeSession() {
        session = null
        padHistoryStack.clear()
        hoveredSlotIndex = -1
        hasEnteredSlotInDrag = false
        slotBoundsMap.clear()
    }

    BackHandler(enabled = session != null) {
        val prev = padHistoryStack.removeLastOrNull()
        val active = session
        if (prev != null && active != null) {
            slotBoundsMap.clear()
            hoveredSlotIndex = -1
            session = active.copy(currentPad = prev)
        } else {
            closeSession()
        }
    }

    fun triggerSlot(slot: PadSlotEntity) {
        if (slot.actionType == SlotActionType.SUB_PAD) {
            val targetId = slot.targetValue.toLongOrNull()
            val nextPad = padsWithSlots.firstOrNull { it.pad.id == targetId }
            val active = session
            if (nextPad != null && active != null) {
                padHistoryStack.add(active.currentPad)
                slotBoundsMap.clear()
                hoveredSlotIndex = -1
                session = active.copy(currentPad = nextPad, isPinnedOpen = true)
                return
            }
        }
        val outcome = onExecuteSlot(slot)
        if (outcome !is LaunchOutcome.SwitchSubPad) {
            closeSession()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val thresholdPx = with(density) { settings.swipeThresholdDp.dp.toPx() }

        // Main app content
        content()

        // Interactive edge hotspot strips along screen borders (zero-permission in-app live SwipePad!)
        edgeZones.filter { it.enabled }.forEach { zone ->
            val zoneColor = Color(zone.colorHex)
            val bonusDp = if (settings.aggressiveEdgeCapture) 12 else 0
            val thicknessDp = (zone.thicknessDp.coerceIn(16, 56) + bonusDp).dp
            val isBottom = zone.edge == ScreenEdge.BOTTOM

            val zoneOffsetX = when (zone.edge) {
                ScreenEdge.LEFT -> 0f
                ScreenEdge.RIGHT -> containerWidthPx - with(density) { thicknessDp.toPx() }
                ScreenEdge.BOTTOM -> {
                    val zoneLen = containerWidthPx * zone.lengthPercent.coerceIn(0.15f, 0.7f)
                    (containerWidthPx - zoneLen) * zone.positionPercent.coerceIn(0.05f, 0.95f)
                }
            }
            val zoneOffsetY = when (zone.edge) {
                ScreenEdge.LEFT, ScreenEdge.RIGHT -> {
                    val zoneLen = containerHeightPx * zone.lengthPercent.coerceIn(0.12f, 0.6f)
                    (containerHeightPx - zoneLen) * zone.positionPercent.coerceIn(0.05f, 0.95f)
                }
                ScreenEdge.BOTTOM -> containerHeightPx - with(density) { thicknessDp.toPx() }
            }

            val zoneWidth = if (isBottom) maxWidth * zone.lengthPercent.coerceIn(0.15f, 0.7f) else thicknessDp
            val zoneHeight = if (isBottom) thicknessDp else maxHeight * zone.lengthPercent.coerceIn(0.12f, 0.6f)

            Box(
                modifier = Modifier
                    .zIndex(10f)
                    .offset { IntOffset(zoneOffsetX.roundToInt(), zoneOffsetY.roundToInt()) }
                    .size(width = zoneWidth, height = zoneHeight)
                    .then(
                        if (!isBottom && settings.aggressiveEdgeCapture) {
                            Modifier.systemGestureExclusion()
                        } else {
                            Modifier
                        }
                    )
                    .testTag("edge_hotspot_${zone.id}")
                    .pointerInput(zone, padsWithSlots, settings) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val downLocal = down.position
                            var openedThisGesture = false

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (openedThisGesture) {
                                        val active = session
                                        val hoveredSlot = active?.currentPad?.slots?.firstOrNull {
                                            it.slotIndex == hoveredSlotIndex
                                        }
                                        when (settings.gestureMode) {
                                            GestureMode.HOLD_AND_RELEASE -> {
                                                if (hoveredSlot != null) triggerSlot(hoveredSlot) else closeSession()
                                            }
                                            GestureMode.FLICK_AND_TAP -> {
                                                if (active != null) {
                                                    session = active.copy(isPinnedOpen = true)
                                                    hoveredSlotIndex = -1
                                                }
                                            }
                                            GestureMode.HYBRID -> {
                                                if (hoveredSlot != null && hasEnteredSlotInDrag) {
                                                    triggerSlot(hoveredSlot)
                                                } else if (active != null) {
                                                    session = active.copy(isPinnedOpen = true)
                                                    hoveredSlotIndex = -1
                                                }
                                            }
                                        }
                                    }
                                    break
                                }

                                val dx = change.position.x - downLocal.x
                                val dy = change.position.y - downLocal.y
                                val triggered = when (zone.edge) {
                                    ScreenEdge.LEFT -> dx >= thresholdPx
                                    ScreenEdge.RIGHT -> -dx >= thresholdPx
                                    ScreenEdge.BOTTOM -> -dy >= thresholdPx
                                }

                                if (!openedThisGesture && triggered) {
                                    val pad = padsWithSlots.firstOrNull { it.pad.id == zone.targetPadId }
                                        ?: padsWithSlots.firstOrNull()
                                    if (pad != null) {
                                        openedThisGesture = true
                                        hasEnteredSlotInDrag = false
                                        hoveredSlotIndex = -1
                                        padHistoryStack.clear()
                                        if (settings.hapticFeedback) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        val rootX = zoneOffsetX + change.position.x
                                        val rootY = zoneOffsetY + change.position.y
                                        session = ActivePadSession(
                                            currentPad = pad,
                                            anchorEdge = zone.edge,
                                            anchorOffset = Offset(rootX, rootY),
                                            isPinnedOpen = (settings.gestureMode == GestureMode.FLICK_AND_TAP)
                                        )
                                        change.consume()
                                    }
                                }

                                if (openedThisGesture) {
                                    change.consume()
                                    val rootPoint = Offset(
                                        zoneOffsetX + change.position.x,
                                        zoneOffsetY + change.position.y
                                    )
                                    val hitIdx = slotBoundsMap.entries.firstOrNull { (_, rect) ->
                                        rect.contains(rootPoint)
                                    }?.key ?: -1

                                    if (hitIdx != hoveredSlotIndex) {
                                        hoveredSlotIndex = hitIdx
                                        if (hitIdx >= 0) {
                                            hasEnteredSlotInDrag = true
                                            if (settings.hapticFeedback) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = when (zone.edge) {
                    ScreenEdge.LEFT -> Alignment.CenterStart
                    ScreenEdge.RIGHT -> Alignment.CenterEnd
                    ScreenEdge.BOTTOM -> Alignment.BottomCenter
                }
            ) {
                if (zone.showIndicator) {
                    val pillModifier = if (isBottom) {
                        Modifier
                            .padding(bottom = 3.dp)
                            .width(44.dp)
                            .height(5.dp)
                    } else {
                        Modifier
                            .padding(horizontal = 2.dp)
                            .width(5.dp)
                            .height(52.dp)
                    }
                    Box(
                        modifier = pillModifier
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        zoneColor.copy(alpha = 0.85f),
                                        zoneColor.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                }
            }
        }

        // Active Floating Pad Overlay
        AnimatedVisibility(
            visible = session != null,
            enter = fadeIn() + scaleIn(
                initialScale = 0.86f,
                transformOrigin = TransformOrigin.Center,
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(20f)
        ) {
            val active = session ?: return@AnimatedVisibility
            val pad = active.currentPad.pad
            val slotsMap = remember(active.currentPad.slots) {
                active.currentPad.slots.associateBy { it.slotIndex }
            }
            val accent = Color(pad.accentColorHex)
            val hoveredSlot = slotsMap[hoveredSlotIndex]

            val panelAlignment = when (active.anchorEdge) {
                ScreenEdge.LEFT -> Alignment.CenterStart
                ScreenEdge.RIGHT -> Alignment.CenterEnd
                ScreenEdge.BOTTOM -> Alignment.BottomCenter
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { closeSession() }
                    )
                    .padding(horizontal = 18.dp, vertical = 24.dp),
                contentAlignment = panelAlignment
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Floating Hover Preview Pill
                    AnimatedVisibility(visible = hoveredSlot != null) {
                        hoveredSlot?.let { preview ->
                            Surface(
                                color = accent,
                                shape = CircleShape,
                                shadowElevation = 8.dp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = if (preview.actionType == SlotActionType.SUB_PAD) {
                                        "Open ${preview.label}"
                                    } else {
                                        preview.label
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF090D14),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Frosted Pad Container
                    val padScale = settings.padScale.coerceIn(0.85f, 1.55f)
                    val gapDp = (10f * padScale.coerceAtMost(1.3f)).dp
                    val baseTileDp = if (pad.columns >= 4) 68.dp else 80.dp
                    val maxTileWidth = (this@BoxWithConstraints.maxWidth - 76.dp - gapDp * (pad.columns - 1)) / pad.columns
                    val maxTileHeight = (this@BoxWithConstraints.maxHeight - 210.dp - gapDp * (pad.rows - 1)) / pad.rows
                    val tileSize = minOf(baseTileDp * padScale, maxTileWidth, maxTileHeight).coerceAtLeast(48.dp)
                    val gridWidth = tileSize * pad.columns + gapDp * (pad.columns - 1)
                    val tileIconSize = (tileSize * if (settings.showLabels) 0.44f else 0.54f).coerceIn(24.dp, 58.dp)

                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = settings.padOpacity),
                        shape = RoundedCornerShape(26.dp),
                        tonalElevation = 10.dp,
                        shadowElevation = 18.dp,
                        modifier = Modifier
                            .border(
                                width = 1.5.dp,
                                color = accent.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(gapDp)
                        ) {
                            Row(
                                modifier = Modifier.width(gridWidth),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (padHistoryStack.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                val prev = padHistoryStack.removeLastOrNull()
                                                if (prev != null) {
                                                    slotBoundsMap.clear()
                                                    hoveredSlotIndex = -1
                                                    session = active.copy(currentPad = prev)
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to parent pad",
                                                tint = accent
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = pad.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (active.isPinnedOpen) "Tap a tile to launch" else "Release on a tile",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { closeSession() },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("close_overlay_pad_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss pad",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            for (r in 0 until pad.rows) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(gapDp)
                                ) {
                                    for (c in 0 until pad.columns) {
                                        val idx = r * pad.columns + c
                                        val slot = slotsMap[idx]
                                        val isHovered = idx == hoveredSlotIndex && slot != null
                                        val scale by animateFloatAsState(
                                            targetValue = if (isHovered) 1.1f else 1.0f,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "tileScale"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .size(tileSize)
                                                .scale(scale)
                                                .onGloballyPositioned { coords ->
                                                    slotBoundsMap[idx] = coords.boundsInRoot()
                                                }
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    when {
                                                        isHovered -> accent.copy(alpha = 0.28f)
                                                        slot != null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f)
                                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                    }
                                                )
                                                .border(
                                                    width = if (isHovered) 1.8.dp else 1.dp,
                                                    color = when {
                                                        isHovered -> accent
                                                        slot != null -> Color(slot.badgeColorHex).copy(alpha = 0.35f)
                                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                                    },
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .then(
                                                    if (slot != null) {
                                                        Modifier.clickable { triggerSlot(slot) }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (slot != null) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    SlotIconBadge(
                                                        slot = slot,
                                                        isTorchOn = isTorchOn,
                                                        size = tileIconSize
                                                    )
                                                    if (settings.showLabels) {
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            text = slot.label,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Medium
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .alpha(0.35f)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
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
        }
    }
}
