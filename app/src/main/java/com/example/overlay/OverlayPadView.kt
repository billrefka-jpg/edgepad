package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import com.example.data.local.PadSlotEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.GestureMode
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType
import com.example.data.preferences.EdgePadSettings
import com.example.launcher.InstalledAppsRepository
import kotlin.math.min

@SuppressLint("ViewConstructor")
class OverlayPadView(
    context: Context,
    private val initialPad: PadWithSlots,
    private val allPads: List<PadWithSlots>,
    private val anchorEdge: ScreenEdge,
    private val anchorX: Float,
    private val anchorY: Float,
    private val settings: EdgePadSettings,
    private val appsRepository: InstalledAppsRepository,
    private val onExecuteSlot: (PadSlotEntity) -> Boolean,
    private val onDismiss: () -> Unit
) : View(context) {

    private var currentPad: PadWithSlots = initialPad
    private val padStack = ArrayDeque<PadWithSlots>()
    private var hoveredIndex: Int = -1
    private var isPinnedOpen: Boolean = (settings.gestureMode == GestureMode.FLICK_AND_TAP)
    private var hasEnteredSlotDuringDrag: Boolean = false
    private var openProgress: Float = 0f

    private val slotRects = mutableListOf<RectF>()
    private val panelRect = RectF()
    private val backBadgeRect = RectF()

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val panelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val panelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.25f)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(15f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = dp(11.5f)
    }
    private val slotLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
        textSize = dp(11f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(16f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val previewPillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val previewTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B0E14")
        textSize = dp(13f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 210L
        interpolator = OvershootInterpolator(1.05f)
        addUpdateListener {
            openProgress = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        isFocusableInTouchMode = true
        openAnimator.start()
    }

    fun switchToPad(padId: Long) {
        val next = allPads.firstOrNull { it.pad.id == padId } ?: return
        padStack.addLast(currentPad)
        currentPad = next
        hoveredIndex = -1
        isPinnedOpen = true
        computeLayoutBounds()
        invalidate()
    }

    fun handleExternalDragMove(rawX: Float, rawY: Float) {
        val location = IntArray(2)
        getLocationOnScreen(location)
        val localX = rawX - location[0]
        val localY = rawY - location[1]
        updateHoveredSlot(localX, localY)
    }

    fun handleExternalDragUp(rawX: Float, rawY: Float) {
        val location = IntArray(2)
        getLocationOnScreen(location)
        val localX = rawX - location[0]
        val localY = rawY - location[1]
        updateHoveredSlot(localX, localY)

        val slot = currentSlotAt(hoveredIndex)
        when (settings.gestureMode) {
            GestureMode.HOLD_AND_RELEASE -> {
                if (slot != null) {
                    triggerSlot(slot)
                } else {
                    onDismiss()
                }
            }
            GestureMode.FLICK_AND_TAP -> {
                isPinnedOpen = true
                hoveredIndex = -1
                invalidate()
            }
            GestureMode.HYBRID -> {
                if (slot != null && hasEnteredSlotDuringDrag) {
                    triggerSlot(slot)
                } else {
                    isPinnedOpen = true
                    hoveredIndex = -1
                    invalidate()
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isPinnedOpen) return super.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (padStack.isNotEmpty() && backBadgeRect.contains(event.x, event.y)) {
                    hoveredIndex = -2
                    invalidate()
                    return true
                }
                updateHoveredSlot(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (padStack.isNotEmpty() && backBadgeRect.contains(event.x, event.y)) {
                    currentPad = padStack.removeLast()
                    hoveredIndex = -1
                    computeLayoutBounds()
                    invalidate()
                    return true
                }
                if (!panelRect.contains(event.x, event.y)) {
                    onDismiss()
                    return true
                }
                val slot = currentSlotAt(hoveredIndex)
                if (slot != null) {
                    triggerSlot(slot)
                }
                hoveredIndex = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (padStack.isNotEmpty()) {
                currentPad = padStack.removeLast()
                computeLayoutBounds()
                invalidate()
            } else {
                onDismiss()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeLayoutBounds()
    }

    private fun computeLayoutBounds() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cols = currentPad.pad.columns.coerceIn(2, 4)
        val rows = currentPad.pad.rows.coerceIn(2, 4)

        val padScale = settings.padScale.coerceIn(0.85f, 1.55f)
        val gap = dp(10f * padScale.coerceAtMost(1.3f))
        val headerHeight = dp(46f * padScale.coerceAtMost(1.25f))
        val padding = dp(16f * padScale.coerceAtMost(1.25f))

        val baseTile = if (cols >= 4) dp(68f) else dp(80f)
        val maxAvailWidth = (w - dp(36f) - padding * 2 - (cols - 1) * gap) / cols
        val maxAvailHeight = (h - dp(120f) - padding * 2 - headerHeight - (rows - 1) * gap) / rows
        val tileSize = min(baseTile * padScale, min(maxAvailWidth, maxAvailHeight)).coerceAtLeast(dp(48f))

        val panelWidth = padding * 2 + cols * tileSize + (cols - 1) * gap
        val panelHeight = padding * 2 + headerHeight + rows * tileSize + (rows - 1) * gap

        val left = when (anchorEdge) {
            ScreenEdge.LEFT -> dp(20f)
            ScreenEdge.RIGHT -> (w - panelWidth - dp(20f)).coerceAtLeast(dp(16f))
            ScreenEdge.BOTTOM -> (anchorX - panelWidth / 2f).coerceIn(dp(16f), w - panelWidth - dp(16f))
        }
        val top = when (anchorEdge) {
            ScreenEdge.BOTTOM -> (h - panelHeight - dp(36f)).coerceAtLeast(dp(48f))
            ScreenEdge.LEFT, ScreenEdge.RIGHT ->
                (anchorY - panelHeight * 0.55f).coerceIn(dp(64f), h - panelHeight - dp(40f))
        }

        panelRect.set(left, top, left + panelWidth, top + panelHeight)
        backBadgeRect.set(
            panelRect.right - dp(76f),
            panelRect.top + dp(10f),
            panelRect.right - dp(14f),
            panelRect.top + dp(38f)
        )

        slotRects.clear()
        val gridTop = panelRect.top + padding + headerHeight
        val gridLeft = panelRect.left + padding
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x = gridLeft + c * (tileSize + gap)
                val y = gridTop + r * (tileSize + gap)
                slotRects.add(RectF(x, y, x + tileSize, y + tileSize))
            }
        }
    }

    private fun updateHoveredSlot(x: Float, y: Float) {
        val hit = slotRects.indexOfFirst { it.contains(x, y) }
        if (hit != hoveredIndex) {
            hoveredIndex = hit
            if (hit >= 0) {
                hasEnteredSlotDuringDrag = true
                if (settings.hapticFeedback) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
            invalidate()
        }
    }

    private fun currentSlotAt(index: Int): PadSlotEntity? {
        if (index < 0) return null
        return currentPad.slots.firstOrNull { it.slotIndex == index }
    }

    private fun triggerSlot(slot: PadSlotEntity) {
        if (slot.actionType == SlotActionType.SUB_PAD) {
            val targetId = slot.targetValue.toLongOrNull()
            if (targetId != null) {
                switchToPad(targetId)
                return
            }
        }
        val shouldDismiss = onExecuteSlot(slot)
        if (shouldDismiss) {
            onDismiss()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (slotRects.isEmpty()) computeLayoutBounds()

        val accentColor = currentPad.pad.accentColorHex.toInt()
        val alphaMultiplier = (settings.padOpacity.coerceIn(0.6f, 1.0f) * openProgress.coerceIn(0f, 1f))

        scrimPaint.color = Color.argb((125 * openProgress.coerceIn(0f, 1f)).toInt(), 6, 9, 15)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        val pivotX = when (anchorEdge) {
            ScreenEdge.LEFT -> panelRect.left
            ScreenEdge.RIGHT -> panelRect.right
            ScreenEdge.BOTTOM -> panelRect.centerX()
        }
        val pivotY = when (anchorEdge) {
            ScreenEdge.BOTTOM -> panelRect.bottom
            else -> panelRect.centerY()
        }

        canvas.save()
        val scale = 0.84f + 0.16f * openProgress
        canvas.scale(scale, scale, pivotX, pivotY)

        // Panel body
        panelBgPaint.color = Color.argb((244 * settings.padOpacity).toInt().coerceIn(150, 252), 16, 21, 32)
        canvas.drawRoundRect(panelRect, dp(24f), dp(24f), panelBgPaint)

        panelBorderPaint.color = Color.argb(140, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        canvas.drawRoundRect(panelRect, dp(24f), dp(24f), panelBorderPaint)

        // Header
        titlePaint.alpha = (255 * alphaMultiplier.coerceIn(0f, 1f)).toInt()
        canvas.drawText(
            currentPad.pad.name,
            panelRect.left + dp(18f),
            panelRect.top + dp(28f),
            titlePaint
        )
        val hintText = if (isPinnedOpen) "Tap a tile to launch" else "Slide & release"
        canvas.drawText(
            hintText,
            panelRect.left + dp(18f),
            panelRect.top + dp(44f),
            subtitlePaint
        )

        if (padStack.isNotEmpty()) {
            tileBgPaint.color = Color.argb(90, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            canvas.drawRoundRect(backBadgeRect, dp(12f), dp(12f), tileBgPaint)
            slotLabelPaint.textSize = dp(11.5f)
            canvas.drawText(
                "Back",
                backBadgeRect.centerX(),
                backBadgeRect.centerY() + dp(4f),
                slotLabelPaint
            )
        }

        // Slots
        val slotMap = currentPad.slots.associateBy { it.slotIndex }
        slotRects.forEachIndexed { idx, rect ->
            val slot = slotMap[idx]
            val isHovered = idx == hoveredIndex && slot != null
            val drawRect = if (isHovered) {
                RectF(rect.left - dp(3f), rect.top - dp(3f), rect.right + dp(3f), rect.bottom + dp(3f))
            } else {
                rect
            }

            if (slot == null) {
                tileBgPaint.color = Color.argb(75, 34, 42, 60)
                canvas.drawRoundRect(drawRect, dp(16f), dp(16f), tileBgPaint)
                tileBorderPaint.color = Color.argb(55, 148, 163, 184)
                canvas.drawRoundRect(drawRect, dp(16f), dp(16f), tileBorderPaint)
            } else {
                val badgeColor = slot.badgeColorHex.toInt()
                tileBgPaint.color = if (isHovered) {
                    Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                } else {
                    Color.argb(185, 28, 35, 50)
                }
                canvas.drawRoundRect(drawRect, dp(16f), dp(16f), tileBgPaint)

                tileBorderPaint.color = if (isHovered) {
                    accentColor
                } else {
                    Color.argb(80, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor))
                }
                canvas.drawRoundRect(drawRect, dp(16f), dp(16f), tileBorderPaint)

                val padScale = settings.padScale.coerceIn(0.85f, 1.55f)
                val maxIcon = drawRect.width() * 0.58f
                val iconSize = (drawRect.width() * if (settings.showLabels) 0.44f else 0.54f).coerceAtMost(maxIcon)
                val iconTop = if (settings.showLabels) {
                    drawRect.top + (drawRect.height() * 0.14f)
                } else {
                    drawRect.centerY() - iconSize / 2f
                }
                val iconRect = RectF(
                    drawRect.centerX() - iconSize / 2f,
                    iconTop,
                    drawRect.centerX() + iconSize / 2f,
                    iconTop + iconSize
                )

                val bitmap: Bitmap? = if (slot.actionType == SlotActionType.APP) {
                    appsRepository.getAppBitmap(slot.targetValue)
                } else {
                    null
                }

                if (bitmap != null) {
                    canvas.drawBitmap(
                        bitmap,
                        Rect(0, 0, bitmap.width, bitmap.height),
                        iconRect,
                        bitmapPaint
                    )
                } else {
                    tileBgPaint.color = Color.argb(55, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor))
                    canvas.drawRoundRect(iconRect, dp(10f), dp(10f), tileBgPaint)
                    val glyph = when (slot.actionType) {
                        SlotActionType.SUB_PAD -> "⊞"
                        SlotActionType.URL -> "↗"
                        SlotActionType.DIAL_CONTACT -> "☎"
                        SlotActionType.SYSTEM_ACTION -> slot.label.take(1).uppercase()
                        SlotActionType.APP -> slot.label.take(1).uppercase()
                    }
                    badgeTextPaint.color = badgeColor
                    badgeTextPaint.textSize = iconSize * 0.5f
                    canvas.drawText(glyph, iconRect.centerX(), iconRect.centerY() + badgeTextPaint.textSize * 0.35f, badgeTextPaint)
                }

                if (settings.showLabels) {
                    val trimmed = if (slot.label.length > 9) slot.label.take(8) + "…" else slot.label
                    slotLabelPaint.textSize = dp(10.5f * padScale.coerceIn(0.9f, 1.22f))
                    canvas.drawText(
                        trimmed,
                        drawRect.centerX(),
                        drawRect.bottom - dp(8f),
                        slotLabelPaint
                    )
                }
            }
        }

        // Hovered floating preview pill
        val hoveredSlot = currentSlotAt(hoveredIndex)
        if (hoveredSlot != null) {
            val pillText = if (hoveredSlot.actionType == SlotActionType.SUB_PAD) {
                "Open ${hoveredSlot.label}"
            } else {
                hoveredSlot.label
            }
            val textW = previewTextPaint.measureText(pillText)
            val pillW = textW + dp(28f)
            val pillH = dp(32f)
            val pillRect = RectF(
                panelRect.centerX() - pillW / 2f,
                panelRect.top - pillH - dp(10f),
                panelRect.centerX() + pillW / 2f,
                panelRect.top - dp(10f)
            )
            previewPillPaint.color = accentColor
            canvas.drawRoundRect(pillRect, dp(16f), dp(16f), previewPillPaint)
            canvas.drawText(
                pillText,
                pillRect.centerX(),
                pillRect.centerY() + dp(4.5f),
                previewTextPaint
            )
        }

        canvas.restore()
    }
}
