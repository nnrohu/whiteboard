package com.chalkmate.contracts

import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.FixtureBoards
import com.networknt.schema.InputFormat
import com.networknt.schema.Schema
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * Contract tests validating every [CanvasOp] the app writes against `contracts/canvas-ops.schema.json`
 * (`S1-11`, `docs/specs/board-core.md` S6):
 * - all seven S1-16 use-case op shapes (first page, stroke, erase, undo, redo, add page, inverse `remove_page`),
 * - every S1-08 fixture board in [FixtureBoards.allNamed],
 * - S1-14-shaped strokes built with [StrokeSplitter] and the S1-14 brush constants (pen, highlighter, >10,000 split).
 */
class AppCanvasOpsContractTest {
    private val schemaFile = File("canvas-ops.schema.json").takeIf { it.isFile }
        ?: File("contracts/canvas-ops.schema.json")

    private val schema: Schema = SchemaRegistry
        .withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(schemaFile.readText(), InputFormat.JSON)

    @Test
    fun `all seven S1-16 use case op shapes validate against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id

        h.advanceClock()
        val penStroke = h.penStroke()
        val addStrokeOp = h.addStroke(board.id, page0, penStroke)

        h.advanceClock()
        val addPageOp = h.addPage(board.id, afterPageId = page0)

        h.advanceClock()
        val undoPageOp = assertIs<CanvasOp.RemovePage>(h.undo(board.id))
        assertEquals(addPageOp.opId, undoPageOp.revertsOpId)

        h.advanceClock()
        val redoPageOp = assertIs<CanvasOp.CreatePage>(h.redo(board.id))
        assertEquals(undoPageOp.opId, redoPageOp.revertsOpId)

        h.advanceClock()
        val eraseOp = h.eraseStrokes(board.id, page0, penStroke.id)

        h.advanceClock()
        val undoEraseOp = assertIs<CanvasOp.AddElement>(h.undo(board.id))
        assertEquals(eraseOp.opId, undoEraseOp.revertsOpId)

        h.advanceClock()
        val redoEraseOp = assertIs<CanvasOp.RemoveElement>(h.redo(board.id))
        assertEquals(undoEraseOp.opId, redoEraseOp.revertsOpId)

        h.advanceClock()
        val secondPageOp = h.addPage(board.id, afterPageId = page0, background = PageBackground.GRID)

        h.advanceClock()
        val undoSecondPageOp = assertIs<CanvasOp.RemovePage>(h.undo(board.id))
        assertEquals(secondPageOp.opId, undoSecondPageOp.revertsOpId)

        val ops = h.repository.allOps()
        assertEquals(EXPECTED_USE_CASE_OP_COUNT, ops.size)

        // Confirm every one of the seven S1-16 shapes was actually emitted and captured.
        assertNotNull(ops.firstOrNull { isFirstPageOp(it) }, "Missing first page op")
        assertNotNull(
            ops.firstOrNull { it is CanvasOp.AddElement && it.element is Element.Stroke && it.revertsOpId == null },
            "Missing stroke add_element op",
        )
        assertNotNull(
            ops.firstOrNull { it is CanvasOp.RemoveElement && it.revertsOpId == null },
            "Missing erase remove_element op",
        )
        assertEquals(addStrokeOp.author, eraseOp.author)
        assertNotNull(ops.firstOrNull { it.opId == undoEraseOp.opId }, "Missing undo op")
        assertNotNull(ops.firstOrNull { it.opId == redoEraseOp.opId }, "Missing redo op")
        assertNotNull(
            ops.firstOrNull { it is CanvasOp.CreatePage && it.author is Author.Teacher && it.revertsOpId == null },
            "Missing teacher add_page op",
        )
        assertNotNull(
            ops.firstOrNull { it is CanvasOp.RemovePage && it.revertsOpId == secondPageOp.opId },
            "Missing inverse remove_page op",
        )

        ops.forEachIndexed { index, op ->
            validateOp(op, "use-case[$index]")
        }
    }

    @Test
    fun `S1-14 shaped pen stroke validates against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id

        val penParts = StrokeSplitter.split(
            brush = Brush(BrushFamily.PEN, PEN_SIZE_PAGE_UNITS, ColorToken("ink.blue")),
            points = listOf(
                StrokePoint(x = START_X, y = START_Y, p = PEN_PRESSURE_LOW, t = PEN_RAW_START_T_MS),
                StrokePoint(x = MID_X, y = MID_Y, p = PEN_PRESSURE_MID, t = PEN_RAW_MID_T_MS),
                StrokePoint(x = END_X, y = END_Y, p = PEN_PRESSURE_HIGH, t = PEN_RAW_END_T_MS),
            ),
            idProvider = h.ids::nextElementId,
        )
        assertEquals(1, penParts.size)
        assertEquals(listOf(0L, PEN_DELTA_MS, PEN_DELTA_MS * 2), penParts.single().points.map { it.t })
        assertTrue(penParts.single().points.all { it.p != null })

        h.advanceClock()
        val penOp = h.addStroke(board.id, page0, penParts).single()
        validateOp(penOp, "s1-14-pen")
    }

    @Test
    fun `S1-14 shaped highlighter stroke validates against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id

        val highlighterParts = StrokeSplitter.split(
            brush = Brush(BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE_PAGE_UNITS, ColorToken("highlight.yellow")),
            points = listOf(
                StrokePoint(x = HL_START_X, y = HL_Y, p = null, t = HL_RAW_START_T_MS),
                StrokePoint(x = HL_END_X, y = HL_Y, p = null, t = HL_RAW_END_T_MS),
            ),
            idProvider = h.ids::nextElementId,
        )
        assertEquals(1, highlighterParts.size)
        assertEquals(listOf(0L, HL_DELTA_MS), highlighterParts.single().points.map { it.t })
        assertTrue(highlighterParts.single().points.all { it.p == null })

        h.advanceClock()
        val highlighterOp = h.addStroke(board.id, page0, highlighterParts).single()
        assertFalse(""""p":""" in CanvasOpJson.encodeOp(highlighterOp), "Pressureless points must omit p")
        validateOp(highlighterOp, "s1-14-highlighter")
    }

    @Test
    fun `S1-14 shaped split stroke over 10k points validates against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id

        val longBrush = Brush(BrushFamily.PEN, PEN_SIZE_PAGE_UNITS, ColorToken("ink.default"))
        val rawLongPoints = List(LONG_STROKE_POINT_COUNT) { i ->
            StrokePoint(
                x = (LONG_START_X + i * LONG_STEP_X).coerceAtMost(Page.WIDTH),
                y = LONG_BASE_Y + (i % LONG_WAVE_MOD),
                p = PEN_PRESSURE_MID,
                t = LONG_RAW_START_T_MS + i * LONG_INTERVAL_MS,
            )
        }
        val splitParts = StrokeSplitter.split(
            brush = longBrush,
            points = rawLongPoints,
            idProvider = h.ids::nextElementId,
        )
        assertEquals(
            listOf(Element.Stroke.MAX_POINTS, Element.Stroke.MAX_POINTS, LAST_SPLIT_PART_SIZE),
            splitParts.map { it.points.size },
        )
        for (i in 0 until splitParts.lastIndex) {
            val endPrev = splitParts[i].points.last()
            val startNext = splitParts[i + 1].points.first()
            assertEquals(endPrev.x, startNext.x)
            assertEquals(endPrev.y, startNext.y)
            assertEquals(endPrev.p, startNext.p)
            assertEquals(0L, startNext.t)
        }

        h.advanceClock()
        val splitOps = h.addStroke(board.id, page0, splitParts)
        assertEquals(splitParts.size, splitOps.size)
        splitOps.forEachIndexed { index, op ->
            validateOp(op, "s1-14-split-part[$index]")
        }
    }

    @Test
    fun `fixture boards map includes all expected Sprint 1 boards`() {
        assertEquals(
            setOf("empty", "one_page_of_strokes", "several_pages", "thousand_strokes"),
            FixtureBoards.allNamed().keys,
        )
    }

    @TestFactory
    fun `every S1-08 fixture board op validates against the schema`(): List<DynamicTest> =
        FixtureBoards.allNamed().entries.map { (name, ops) ->
            DynamicTest.dynamicTest(name) {
                assertTrue(ops.isNotEmpty(), "Fixture board '$name' must not be empty")
                ops.forEachIndexed { index, op ->
                    validateOp(op, "$name[$index]")
                }
            }
        }

    private fun validateOp(op: CanvasOp, label: String) {
        val json = CanvasOpJson.encodeOp(op)
        val errors = schema.validate(json, InputFormat.JSON) { context ->
            // Format keywords (date-time) only annotate by default in 2020-12; we want them enforced.
            context.executionConfig { it.formatAssertionsEnabled(true) }
        }
        assertTrue(errors.isEmpty(), "$label (${op::class.simpleName}) failed schema validation: $errors\n$json")
        assertEquals(op, CanvasOpJson.decodeOp(json), "$label failed CanvasOpJson round-trip")
    }

    private fun isFirstPageOp(op: CanvasOp): Boolean = op is CanvasOp.CreatePage &&
        op.author == Author.System(SystemReason.TEMPLATE) &&
        op.page.index == 0 &&
        op.revertsOpId == null

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val dispatchers = FakeDispatcherProvider(scheduler)

        val openOrCreate = OpenOrCreateBoardUseCase(repository, repository, ids, clock)
        val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)

        fun advanceClock() {
            clock.advanceBy(CLOCK_STEP_MS.milliseconds)
        }

        fun penStroke(): Element.Stroke = StrokeSplitter.split(
            brush = Brush(BrushFamily.PEN, PEN_SIZE_PAGE_UNITS, ColorToken("ink.default")),
            points = listOf(
                StrokePoint(x = START_X, y = START_Y, p = PEN_PRESSURE_MID, t = PEN_RAW_START_T_MS),
                StrokePoint(x = END_X, y = END_Y, p = PEN_PRESSURE_HIGH, t = PEN_RAW_MID_T_MS),
            ),
            idProvider = ids::nextElementId,
        ).single()
    }

    private companion object {
        const val EXPECTED_USE_CASE_OP_COUNT = 10
        const val CLOCK_STEP_MS = 125L

        const val PEN_SIZE_PAGE_UNITS = 4.0
        const val HIGHLIGHTER_SIZE_PAGE_UNITS = 24.0

        const val START_X = 200.0
        const val START_Y = 200.0
        const val MID_X = 400.0
        const val MID_Y = 275.0
        const val END_X = 600.0
        const val END_Y = 350.0
        const val PEN_PRESSURE_LOW = 0.25
        const val PEN_PRESSURE_MID = 0.65
        const val PEN_PRESSURE_HIGH = 0.90
        const val PEN_RAW_START_T_MS = 120L
        const val PEN_RAW_MID_T_MS = 136L
        const val PEN_RAW_END_T_MS = 152L
        const val PEN_DELTA_MS = 16L

        const val HL_START_X = 100.0
        const val HL_END_X = 400.0
        const val HL_Y = 300.0
        const val HL_RAW_START_T_MS = 50L
        const val HL_RAW_END_T_MS = 70L
        const val HL_DELTA_MS = 20L

        const val LONG_STROKE_POINT_COUNT = 25_000
        const val LAST_SPLIT_PART_SIZE = 5_002
        const val LONG_START_X = 20.0
        const val LONG_STEP_X = 0.05
        const val LONG_BASE_Y = 200.0
        const val LONG_WAVE_MOD = 50
        const val LONG_RAW_START_T_MS = 100L
        const val LONG_INTERVAL_MS = 2L
    }
}
