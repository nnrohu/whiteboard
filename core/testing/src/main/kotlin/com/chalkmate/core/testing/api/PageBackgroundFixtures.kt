package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 5 fixture logs exercising `plain`, `ruled`, `grid`, and `dots` pages plus
 * `set_page_background` (`canvas-ops` `1.3`, ADR 0011) and undo/redo (`S5-04`).
 */
object PageBackgroundFixtures {
    private val baseTime = Instant.parse("2026-12-22T18:00:00Z")
    private const val STROKE_SIZE = 4.0

    /**
     * Four-page board (`PLAIN`, `RULED`, `GRID`, `DOTS`) with a teacher stroke on page 1 and
     * `set_page_background` transitions (`PLAIN -> RULED -> GRID`, undo back to `RULED`, redo to
     * `GRID`) on page 0.
     */
    fun multiBackgroundBoardOps(): List<CanvasOp> {
        val ids = FakeIdGenerator()
        val clock = FakeClock(baseTime)
        val boardId = BoardId("b_bgFix01")
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)
        val pageIds = List(PageBackground.entries.size) { PageId("p_bgFix0${it + 1}") }

        val createPages = PageBackground.entries.mapIndexed { index, background ->
            CanvasOp.CreatePage(
                opId = ids.nextOpId(),
                boardId = boardId,
                pageId = pageIds[index],
                author = if (index == 0) system else teacher,
                page = PageSpec(index = index, background = background, title = "Page ${index + 1}"),
                createdAt = clock.advance(),
            )
        }
        val titleOp = CanvasOp.SetBoardTitle(
            opId = ids.nextOpId(),
            boardId = boardId,
            author = system,
            title = "Paper Backgrounds",
            createdAt = clock.advance(),
        )
        val strokeOnRuled = strokeOp(ids, boardId, pageIds[1], teacher, clock.advance())
        val setRuled = backgroundOp(ids, boardId, pageIds[0], teacher, PageBackground.RULED, clock.advance())
        val setGrid = backgroundOp(ids, boardId, pageIds[0], teacher, PageBackground.GRID, clock.advance())
        val undoGrid = backgroundOp(
            ids,
            boardId,
            pageIds[0],
            teacher,
            PageBackground.RULED,
            clock.advance(),
            revertsOpId = setGrid.opId,
        )
        val redoGrid = backgroundOp(
            ids,
            boardId,
            pageIds[0],
            teacher,
            PageBackground.GRID,
            clock.advance(),
            revertsOpId = undoGrid.opId,
        )
        return createPages + listOf(titleOp, strokeOnRuled, setRuled, setGrid, undoGrid, redoGrid)
    }

    /** All Sprint 5 background fixture logs keyed by descriptive name. */
    fun allNamed(): Map<String, List<CanvasOp>> = mapOf(
        "multiBackgroundWithUndoRedo" to multiBackgroundBoardOps(),
    )

    private fun strokeOp(ids: FakeIdGenerator, boardId: BoardId, pageId: PageId, author: Author, createdAt: Instant) =
        CanvasOp.AddElement(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = author,
            element = Element.Stroke(
                id = ids.nextElementId(),
                bounds = Bounds(x = 120.0, y = 180.0, w = 240.0, h = 40.0),
                brush = Brush(BrushFamily.PEN, STROKE_SIZE, ColorToken("ink.default")),
                points = listOf(
                    StrokePoint(x = 120.0, y = 180.0, p = 0.5, t = 0L),
                    StrokePoint(x = 360.0, y = 220.0, p = 0.6, t = 16L),
                ),
            ),
            createdAt = createdAt,
        )

    @Suppress("LongParameterList")
    private fun backgroundOp(
        ids: FakeIdGenerator,
        boardId: BoardId,
        pageId: PageId,
        author: Author,
        background: PageBackground,
        createdAt: Instant,
        revertsOpId: com.chalkmate.core.model.OpId? = null,
    ) = CanvasOp.SetPageBackground(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = author,
        background = background,
        createdAt = createdAt,
        revertsOpId = revertsOpId,
    )

    private fun FakeClock.advance(): Instant {
        val current = now()
        setNow(current + 1.seconds)
        return current
    }
}
