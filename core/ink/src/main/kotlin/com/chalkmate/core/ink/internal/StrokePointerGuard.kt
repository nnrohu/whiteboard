package com.chalkmate.core.ink.internal

import android.os.Build
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.api.EraserHitTester
import com.chalkmate.core.ink.api.InkPageTransform
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceTool
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.model.ViewportPoint
import androidx.ink.strokes.Stroke as InkStroke

private data class ActivePointer(val composeId: PointerId, val rawId: Int, val toolType: Int)

internal interface ViewportGestureCallbacks {
    fun onViewportUpdate(viewport: Viewport)

    fun onGestureEnd()
}

private val NoOpViewportGestureCallbacks = object : ViewportGestureCallbacks {
    override fun onViewportUpdate(viewport: Viewport) = Unit

    override fun onGestureEnd() = Unit
}

internal data class EraseSnapshot(
    val pageId: PageId,
    val epoch: Int,
    val strokes: List<Element.Stroke>,
    val palette: InkSurfacePalette,
)

/**
 * Receives the strokes one eraser gesture touches. Hits are only previews until the gesture ends:
 * a normal lift reports them through [onFinished]; a gesture the system cancels reports
 * [onCancelled] and must produce no op (board-core spec, "Drawing": a cancelled gesture produces
 * no op).
 */
internal interface EraseGestureListener {
    /** Newly touched ids during the drag; the surface hides them but writes nothing yet. */
    fun onHits(ids: List<ElementId>)

    /** The gesture ended with a normal lift; [ids] are every stroke touched on [pageId], in order. */
    fun onFinished(pageId: PageId, ids: List<ElementId>)

    /** The gesture was cancelled; every hidden stroke comes back and no op is written. */
    fun onCancelled()
}

private class EraserSweepTracker(
    private val density: Float,
    private val viewportProvider: () -> Viewport,
    private val eraseSnapshotProvider: () -> EraseSnapshot,
    private val strokeCache: DryStrokeCache,
    private val listener: EraseGestureListener,
) {
    private val erasedInGesture: MutableSet<ElementId> = LinkedHashSet()
    private var lastPagePoint: Pair<Float, Float>? = null
    private var activeSession: Pair<PageId, Int>? = null

    /** Begins an eraser gesture on the current page and sweeps the initial touch point. */
    fun startAndSweep(positionPx: Offset, pageSize: IntSize) {
        cancel()
        val snapshot = eraseSnapshotProvider()
        activeSession = snapshot.pageId to snapshot.epoch
        sweepWithSnapshot(snapshot, positionPx, pageSize)
    }

    /** Sweeps while dragging; cancels and returns false if the page changed mid-gesture. */
    fun sweep(positionPx: Offset, pageSize: IntSize): Boolean {
        val session = activeSession
        val snapshot = eraseSnapshotProvider()
        val samePage = session != null && snapshot.pageId == session.first && snapshot.epoch == session.second
        if (samePage) {
            sweepWithSnapshot(snapshot, positionPx, pageSize)
        } else {
            cancel()
        }
        return samePage
    }

    /** Ends the gesture normally and reports touched strokes if still on the same page. */
    fun finish(positionPx: Offset, pageSize: IntSize) {
        val session = activeSession ?: return
        val snapshot = eraseSnapshotProvider()
        if (snapshot.pageId != session.first || snapshot.epoch != session.second) {
            cancel()
            return
        }
        sweepWithSnapshot(snapshot, positionPx, pageSize)
        val ids = erasedInGesture.toList()
        clear()
        if (ids.isNotEmpty()) listener.onFinished(session.first, ids)
    }

    /** Ends the gesture without an op; hidden strokes are restored. */
    fun cancel() {
        val hadHits = erasedInGesture.isNotEmpty()
        clear()
        if (hadHits) listener.onCancelled()
    }

    private fun clear() {
        erasedInGesture.clear()
        lastPagePoint = null
        activeSession = null
    }

    private fun sweepWithSnapshot(snapshot: EraseSnapshot, positionPx: Offset, pageSize: IntSize) {
        if (pageSize.width <= 0 || pageSize.height <= 0) return
        val transform = InkPageTransform.fromViewport(
            viewport = viewportProvider(),
            widthPx = pageSize.width.toFloat(),
            heightPx = pageSize.height.toFloat(),
        )
        val currX = transform.toPageX(positionPx.x).toFloat()
        val currY = transform.toPageY(positionPx.y).toFloat()
        val prev = lastPagePoint
        val fromX = prev?.first ?: currX
        val fromY = prev?.second ?: currY
        lastPagePoint = currX to currY

        if (snapshot.strokes.isEmpty()) return
        val activeInkMap = buildActiveInkMap(snapshot.strokes, snapshot.palette)
        val tolerance = transform.dpToPageUnits(density = density)
        val hits = EraserHitTester.findTouchedStrokeIds(
            inkStrokes = activeInkMap,
            fromX = fromX,
            fromY = fromY,
            toX = currX,
            toY = currY,
            tolerancePageUnits = tolerance,
        )
        val newlyHit = hits.filter { it !in erasedInGesture }
        if (newlyHit.isNotEmpty()) {
            erasedInGesture.addAll(newlyHit)
            listener.onHits(newlyHit)
        }
    }

    private fun buildActiveInkMap(
        strokes: List<Element.Stroke>,
        palette: InkSurfacePalette,
    ): Map<ElementId, InkStroke> {
        val map = LinkedHashMap<ElementId, InkStroke>(strokes.size)
        strokes.forEach { stroke ->
            val colorArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
            map[stroke.id] = strokeCache.getOrCreate(stroke, colorArgb)
        }
        return map
    }
}

@Suppress("LongParameterList", "TooManyFunctions")
private class PointerGuardSession(
    private val toolProvider: () -> InkSurfaceTool,
    private val stylusOnlyProvider: () -> Boolean,
    private val inputEnabledProvider: () -> Boolean,
    private val viewportProvider: () -> Viewport,
    private val gestureCallbacks: ViewportGestureCallbacks,
    private val onFingerIgnored: () -> Unit,
    private val eraserTracker: EraserSweepTracker,
    private val lassoEnabledProvider: () -> Boolean,
    private val lassoTracker: LassoGestureTracker?,
) {
    private val composeIdToRawId: MutableMap<PointerId, Int> = HashMap()
    private val rejectedComposeIds: MutableSet<PointerId> = HashSet()

    private var activePointer: ActivePointer? = null
    private var activeIsEraser: Boolean = false
    private var activeIsLasso: Boolean = false
    private var lockedOut: Boolean = false
    private var pinchIds: Pair<PointerId, PointerId>? = null
    private var pinchPrevPoints: Pair<ViewportPoint, ViewportPoint>? = null
    private var panPointerId: PointerId? = null
    private var panPrevPoint: ViewportPoint? = null
    private var activeGestureViewport: Viewport? = null

    fun onInitialEvent(event: PointerEvent, pageSize: IntSize) {
        if (event.type == PointerEventType.Scroll) {
            handleScrollEvent(event, pageSize)
            return
        }
        val raw = event.motionEvent
        recordNewlyDownRawIds(event, raw, composeIdToRawId)

        val anyPressed = event.changes.any { it.pressed }
        when {
            raw == null -> {
                consumeAll(event)
                resetActiveGesture()
                endViewportGestureIfActive()
            }

            !inputEnabledProvider() || raw.actionMasked == MotionEvent.ACTION_CANCEL -> {
                consumeAll(event)
                resetActiveGesture()
                endViewportGestureIfActive()
                lockedOut = anyPressed
            }

            isUpWithCancelFlag(raw) -> handleFlagCanceled(event, raw, anyPressed)

            pinchIds != null -> handlePinchEvent(event, pageSize, anyPressed)

            lockedOut -> {
                consumeAll(event)
                if (!anyPressed) resetAllTracking()
            }

            else -> handleNormalEvent(event, raw, pageSize)
        }
        if (raw != null) cleanupReleasedPointers(event)
    }

    private fun handleScrollEvent(event: PointerEvent, pageSize: IntSize) {
        if (!inputEnabledProvider()) return
        val change = event.changes.firstOrNull { it.scrollDelta != Offset.Zero } ?: return
        val next = applyMouseWheel(
            current = viewportProvider(),
            scrollX = change.scrollDelta.x,
            scrollY = change.scrollDelta.y,
            pointerX = change.position.x.toDouble(),
            pointerY = change.position.y.toDouble(),
            ctrlPressed = event.keyboardModifiers.isCtrlPressed,
            shiftPressed = event.keyboardModifiers.isShiftPressed,
            windowWidth = pageSize.width.toDouble(),
            windowHeight = pageSize.height.toDouble(),
        )
        gestureCallbacks.onViewportUpdate(next)
        gestureCallbacks.onGestureEnd()
        change.consume()
    }

    private fun handleFlagCanceled(event: PointerEvent, raw: MotionEvent, anyPressed: Boolean) {
        val canceledRawId = raw.getPointerId(raw.actionIndex)
        val active = activePointer
        if (active != null && active.rawId == canceledRawId) {
            consumeAll(event)
            resetActiveGesture()
            lockedOut = anyPressed
        } else {
            // Order A: secondary/non-active pointer canceled while active stroke keeps drawing.
            event.changes.forEach { change ->
                val isCanceledPointer = composeIdToRawId[change.id] == canceledRawId
                if (isCanceledPointer || change.id in rejectedComposeIds) {
                    change.consume()
                }
            }
        }
    }

    private fun handleNormalEvent(event: PointerEvent, raw: MotionEvent?, pageSize: IntSize) {
        event.changes.forEach { change ->
            if (change.id in rejectedComposeIds) {
                change.consume()
            }
        }
        val pressedFingers = pressedFingerChanges(event, raw, composeIdToRawId)
        val shouldStartPinch = shouldEnterPinch(pressedFingers, raw)
        if (shouldStartPinch) {
            enterPinch(event, pressedFingers, pageSize)
            return
        }
        if (panPointerId != null) {
            handleSingleFingerPanEvent(event, raw, pageSize)
            return
        }
        if (activePointer == null) {
            tryStartActivePointer(event, raw, pageSize)
        } else {
            advanceActivePointer(event, pageSize)
        }
        consumeExtraDownPointers(event, activePointer?.composeId, rejectedComposeIds)
    }

    private fun shouldEnterPinch(
        pressedFingers: List<androidx.compose.ui.input.pointer.PointerInputChange>,
        raw: MotionEvent?,
    ): Boolean {
        val active = activePointer
        val pressedCount = pressedFingers.size
        val hasStylus = raw != null && (0 until raw.pointerCount).any { isStylusToolType(raw.getToolType(it)) }
        val decision = if (hasStylus && active != null && isStylusToolType(active.toolType)) {
            MultiTouchRuleDecision.IGNORE_PALM_WHILE_STYLUS_DOWN
        } else {
            evaluateMultiTouchRule(
                activeToolType = active?.toolType,
                incomingToolType = if (pressedCount >= 2) {
                    MotionEvent.TOOL_TYPE_FINGER
                } else {
                    MotionEvent.TOOL_TYPE_UNKNOWN
                },
                stylusOnly = stylusOnlyProvider(),
                pressedFingerCount = pressedCount,
            )
        }
        return pressedCount >= 2 && decision == MultiTouchRuleDecision.CANCEL_STROKE_AND_PINCH
    }

    private fun enterPinch(
        event: PointerEvent,
        pressedFingers: List<androidx.compose.ui.input.pointer.PointerInputChange>,
        pageSize: IntSize,
    ) {
        // Cancel any active finger stroke through the same consumeAll/ACTION_CANCEL path.
        consumeAll(event)
        resetActiveGesture()
        panPointerId = null
        panPrevPoint = null
        val first = pressedFingers[0]
        val second = pressedFingers[1]
        pinchIds = first.id to second.id
        pinchPrevPoints = first.position.toViewportPoint() to second.position.toViewportPoint()
        rejectedComposeIds += event.changes.filter { it.pressed }.map { it.id }
        val startViewport = activeGestureViewport ?: viewportProvider()
        activeGestureViewport = startViewport
        if (pageSize.width > 0 && pageSize.height > 0) {
            gestureCallbacks.onViewportUpdate(startViewport)
        }
    }

    private fun handlePinchEvent(event: PointerEvent, pageSize: IntSize, anyPressed: Boolean) {
        consumeAll(event)
        val ids = pinchIds ?: return
        val prev = pinchPrevPoints
        val first = event.changes.firstOrNull { it.id == ids.first && it.pressed }
        val second = event.changes.firstOrNull { it.id == ids.second && it.pressed }
        if (first == null || second == null) {
            pinchIds = null
            pinchPrevPoints = null
            activeGestureViewport = null
            gestureCallbacks.onGestureEnd()
            lockedOut = anyPressed
            return
        }
        val currA = first.position.toViewportPoint()
        val currB = second.position.toViewportPoint()
        if (prev != null) {
            val base = activeGestureViewport ?: viewportProvider()
            val next = applyTwoFingerGesture(
                current = base,
                prevA = prev.first,
                prevB = prev.second,
                currA = currA,
                currB = currB,
                windowWidth = pageSize.width.toDouble(),
                windowHeight = pageSize.height.toDouble(),
            )
            activeGestureViewport = next
            gestureCallbacks.onViewportUpdate(next)
        }
        pinchPrevPoints = currA to currB
    }

    private fun handleSingleFingerPanEvent(event: PointerEvent, raw: MotionEvent?, pageSize: IntSize) {
        val stylusCandidate = event.changes.firstOrNull { change ->
            change.changedToDownIgnoreConsumed() &&
                isStylusToolType(toolTypeFor(raw, composeIdToRawId[change.id] ?: INVALID_RAW_ID))
        }
        val panId = panPointerId
        val panChange = if (panId != null) event.changes.firstOrNull { it.id == panId } else null
        when {
            stylusCandidate != null -> {
                if (panId != null) rejectedComposeIds += panId
                clearPanState()
                tryStartActivePointer(event, raw, pageSize)
            }

            panId == null -> Unit

            panChange == null || !panChange.pressed -> {
                panChange?.consume()
                clearPanState()
            }

            else -> {
                panChange.consume()
                val curr = panChange.position.toViewportPoint()
                val prev = panPrevPoint
                if (prev != null) {
                    val base = activeGestureViewport ?: viewportProvider()
                    val next = applySingleFingerPan(
                        base,
                        prev,
                        curr,
                        pageSize.width.toDouble(),
                        pageSize.height.toDouble(),
                    )
                    activeGestureViewport = next
                    gestureCallbacks.onViewportUpdate(next)
                }
                panPrevPoint = curr
            }
        }
    }

    private fun clearPanState() {
        panPointerId = null
        panPrevPoint = null
        activeGestureViewport = null
        gestureCallbacks.onGestureEnd()
    }

    private fun tryStartActivePointer(event: PointerEvent, raw: MotionEvent?, pageSize: IntSize) {
        val candidate = event.changes.firstOrNull {
            it.changedToDownIgnoreConsumed() && it.id !in rejectedComposeIds
        } ?: return
        val rawId = composeIdToRawId[candidate.id] ?: INVALID_RAW_ID
        val toolType = toolTypeFor(raw, rawId)
        val inBounds = isPressAction(raw) && isWithinBounds(candidate.position, pageSize)
        val allowed = inBounds &&
            decidePointerStart(stylusOnlyProvider(), toolType) == PointerStartDecision.ALLOW
        val stylusOnlyFinger = stylusOnlyProvider() && isFingerToolType(toolType)
        if (!allowed && inBounds && stylusOnlyFinger) {
            candidate.consume()
            panPointerId = candidate.id
            panPrevPoint = candidate.position.toViewportPoint()
            val startViewport = viewportProvider()
            activeGestureViewport = startViewport
            if (startViewport.isFit) onFingerIgnored()
            gestureCallbacks.onViewportUpdate(startViewport)
        } else if (!allowed) {
            rejectedComposeIds += candidate.id
            candidate.consume()
            if (inBounds) onFingerIgnored()
        } else {
            activateAllowedPointer(candidate, rawId, toolType, pageSize)
        }
    }

    private fun activateAllowedPointer(
        candidate: androidx.compose.ui.input.pointer.PointerInputChange,
        rawId: Int,
        toolType: Int,
        pageSize: IntSize,
    ) {
        activePointer = ActivePointer(composeId = candidate.id, rawId = rawId, toolType = toolType)
        activeIsLasso = lassoEnabledProvider() && lassoTracker != null
        activeIsEraser = !activeIsLasso && toolProvider() is InkSurfaceTool.Eraser
        when {
            activeIsLasso -> {
                candidate.consume()
                lassoTracker?.start(candidate.position, pageSize)
            }

            activeIsEraser -> {
                candidate.consume()
                eraserTracker.startAndSweep(candidate.position, pageSize)
            }
        }
    }

    private fun advanceActivePointer(event: PointerEvent, pageSize: IntSize) {
        val active = activePointer ?: return
        val activeChange = event.changes.firstOrNull { it.id == active.composeId }
        if (activeChange == null || !activeChange.pressed) {
            if (activeIsLasso) {
                if (activeChange != null) {
                    activeChange.consume()
                    lassoTracker?.finish(activeChange.position, pageSize)
                } else {
                    lassoTracker?.cancel()
                }
                activeIsLasso = false
            } else if (activeIsEraser) {
                if (activeChange != null) {
                    activeChange.consume()
                    eraserTracker.finish(activeChange.position, pageSize)
                } else {
                    eraserTracker.cancel()
                }
                activeIsEraser = false
            }
            activePointer = null
        } else if (activeIsLasso) {
            activeChange.consume()
            if (lassoTracker?.move(activeChange.position, pageSize) != true) {
                activeIsLasso = false
            }
        } else if (activeIsEraser) {
            activeChange.consume()
            if (!eraserTracker.sweep(activeChange.position, pageSize)) {
                activeIsEraser = false
            }
        }
    }

    private fun cleanupReleasedPointers(event: PointerEvent) {
        val stillPressed = HashSet<PointerId>(event.changes.size)
        event.changes.forEach { change ->
            if (change.pressed) {
                stillPressed += change.id
            }
        }
        rejectedComposeIds.retainAll(stillPressed)
        composeIdToRawId.keys.retainAll(stillPressed)
        if (stillPressed.isEmpty()) {
            lockedOut = false
            resetActiveGesture()
            endViewportGestureIfActive()
        }
    }

    private fun resetAllTracking() {
        resetActiveGesture()
        endViewportGestureIfActive()
        lockedOut = false
        rejectedComposeIds.clear()
        composeIdToRawId.clear()
    }

    private fun endViewportGestureIfActive() {
        if (pinchIds != null || panPointerId != null) {
            pinchIds = null
            pinchPrevPoints = null
            panPointerId = null
            panPrevPoint = null
            activeGestureViewport = null
            gestureCallbacks.onGestureEnd()
        }
    }

    private fun resetActiveGesture() {
        activePointer = null
        activeIsEraser = false
        activeIsLasso = false
        eraserTracker.cancel()
        lassoTracker?.cancel()
    }
}

private const val INVALID_RAW_ID: Int = -1

internal enum class PointerStartDecision {
    ALLOW,
    REJECT_NON_STYLUS,
}

/**
 * Only stylus tip, stylus eraser end, and mouse may start wet ink or erase in stylus-only mode.
 * Fingers and unknown tool types are rejected (`SO2`, `SO3`).
 */
internal fun isAllowedInStylusOnlyMode(toolType: Int): Boolean = toolType == MotionEvent.TOOL_TYPE_STYLUS ||
    toolType == MotionEvent.TOOL_TYPE_ERASER ||
    toolType == MotionEvent.TOOL_TYPE_MOUSE

internal fun decidePointerStart(stylusOnly: Boolean, toolType: Int): PointerStartDecision =
    if (stylusOnly && !isAllowedInStylusOnlyMode(toolType)) {
        PointerStartDecision.REJECT_NON_STYLUS
    } else {
        PointerStartDecision.ALLOW
    }

private fun toolTypeFor(raw: MotionEvent?, rawId: Int): Int {
    if (raw == null) return MotionEvent.TOOL_TYPE_UNKNOWN
    val index = raw.findPointerIndex(rawId)
    return if (index >= 0) raw.getToolType(index) else MotionEvent.TOOL_TYPE_UNKNOWN
}

private fun isPressAction(raw: MotionEvent?): Boolean {
    val action = raw?.actionMasked ?: return false
    return action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN
}

private fun recordNewlyDownRawIds(
    event: PointerEvent,
    raw: MotionEvent?,
    composeIdToRawId: MutableMap<PointerId, Int>,
) {
    if (!isPressAction(raw) || raw == null) return
    val rawDownId = raw.getPointerId(raw.actionIndex)
    event.changes.forEach { change ->
        if (change.changedToDownIgnoreConsumed()) {
            composeIdToRawId[change.id] = rawDownId
        }
    }
}

private fun consumeExtraDownPointers(
    event: PointerEvent,
    activeComposeId: PointerId?,
    rejectedComposeIds: MutableSet<PointerId>,
) {
    event.changes.forEach { change ->
        if (change.changedToDownIgnoreConsumed() && change.id != activeComposeId) {
            rejectedComposeIds += change.id
            change.consume()
        }
    }
}

private fun consumeAll(event: PointerEvent) {
    event.changes.forEach { it.consume() }
}

private fun isWithinBounds(position: Offset, size: IntSize): Boolean = size.width > 0 &&
    size.height > 0 &&
    position.x in 0f..size.width.toFloat() &&
    position.y in 0f..size.height.toFloat()

private fun isUpWithCancelFlag(raw: MotionEvent): Boolean {
    val action = raw.actionMasked
    val isUpAction = action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_UP
    return isUpAction &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        (raw.flags and MotionEvent.FLAG_CANCELED) != 0
}

@Suppress("LongParameterList")
internal suspend fun PointerInputScope.guardInkAndEraserInput(
    toolProvider: () -> InkSurfaceTool,
    stylusOnlyProvider: () -> Boolean,
    onFingerIgnored: () -> Unit,
    eraseSnapshotProvider: () -> EraseSnapshot,
    strokeCache: DryStrokeCache,
    eraseListener: EraseGestureListener,
    inputEnabledProvider: () -> Boolean = { true },
    viewportProvider: () -> Viewport = { Viewport.FIT },
    gestureCallbacks: ViewportGestureCallbacks = NoOpViewportGestureCallbacks,
    lassoEnabledProvider: () -> Boolean = { false },
    lassoSnapshotProvider: (() -> LassoGestureSnapshot)? = null,
    lassoCallbacks: LassoGestureCallbacks? = null,
) {
    val eraserTracker = EraserSweepTracker(
        density = density,
        viewportProvider = viewportProvider,
        eraseSnapshotProvider = eraseSnapshotProvider,
        strokeCache = strokeCache,
        listener = eraseListener,
    )
    val lassoTracker = if (lassoSnapshotProvider != null && lassoCallbacks != null) {
        LassoGestureTracker(
            touchSlopProvider = { viewConfiguration.touchSlop },
            viewportProvider = viewportProvider,
            snapshotProvider = lassoSnapshotProvider,
            callbacks = lassoCallbacks,
        )
    } else {
        null
    }
    val session = PointerGuardSession(
        toolProvider = toolProvider,
        stylusOnlyProvider = stylusOnlyProvider,
        inputEnabledProvider = inputEnabledProvider,
        viewportProvider = viewportProvider,
        gestureCallbacks = gestureCallbacks,
        onFingerIgnored = onFingerIgnored,
        eraserTracker = eraserTracker,
        lassoEnabledProvider = lassoEnabledProvider,
        lassoTracker = lassoTracker,
    )
    awaitPointerEventScope {
        try {
            loopInitialEvents(session)
        } finally {
            eraserTracker.cancel()
            lassoTracker?.cancel()
        }
    }
}

private suspend fun AwaitPointerEventScope.loopInitialEvents(session: PointerGuardSession) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        session.onInitialEvent(event, size)
    }
}
