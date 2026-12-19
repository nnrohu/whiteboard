package com.chalkmate.core.ink.api

import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableBox
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import androidx.ink.strokes.Stroke as InkStroke

/**
 * Geometry-based whole-stroke eraser hit tester backed by Jetpack Ink's `PartitionedMesh`
 * intersection APIs (`S1-14`, spec E1).
 *
 * Scopes queries strictly to the active page ([PageId]) so strokes on other pages are never
 * matched, and rejects distant strokes via page-unit bounding boxes before building Ink meshes.
 */
object EraserHitTester {
    /**
     * Returns distinct [ElementId]s of whole strokes on [currentPageId] in [board] touched at
     * page-unit point ([x], [y]) within [tolerancePageUnits], preserving element z-order.
     */
    fun findTouchedStrokeIds(
        board: Board,
        currentPageId: PageId,
        x: Float,
        y: Float,
        tolerancePageUnits: Float,
    ): List<ElementId> = findTouchedStrokeIds(
        board = board,
        currentPageId = currentPageId,
        fromX = x,
        fromY = y,
        toX = x,
        toY = y,
        tolerancePageUnits = tolerancePageUnits,
    )

    /**
     * Returns distinct [ElementId]s of whole strokes on [currentPageId] in [board] intersected by
     * dragging an eraser with radius [tolerancePageUnits] from ([fromX], [fromY]) to ([toX], [toY]).
     */
    fun findTouchedStrokeIds(
        board: Board,
        currentPageId: PageId,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        tolerancePageUnits: Float,
    ): List<ElementId> {
        validateQuery(fromX, fromY, toX, toY, tolerancePageUnits)
        val page = board.pages.firstOrNull { it.id == currentPageId } ?: return emptyList()
        val queryMinX = minOf(fromX, toX) - tolerancePageUnits
        val queryMaxX = maxOf(fromX, toX) + tolerancePageUnits
        val queryMinY = minOf(fromY, toY) - tolerancePageUnits
        val queryMaxY = maxOf(fromY, toY) + tolerancePageUnits

        val eraserShape = buildEraserShape(fromX, fromY, toX, toY, tolerancePageUnits)
        return page.elements.mapNotNull { element ->
            if (element !is Element.Stroke) return@mapNotNull null
            if (!overlapsBounds(element, queryMinX, queryMinY, queryMaxX, queryMaxY, tolerancePageUnits)) {
                return@mapNotNull null
            }
            val inkStroke = InkStrokeMapper.toInkStroke(element)
            if (intersects(inkStroke, eraserShape, fromX, fromY)) element.id else null
        }
    }

    /**
     * Fast-path overload for [inkStrokes] already built for rendering on the active page.
     */
    fun findTouchedStrokeIds(
        inkStrokes: Map<ElementId, InkStroke>,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        tolerancePageUnits: Float,
    ): List<ElementId> {
        validateQuery(fromX, fromY, toX, toY, tolerancePageUnits)
        val eraserShape = buildEraserShape(fromX, fromY, toX, toY, tolerancePageUnits)
        return inkStrokes.mapNotNull { (id, inkStroke) ->
            if (intersects(inkStroke, eraserShape, fromX, fromY)) id else null
        }
    }

    private fun overlapsBounds(
        stroke: Element.Stroke,
        queryMinX: Float,
        queryMinY: Float,
        queryMaxX: Float,
        queryMaxY: Float,
        tolerancePageUnits: Float,
    ): Boolean {
        val margin = tolerancePageUnits.toDouble() + stroke.brush.size
        val b = stroke.bounds
        return b.x + b.w + margin >= queryMinX &&
            b.x - margin <= queryMaxX &&
            b.y + b.h + margin >= queryMinY &&
            b.y - margin <= queryMaxY
    }

    private sealed interface EraserShape {
        data object ExactPoint : EraserShape

        data class ExactSegment(val segment: MutableSegment) : EraserShape

        data class TapBox(val box: MutableBox) : EraserShape

        data class SweepParallelogram(val parallelogram: MutableParallelogram) : EraserShape
    }

    private fun buildEraserShape(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        tolerancePageUnits: Float,
    ): EraserShape {
        val isTap = fromX == toX && fromY == toY
        return when {
            isTap && tolerancePageUnits == 0f -> EraserShape.ExactPoint

            isTap -> EraserShape.TapBox(
                MutableBox().populateFromCenterAndDimensions(
                    center = MutableVec(fromX, fromY),
                    width = 2f * tolerancePageUnits,
                    height = 2f * tolerancePageUnits,
                ),
            )

            tolerancePageUnits == 0f -> EraserShape.ExactSegment(
                MutableSegment(MutableVec(fromX, fromY), MutableVec(toX, toY)),
            )

            else -> EraserShape.SweepParallelogram(
                MutableParallelogram().populateFromSegmentAndPadding(
                    segment = MutableSegment(MutableVec(fromX, fromY), MutableVec(toX, toY)),
                    padding = tolerancePageUnits,
                ),
            )
        }
    }

    private fun intersects(inkStroke: InkStroke, shape: EraserShape, tapX: Float, tapY: Float): Boolean = when (shape) {
        EraserShape.ExactPoint -> inkStroke.shape.intersects(tapX, tapY, AffineTransform.IDENTITY)

        is EraserShape.ExactSegment -> inkStroke.shape.intersects(shape.segment, AffineTransform.IDENTITY)

        is EraserShape.TapBox -> inkStroke.shape.intersects(shape.box, AffineTransform.IDENTITY)

        is EraserShape.SweepParallelogram ->
            inkStroke.shape.intersects(shape.parallelogram, AffineTransform.IDENTITY)
    }

    private fun validateQuery(fromX: Float, fromY: Float, toX: Float, toY: Float, tolerancePageUnits: Float) {
        require(fromX.isFinite() && fromY.isFinite() && toX.isFinite() && toY.isFinite()) {
            "Eraser coordinates must be finite: ($fromX, $fromY) -> ($toX, $toY)"
        }
        require(tolerancePageUnits.isFinite() && tolerancePageUnits >= 0f) {
            "tolerancePageUnits must be finite and >= 0, got $tolerancePageUnits"
        }
    }
}
