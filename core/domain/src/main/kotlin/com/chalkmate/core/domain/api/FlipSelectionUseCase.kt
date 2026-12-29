package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementChanges
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import kotlin.time.Clock

/** Axis across which a lasso selection is flipped under `canvas-ops` `1.6` (`S24-07`). */
enum class FlipAxis {
    HORIZONTAL,
    VERTICAL,
}

/**
 * Pure-Kotlin helper indicating whether [selectedElements] supports flipping under
 * `canvas-ops` `1.6` (`S24-07`). A lone `Text`, `Equation`, `Image`, or `Shape` returns
 * `false` so glyphs and pixels are never mirrored backwards; multi-element selections and
 * individual `Stroke` items return `true`.
 */
fun canFlipSelection(selectedElements: List<Element>): Boolean =
    selectedElements.size > 1 || selectedElements.singleOrNull() is Element.Stroke

/**
 * Flips a lasso selection horizontally or vertically without bumping `canvas-ops` (`1.6`, `S24-07`).
 *
 * - `Element.Stroke`: mirrors every [StrokePoint] across the selection center axis, updates
 *   `bounds`, and negates `rotation` only when already non-null (keeping `Undo` invertible).
 * - Multi-element selection: reflects each element's position across the union bounding box's
 *   center axis while keeping `Text`, `Equation`, and `Image` glyphs upright and readable.
 * - Single non-stroke element: returns `emptyList()` (no-op).
 */
class FlipSelectionUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Appends `update_element` ops (grouped when `> 1`) flipping [elementIds] along [axis]. */
    suspend operator fun invoke(
        boardId: BoardId,
        pageId: PageId,
        elementIds: Set<ElementId>,
        axis: FlipAxis,
    ): List<CanvasOp.UpdateElement> {
        val changesList = if (elementIds.isEmpty()) {
            emptyList()
        } else {
            val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
            val page = requireNotNull(board.pages.find { it.id == pageId }) {
                "Page ${pageId.value} does not exist on board ${boardId.value}"
            }
            val selected = page.elements.filter { it.id in elementIds }
            if (!canFlipSelection(selected)) {
                emptyList()
            } else {
                val union = unionBounds(selected.map { it.bounds })
                val centerX = union.x + union.w / 2.0
                val centerY = union.y + union.h / 2.0
                selected.mapNotNull { element ->
                    computeFlipChanges(element, centerX, centerY, axis)?.let { element.id to it }
                }
            }
        }
        return appendFlipOps(boardId, pageId, changesList)
    }

    private suspend fun appendFlipOps(
        boardId: BoardId,
        pageId: PageId,
        changesList: List<Pair<ElementId, ElementChanges>>,
    ): List<CanvasOp.UpdateElement> {
        if (changesList.isEmpty()) return emptyList()
        val groupId = if (changesList.size > 1) idGenerator.nextGroupId() else null
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val now = clock.now()
        val ops = changesList.map { (id, changes) ->
            CanvasOp.UpdateElement(
                opId = idGenerator.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = author,
                elementId = id,
                changes = changes,
                createdAt = now,
                groupId = groupId,
            )
        }
        opLogWriter.appendAll(ops)
        return ops
    }

    private fun computeFlipChanges(
        element: Element,
        centerX: Double,
        centerY: Double,
        axis: FlipAxis,
    ): ElementChanges? {
        val nextRotation = element.rotation?.let { ElementRotation.normalizeDegrees(-it) }
        return if (element is Element.Stroke) {
            val mirrored = element.points.map { pt ->
                when (axis) {
                    FlipAxis.HORIZONTAL -> StrokePoint(
                        x = (2.0 * centerX - pt.x).coerceIn(0.0, Page.WIDTH),
                        y = pt.y,
                        p = pt.p,
                        t = pt.t,
                    )

                    FlipAxis.VERTICAL -> StrokePoint(
                        x = pt.x,
                        y = (2.0 * centerY - pt.y).coerceIn(0.0, Page.HEIGHT),
                        p = pt.p,
                        t = pt.t,
                    )
                }
            }
            val nextBounds = boundsForPoints(mirrored)
            if (mirrored == element.points && nextBounds == element.bounds && nextRotation == element.rotation) {
                null
            } else {
                ElementChanges(bounds = nextBounds, points = mirrored, rotation = nextRotation)
            }
        } else {
            val nextBounds = reflectBounds(element.bounds, centerX, centerY, axis)
            if (nextBounds == element.bounds) null else ElementChanges(bounds = nextBounds)
        }
    }

    private fun reflectBounds(bounds: Bounds, centerX: Double, centerY: Double, axis: FlipAxis): Bounds = when (axis) {
        FlipAxis.HORIZONTAL -> bounds.copy(
            x = (2.0 * centerX - (bounds.x + bounds.w)).coerceIn(0.0, (Page.WIDTH - bounds.w).coerceAtLeast(0.0)),
        )

        FlipAxis.VERTICAL -> bounds.copy(
            y = (2.0 * centerY - (bounds.y + bounds.h)).coerceIn(0.0, (Page.HEIGHT - bounds.h).coerceAtLeast(0.0)),
        )
    }

    private fun unionBounds(list: List<Bounds>): Bounds {
        val minX = list.minOf { it.x }
        val minY = list.minOf { it.y }
        val maxX = list.maxOf { it.x + it.w }
        val maxY = list.maxOf { it.y + it.h }
        return Bounds(x = minX, y = minY, w = (maxX - minX).coerceAtLeast(0.0), h = (maxY - minY).coerceAtLeast(0.0))
    }

    private fun boundsForPoints(points: List<StrokePoint>): Bounds {
        val minX = points.minOf { it.x }
        val minY = points.minOf { it.y }
        val maxX = points.maxOf { it.x }
        val maxY = points.maxOf { it.y }
        return Bounds(x = minX, y = minY, w = (maxX - minX).coerceAtLeast(0.0), h = (maxY - minY).coerceAtLeast(0.0))
    }
}
