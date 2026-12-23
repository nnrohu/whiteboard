package com.chalkmate.core.ink.internal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageDelta
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.StrokeTransform
import com.chalkmate.core.model.Viewport
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LassoGestureSupportTest {
    private val pageSize = IntSize(800, 450) // 2.0 page units per pixel
    private val penBrush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default"))

    private fun stroke(id: String, vararg coords: Pair<Double, Double>): Element.Stroke {
        val pts = coords.mapIndexed { i, (x, y) -> StrokePoint(x, y, 0.5, i * 8L) }
        return Element.Stroke(ElementId(id), StrokeSplitter.computeBounds(pts), penBrush, pts)
    }

    private fun tracker(
        state: LassoOverlayState,
        strokes: List<Element.Stroke>,
        selectedIds: () -> List<ElementId>,
        onSelect: (List<ElementId>) -> Unit = {},
        onMove: (List<ElementId>, Double, Double) -> Unit = { _, _, _ -> },
    ): LassoGestureTracker = LassoGestureTracker(
        touchSlopProvider = { 8f },
        viewportProvider = { Viewport.FIT },
        snapshotProvider = {
            val ids = selectedIds()
            val selected = resolveSelectedElements(strokes, ids)
            LassoGestureSnapshot(strokes, ids, StrokeTransform.combinedBounds(selected), state)
        },
        callbacks = object : LassoGestureCallbacks {
            override fun onSelectionChanged(ids: List<ElementId>) = onSelect(ids)

            override fun onMoveSelectionCommit(elementIds: List<ElementId>, dx: Double, dy: Double) =
                onMove(elementIds, dx, dy)
        },
    )

    @Test
    fun `selection hit box includes padding for flat strokes and clamps lasso points`() {
        val flatBounds = Bounds(x = 200.0, y = 400.0, w = 300.0, h = 0.0)
        assertTrue(isPointInsideSelectionBox(flatBounds, pageX = 350.0, pageY = 400.0))
        assertTrue(isPointInsideSelectionBox(flatBounds, pageX = 188.0, pageY = 412.0))
        assertFalse(isPointInsideSelectionBox(flatBounds, pageX = 187.0, pageY = 400.0))
        assertEquals(StrokePoint(0.0, Page.HEIGHT, null, 0L), clampLassoPoint(-40.0, Page.HEIGHT + 90.0))
        assertFalse(shouldCommitDragDelta(PageDelta(0.2, 0.3)))
        assertTrue(shouldCommitDragDelta(PageDelta(0.6, 0.0)))
    }

    @Test
    fun `lasso loop selects enclosed stroke and drag clamps delta to page bounds`() {
        val target = stroke("e_1", 200.0 to 200.0, 400.0 to 240.0)
        var selected = emptyList<ElementId>()
        val commits = mutableListOf<Triple<List<ElementId>, Double, Double>>()
        val state = LassoOverlayState()
        val gesture = tracker(
            state = state,
            strokes = listOf(target),
            selectedIds = { selected },
            onSelect = { selected = it },
            onMove = { ids, dx, dy -> commits += Triple(ids, dx, dy) },
        )

        gesture.start(Offset(80f, 80f), pageSize)
        gesture.move(Offset(240f, 80f), pageSize)
        gesture.move(Offset(240f, 160f), pageSize)
        gesture.move(Offset(80f, 160f), pageSize)
        gesture.finish(Offset(80f, 90f), pageSize)

        assertEquals(listOf(target.id), selected)
        assertTrue(state.polygon.value.isEmpty())

        // Drag inside selection far beyond right and bottom edges.
        gesture.start(Offset(150f, 110f), pageSize)
        gesture.move(Offset(790f, 440f), pageSize)
        assertTrue(state.isDraggingSelection.value)
        assertEquals(Page.WIDTH - (target.bounds.x + target.bounds.w), state.dragDx.doubleValue)
        assertEquals(Page.HEIGHT - (target.bounds.y + target.bounds.h), state.dragDy.doubleValue)
        assertTrue(commits.isEmpty())

        gesture.finish(Offset(790f, 440f), pageSize)
        assertFalse(state.isDraggingSelection.value)
        assertEquals(1, commits.size)
        val (ids, dx, dy) = commits.single()
        assertEquals(listOf(target.id), ids)
        assertEquals(1200.0, dx)
        assertEquals(660.0, dy)
    }

    @Test
    fun `tap outside clears selection and cancel resets active drag without commit`() {
        val target = stroke("e_1", 200.0 to 200.0, 400.0 to 240.0)
        var selected = listOf(target.id)
        var commits = 0
        val state = LassoOverlayState()
        val gesture = tracker(
            state = state,
            strokes = listOf(target),
            selectedIds = { selected },
            onSelect = { selected = it },
            onMove = { _, _, _ -> commits++ },
        )

        // Drag then cancel: zero commit, state reset.
        gesture.start(Offset(150f, 110f), pageSize)
        gesture.move(Offset(250f, 160f), pageSize)
        gesture.cancel()
        assertFalse(state.isDraggingSelection.value)
        assertEquals(0.0, state.dragDx.doubleValue)
        assertEquals(0, commits)

        // Tap outside selection clears it.
        gesture.start(Offset(20f, 20f), pageSize)
        gesture.finish(Offset(22f, 22f), pageSize)
        assertTrue(selected.isEmpty())
    }
}
