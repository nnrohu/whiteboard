package com.chalkmate.core.ink.internal

import android.os.Build
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.api.EraserHitTester
import com.chalkmate.core.ink.api.InkPageTransform
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceTool
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import androidx.ink.strokes.Stroke as InkStroke

private data class ActivePointer(val composeId: PointerId, val rawId: Int)

/**
 * Receives the strokes one eraser gesture touches. Hits are only previews until the gesture ends:
 * a normal lift reports them through [onFinished]; a gesture the system cancels reports
 * [onCancelled] and must produce no op (board-core spec, "Drawing": a cancelled gesture produces
 * no op).
 */
internal interface EraseGestureListener {
    /** Newly touched ids during the drag; the surface hides them but writes nothing yet. */
    fun onHits(ids: List<ElementId>)

    /** The gesture ended with a normal lift; [ids] are every stroke it touched, in order. */
    fun onFinished(ids: List<ElementId>)

    /** The gesture was cancelled; every hidden stroke comes back and no op is written. */
    fun onCancelled()
}

private class EraserSweepTracker(
    private val density: Float,
    private val strokesProvider: () -> List<Element.Stroke>,
    private val paletteProvider: () -> InkSurfacePalette,
    private val strokeCache: DryStrokeCache,
    private val listener: EraseGestureListener,
) {
    private val erasedInGesture: MutableSet<ElementId> = LinkedHashSet()
    private var lastPagePoint: Pair<Float, Float>? = null

    /** Ends the gesture normally and reports every touched stroke. */
    fun finish() {
        val ids = erasedInGesture.toList()
        clear()
        if (ids.isNotEmpty()) listener.onFinished(ids)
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
    }

    fun sweep(positionPx: Offset, pageSize: IntSize) {
        if (pageSize.width <= 0 || pageSize.height <= 0) return
        val transform = InkPageTransform.fromCanvasSize(
            widthPx = pageSize.width.toFloat(),
            heightPx = pageSize.height.toFloat(),
        )
        val currX = transform.toPageX(positionPx.x).toFloat()
        val currY = transform.toPageY(positionPx.y).toFloat()
        val prev = lastPagePoint
        val fromX = prev?.first ?: currX
        val fromY = prev?.second ?: currY
        lastPagePoint = currX to currY

        val currentStrokes = strokesProvider()
        if (currentStrokes.isEmpty()) return
        val activeInkMap = buildActiveInkMap(currentStrokes)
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

    private fun buildActiveInkMap(strokes: List<Element.Stroke>): Map<ElementId, InkStroke> {
        val palette = paletteProvider()
        val map = LinkedHashMap<ElementId, InkStroke>(strokes.size)
        strokes.forEach { stroke ->
            val colorArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
            map[stroke.id] = strokeCache.getOrCreate(stroke, colorArgb)
        }
        return map
    }
}

private class PointerGuardSession(
    private val toolProvider: () -> InkSurfaceTool,
    private val eraserTracker: EraserSweepTracker,
) {
    private val composeIdToRawId: MutableMap<PointerId, Int> = HashMap()
    private val rejectedComposeIds: MutableSet<PointerId> = HashSet()

    private var activePointer: ActivePointer? = null
    private var activeIsEraser: Boolean = false
    private var lockedOut: Boolean = false

    fun onInitialEvent(event: PointerEvent, pageSize: IntSize) {
        val raw = event.motionEvent
        recordNewlyDownRawIds(event, raw, composeIdToRawId)

        val anyPressed = event.changes.any { it.pressed }
        when {
            raw == null || raw.actionMasked == MotionEvent.ACTION_CANCEL -> {
                consumeAll(event)
                resetActiveGesture()
                lockedOut = anyPressed
            }

            isUpWithCancelFlag(raw) -> handleFlagCanceled(event, raw, anyPressed)

            lockedOut -> {
                consumeAll(event)
                if (!anyPressed) resetAllTracking()
            }

            else -> handleNormalEvent(event, raw, pageSize)
        }
        cleanupReleasedPointers(event)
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
        if (activePointer == null) {
            tryStartActivePointer(event, raw, pageSize)
        } else {
            advanceActivePointer(event, pageSize)
        }
        consumeExtraDownPointers(event, activePointer?.composeId, rejectedComposeIds)
    }

    private fun tryStartActivePointer(event: PointerEvent, raw: MotionEvent?, pageSize: IntSize) {
        val candidate = event.changes.firstOrNull {
            it.changedToDownIgnoreConsumed() && it.id !in rejectedComposeIds
        } ?: return
        if (!isPressAction(raw) || !isWithinBounds(candidate.position, pageSize)) {
            rejectedComposeIds += candidate.id
            candidate.consume()
            return
        }
        val rawId = composeIdToRawId[candidate.id] ?: INVALID_RAW_ID
        activePointer = ActivePointer(composeId = candidate.id, rawId = rawId)
        activeIsEraser = toolProvider() is InkSurfaceTool.Eraser
        if (activeIsEraser) {
            candidate.consume()
            eraserTracker.cancel()
            eraserTracker.sweep(candidate.position, pageSize)
        }
    }

    private fun advanceActivePointer(event: PointerEvent, pageSize: IntSize) {
        val active = activePointer ?: return
        val activeChange = event.changes.firstOrNull { it.id == active.composeId }
        if (activeChange == null || !activeChange.pressed) {
            if (activeIsEraser) {
                if (activeChange != null) {
                    activeChange.consume()
                    eraserTracker.sweep(activeChange.position, pageSize)
                    eraserTracker.finish()
                } else {
                    eraserTracker.cancel()
                }
                activeIsEraser = false
            }
            activePointer = null
        } else if (activeIsEraser) {
            activeChange.consume()
            eraserTracker.sweep(activeChange.position, pageSize)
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
        }
    }

    private fun resetAllTracking() {
        resetActiveGesture()
        lockedOut = false
        rejectedComposeIds.clear()
        composeIdToRawId.clear()
    }

    private fun resetActiveGesture() {
        activePointer = null
        activeIsEraser = false
        eraserTracker.cancel()
    }
}

private const val INVALID_RAW_ID: Int = -1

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

internal suspend fun PointerInputScope.guardInkAndEraserInput(
    toolProvider: () -> InkSurfaceTool,
    strokesProvider: () -> List<Element.Stroke>,
    paletteProvider: () -> InkSurfacePalette,
    strokeCache: DryStrokeCache,
    eraseListener: EraseGestureListener,
) {
    val eraserTracker = EraserSweepTracker(
        density = density,
        strokesProvider = strokesProvider,
        paletteProvider = paletteProvider,
        strokeCache = strokeCache,
        listener = eraseListener,
    )
    val session = PointerGuardSession(
        toolProvider = toolProvider,
        eraserTracker = eraserTracker,
    )
    awaitPointerEventScope {
        loopInitialEvents(session)
    }
}

private suspend fun AwaitPointerEventScope.loopInitialEvents(session: PointerGuardSession) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        session.onInitialEvent(event, size)
    }
}
