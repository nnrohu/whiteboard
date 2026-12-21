package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Deterministic `canvas-ops` 1.0/1.1/1.2 fixture logs for Sprint 3 multi-board behaviour (`S3-05`,
 * ADR 0009) and the 50-board home screen benchmark.
 */
object BoardFixtureLogs {
    const val HOME_BENCHMARK_BOARD_COUNT: Int = 50
    const val HOME_BENCHMARK_STROKES_PER_BOARD: Int = 20
    const val RENAMED_BOARD_TITLE: String = "Algebra Lesson"

    private const val TITLED_SEED: Long = 701L
    private const val RENAMED_SEED: Long = 702L
    private const val UNTITLED_SPRINT2_SEED: Long = 703L
    private const val HOME_BENCHMARK_SEED: Long = 800L

    private val titleFormatter = FakeBoardTitleFormatter()

    /** Single plain page (`1.0`, `system/template`) plus default `set_board_title` (`1.2`, `system/template`). */
    fun titledBoard(): List<CanvasOp> = BoardSession(TITLED_SEED).run {
        val p0 = ids.nextPageId()
        val createdAt = clock.now()
        listOf(templatePage(p0), setTitle(titleFormatter.formatDefaultTitle(createdAt), system))
    }

    /**
     * Titled board plus stroke, teacher `set_board_title` rename (`1.2`), stroke, and an undo/redo
     * pair showing rename leaves undo history untouched (ADR 0009).
     */
    fun renamedBoard(): List<CanvasOp> = BoardSession(RENAMED_SEED).run {
        val p0 = ids.nextPageId()
        val createdAt = clock.now()
        val createPage = templatePage(p0)
        val initialTitle = setTitle(titleFormatter.formatDefaultTitle(createdAt), system)
        val addS0 = add(p0, stroke(0))
        val rename = setTitle(RENAMED_BOARD_TITLE, teacher)
        val s1 = stroke(1)
        val addS1 = add(p0, s1)
        val undoS1 = rm(p0, s1, revertsOpId = addS1.opId)
        val redoS1 = add(p0, s1, revertsOpId = undoS1.opId)
        listOf(createPage, initialTitle, addS0, rename, addS1, undoS1, redoS1)
    }

    /** Sprint 2 board with `groupId` (`1.1`) ops and no `set_board_title` (`Board.title == null`). */
    fun untitledSprint2Board(): List<CanvasOp> = BoardSession(UNTITLED_SPRINT2_SEED).run {
        val (p0, gErase) = ids.nextPageId() to ids.nextGroupId()
        val (s0, s1, s2) = List(UNTITLED_STROKE_COUNT) { stroke(it) }
        listOf(
            templatePage(p0),
            add(p0, s0),
            add(p0, s1),
            add(p0, s2),
            rm(p0, s0, groupId = gErase),
            rm(p0, s1, groupId = gErase),
        )
    }

    /** 50 distinct boards, each with `create_page` (`1.0`), `set_board_title` (`1.2`), and 20 valid strokes. */
    fun fiftyBoardsTwentyStrokesEach(): List<List<CanvasOp>> = List(HOME_BENCHMARK_BOARD_COUNT) { boardIndex ->
        val startInstant = FakeClock.DEFAULT_INSTANT + boardIndex.minutes
        BoardSession(HOME_BENCHMARK_SEED + boardIndex, FakeClock(startInstant)).run {
            val p0 = ids.nextPageId()
            val createdAt = clock.now()
            buildList(HOME_BENCHMARK_STROKES_PER_BOARD + HEADER_OP_COUNT) {
                add(templatePage(p0))
                add(setTitle(titleFormatter.formatDefaultTitle(createdAt), system))
                repeat(HOME_BENCHMARK_STROKES_PER_BOARD) { strokeIndex ->
                    add(add(p0, stroke(strokeIndex)))
                }
            }
        }
    }

    /** Named Sprint 3 multi-board fixture logs for parameterized tests. */
    fun allMultiBoardNamed(): Map<String, List<CanvasOp>> = linkedMapOf(
        "titled_board" to titledBoard(),
        "renamed_board" to renamedBoard(),
        "untitled_sprint2_board" to untitledSprint2Board(),
    )

    private class BoardSession(seed: Long, val clock: FakeClock = FakeClock()) {
        val ids = FakeIdGenerator(clock, Random(seed))
        private val boardId: BoardId = ids.nextBoardId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)

        fun stroke(index: Int): Element.Stroke {
            val col = index % GRID_COLUMNS
            val row = index / GRID_COLUMNS
            val x = START_X + col * COL_STEP_X
            val y = START_Y + row * ROW_STEP_Y
            val pts = listOf(StrokePoint(x, y, PRESSURE, 0L), StrokePoint(x + SPAN_X, y + SPAN_Y, PRESSURE, DT_MS))
            return Element.Stroke(ids.nextElementId(), Bounds(x, y, SPAN_X, SPAN_Y), PEN_BRUSH, pts)
        }

        fun templatePage(pageId: PageId) = CanvasOp.CreatePage(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = system,
            page = PageSpec(0, PageBackground.PLAIN),
            createdAt = nextTime(),
        )

        fun setTitle(title: String, author: Author) = CanvasOp.SetBoardTitle(
            opId = ids.nextOpId(),
            boardId = boardId,
            author = author,
            title = title,
            createdAt = nextTime(),
        )

        fun add(pageId: PageId, element: Element, revertsOpId: OpId? = null, groupId: GroupId? = null) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, element, nextTime(), revertsOpId, groupId)

        fun rm(pageId: PageId, element: Element, revertsOpId: OpId? = null, groupId: GroupId? = null) =
            CanvasOp.RemoveElement(
                ids.nextOpId(),
                boardId,
                pageId,
                teacher,
                element.id,
                nextTime(),
                revertsOpId,
                groupId,
            )

        private fun nextTime() = clock.now().also { clock.advanceBy(1.milliseconds) }
    }
}

private const val HEADER_OP_COUNT = 2
private const val UNTITLED_STROKE_COUNT = 3
private const val GRID_COLUMNS = 4
private const val START_X = 60.0
private const val START_Y = 80.0
private const val COL_STEP_X = 320.0
private const val ROW_STEP_Y = 120.0
private const val SPAN_X = 180.0
private const val SPAN_Y = 24.0
private const val PRESSURE = 0.5
private const val DT_MS = 16L
private val PEN_BRUSH = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default"))
