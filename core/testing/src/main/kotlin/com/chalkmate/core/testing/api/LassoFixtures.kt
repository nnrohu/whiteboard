package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.LassoHitTest
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageDelta
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeTransform
import com.chalkmate.core.model.SystemReason
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 6 fixture logs for lasso selection (`LS1`–`LS4`): a multi-stroke page with
 * polygon points selecting 2 of 3 strokes, plus grouped (`1.1`) move, duplicate, and delete logs
 * (`S6-04`).
 */
object LassoFixtures {
    val BOARD_ID: BoardId = BoardId("b_lassoFix01")
    val PAGE_ID: PageId = PageId("p_lassoFix01")
    val MOVE_DELTA: PageDelta = PageDelta(dx = 120.0, dy = 80.0)
    private val BASE_TIME: Instant = Instant.parse("2026-12-23T10:05:00Z")
    private val DEFAULT_BRUSH = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken("ink.default"))
    private val POLYGON = listOf(
        StrokePoint(60.0, 80.0, 0.5, 0L),
        StrokePoint(320.0, 80.0, 0.5, 16L),
        StrokePoint(320.0, 280.0, 0.5, 32L),
        StrokePoint(60.0, 280.0, 0.5, 48L),
    )
    private val BASE_STROKE_PATHS = listOf(
        listOf(StrokePoint(100.0, 120.0, 0.5, 0L), StrokePoint(260.0, 180.0, 0.6, 16L)),
        listOf(StrokePoint(140.0, 210.0, 0.5, 0L), StrokePoint(380.0, 240.0, 0.6, 16L)),
        listOf(StrokePoint(900.0, 600.0, 0.5, 0L), StrokePoint(1100.0, 660.0, 0.6, 16L)),
    )

    /** Closed lasso polygon selecting the first two strokes (one enclosed, one crossing an edge). */
    fun lassoPolygon(): List<StrokePoint> = POLYGON

    /** Creates [PAGE_ID] with three strokes: two hit by [lassoPolygon] and one outside it. */
    fun multiStrokePageOps(): List<CanvasOp> = buildBaseScene().ops

    /** [multiStrokePageOps] followed by a grouped `update_element` (`1.1`) moving selected strokes. */
    fun translatedGroupOps(): List<CanvasOp> = buildBaseScene().run {
        val (groupId, at) = ids.nextGroupId() to clock.advance()
        val delta = StrokeTransform.clampDelta(boundsOfSelected(), MOVE_DELTA.dx, MOVE_DELTA.dy)
        ops + selected.map { s ->
            val changes = StrokeTransform.translateChanges(s, delta.dx, delta.dy)
            CanvasOp.UpdateElement(ids.nextOpId(), BOARD_ID, PAGE_ID, teacher, s.id, changes, at, groupId = groupId)
        }
    }

    /** [multiStrokePageOps] followed by a grouped `add_element` (`1.1`) duplicating selected strokes. */
    fun duplicateGroupOps(): List<CanvasOp> = buildBaseScene().run {
        val (groupId, at) = ids.nextGroupId() to clock.advance()
        val offset = StrokeTransform.duplicateOffset(boundsOfSelected())
        ops + selected.map { s ->
            val shifted = StrokeTransform.translateChanges(s, offset.dx, offset.dy)
            val copy = s.copy(
                id = ids.nextElementId(),
                bounds = requireNotNull(shifted.bounds),
                points = requireNotNull(shifted.points),
            )
            CanvasOp.AddElement(ids.nextOpId(), BOARD_ID, PAGE_ID, teacher, copy, at, groupId = groupId)
        }
    }

    /** [multiStrokePageOps] followed by a grouped `remove_element` (`1.1`) deleting top-down. */
    fun deleteGroupOps(): List<CanvasOp> = buildBaseScene().run {
        val (groupId, at) = ids.nextGroupId() to clock.advance()
        ops + selected.asReversed().map { s ->
            CanvasOp.RemoveElement(ids.nextOpId(), BOARD_ID, PAGE_ID, teacher, s.id, at, groupId = groupId)
        }
    }

    /** All Sprint 6 lasso fixture logs keyed by scenario name. */
    fun allNamed(): Map<String, List<CanvasOp>> = mapOf(
        "multiStrokePage" to multiStrokePageOps(),
        "translatedGroup" to translatedGroupOps(),
        "duplicateGroup" to duplicateGroupOps(),
        "deleteGroup" to deleteGroupOps(),
    )

    private fun buildBaseScene(): BaseScene {
        val ids = FakeIdGenerator()
        val clock = FakeClock(BASE_TIME)
        val teacher = Author.Teacher(ids.nextUserId())
        val pageSpec = PageSpec(index = 0, background = PageBackground.PLAIN, title = "Lasso Scene")
        val createPage = CanvasOp.CreatePage(
            ids.nextOpId(),
            BOARD_ID,
            PAGE_ID,
            Author.System(SystemReason.TEMPLATE),
            pageSpec,
            clock.advance(),
        )
        val strokes = BASE_STROKE_PATHS.map { pts ->
            val (minX, minY) = pts.minOf { it.x } to pts.minOf { it.y }
            Element.Stroke(
                ids.nextElementId(),
                Bounds(minX, minY, pts.maxOf { it.x } - minX, pts.maxOf { it.y } - minY),
                brush = DEFAULT_BRUSH,
                points = pts,
            )
        }
        val addOps =
            strokes.map { CanvasOp.AddElement(ids.nextOpId(), BOARD_ID, PAGE_ID, teacher, it, clock.advance()) }
        val selectedIds = LassoHitTest.selectStrokes(strokes, POLYGON).toSet()
        return BaseScene(ids, clock, teacher, listOf(createPage) + addOps, strokes.filter { it.id in selectedIds })
    }

    private data class BaseScene(
        val ids: FakeIdGenerator,
        val clock: FakeClock,
        val teacher: Author.Teacher,
        val ops: List<CanvasOp>,
        val selected: List<Element.Stroke>,
    ) {
        fun boundsOfSelected(): Bounds = requireNotNull(StrokeTransform.combinedBounds(selected))
    }

    private fun FakeClock.advance(): Instant = now().also { advanceBy(1.seconds) }
}
