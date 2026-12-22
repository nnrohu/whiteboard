package com.chalkmate.core.ink.internal

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerId
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.model.ViewportPoint
import kotlin.math.hypot
import kotlin.math.pow

private const val MIN_PINCH_SPAN_PX: Double = 1.0
private const val MOUSE_ZOOM_BASE: Double = 1.15
private const val WHEEL_PAN_STEP_PX: Double = 80.0

/** Decision emitted when a pointer starts or a second pointer arrives during an active touch (`S4-09`, ADR 0010). */
internal enum class MultiTouchRuleDecision {
    /** Continue single-pointer stroke/erase tracking as before. */
    KEEP_SINGLE_POINTER,

    /** Cancel the active finger stroke through the `ACTION_CANCEL` path and start two-finger zoom/pan. */
    CANCEL_STROKE_AND_PINCH,

    /** Consume and ignore the extra finger as a palm while the stylus is down. */
    IGNORE_PALM_WHILE_STYLUS_DOWN,

    /** With stylus-only on, treat a lone finger drag as page pan instead of drawing. */
    SINGLE_FINGER_PAN,
}

internal fun isStylusToolType(toolType: Int): Boolean =
    toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER

internal fun isFingerToolType(toolType: Int): Boolean = toolType == MotionEvent.TOOL_TYPE_FINGER

/** Evaluates ADR 0010 decision 4 when deciding how pointers share the page. */
internal fun evaluateMultiTouchRule(
    activeToolType: Int?,
    incomingToolType: Int,
    stylusOnly: Boolean,
    pressedFingerCount: Int,
): MultiTouchRuleDecision = when {
    activeToolType != null && isStylusToolType(activeToolType) ->
        MultiTouchRuleDecision.IGNORE_PALM_WHILE_STYLUS_DOWN

    activeToolType != null && isFingerToolType(activeToolType) && isFingerToolType(incomingToolType) ->
        MultiTouchRuleDecision.CANCEL_STROKE_AND_PINCH

    activeToolType == null && pressedFingerCount >= 2 ->
        MultiTouchRuleDecision.CANCEL_STROKE_AND_PINCH

    activeToolType == null && stylusOnly && isFingerToolType(incomingToolType) ->
        MultiTouchRuleDecision.SINGLE_FINGER_PAN

    else -> MultiTouchRuleDecision.KEEP_SINGLE_POINTER
}

/**
 * Applies one frame of two-finger pinch zoom (around the midpoint) and pan, clamped to page edges
 * and `[Viewport.MIN_ZOOM]..[Viewport.MAX_ZOOM]` (`Z2`, ADR 0010).
 */
@Suppress("LongParameterList")
internal fun applyTwoFingerGesture(
    current: Viewport,
    prevA: ViewportPoint,
    prevB: ViewportPoint,
    currA: ViewportPoint,
    currB: ViewportPoint,
    windowWidth: Double,
    windowHeight: Double,
): Viewport {
    if (windowWidth <= 0.0 || windowHeight <= 0.0) return current
    val prevMidX = (prevA.x + prevB.x) / 2.0
    val prevMidY = (prevA.y + prevB.y) / 2.0
    val currMidX = (currA.x + currB.x) / 2.0
    val currMidY = (currA.y + currB.y) / 2.0
    val panned = current.panByScreenDelta(currMidX - prevMidX, currMidY - prevMidY, windowWidth, windowHeight)
    val prevSpan = hypot(prevB.x - prevA.x, prevB.y - prevA.y)
    val currSpan = hypot(currB.x - currA.x, currB.y - currA.y)
    return if (prevSpan > MIN_PINCH_SPAN_PX && currSpan > MIN_PINCH_SPAN_PX) {
        panned.zoomAt(panned.zoom * (currSpan / prevSpan), currMidX, currMidY, windowWidth, windowHeight)
    } else {
        panned
    }
}

/** Applies one frame of single-finger pan in stylus-only mode (`Z3`, ADR 0010). */
internal fun applySingleFingerPan(
    current: Viewport,
    prev: ViewportPoint,
    curr: ViewportPoint,
    windowWidth: Double,
    windowHeight: Double,
): Viewport = if (windowWidth <= 0.0 || windowHeight <= 0.0) {
    current
} else {
    current.panByScreenDelta(curr.x - prev.x, curr.y - prev.y, windowWidth, windowHeight)
}

/**
 * Applies mouse wheel scrolling (`Z6`): `Ctrl` + wheel zooms around the pointer, `Shift` + wheel
 * pans horizontally, and plain wheel pans vertically (and horizontally when `scrollX` is present).
 */
@Suppress("LongParameterList")
internal fun applyMouseWheel(
    current: Viewport,
    scrollX: Float,
    scrollY: Float,
    pointerX: Double,
    pointerY: Double,
    ctrlPressed: Boolean,
    shiftPressed: Boolean,
    windowWidth: Double,
    windowHeight: Double,
): Viewport = when {
    windowWidth <= 0.0 || windowHeight <= 0.0 -> current

    ctrlPressed && scrollY != 0f -> {
        val factor = MOUSE_ZOOM_BASE.pow(-scrollY.toDouble())
        current.zoomAt(current.zoom * factor, pointerX, pointerY, windowWidth, windowHeight)
    }

    shiftPressed -> {
        val horizontal = if (scrollX != 0f) scrollX else scrollY
        current.panByScreenDelta(-horizontal * WHEEL_PAN_STEP_PX, 0.0, windowWidth, windowHeight)
    }

    else -> current.panByScreenDelta(
        deltaScreenX = -scrollX * WHEEL_PAN_STEP_PX,
        deltaScreenY = -scrollY * WHEEL_PAN_STEP_PX,
        windowWidth = windowWidth,
        windowHeight = windowHeight,
    )
}

internal fun pressedFingerChanges(event: PointerEvent, raw: MotionEvent?, composeIdToRawId: Map<PointerId, Int>) =
    event.changes.filter { change ->
        val rawId = composeIdToRawId[change.id] ?: -1
        val index = if (raw != null) raw.findPointerIndex(rawId) else -1
        val toolType = if (raw != null && index >= 0) raw.getToolType(index) else MotionEvent.TOOL_TYPE_UNKNOWN
        change.pressed && isFingerToolType(toolType)
    }

internal fun Offset.toViewportPoint(): ViewportPoint = ViewportPoint(x.toDouble(), y.toDouble())
