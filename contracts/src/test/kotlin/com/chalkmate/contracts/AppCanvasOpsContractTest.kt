package com.chalkmate.contracts

import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * Contract tests validating every [CanvasOp] the app writes against `contracts/canvas-ops.schema.json`
 * (`S1-11`, `docs/specs/board-core.md` S6; `S2-14`, `docs/specs/board-essentials-v2.md` G10, ADR 0008):
 * - all seven S1-16 use-case op shapes (first page, stroke, erase, undo, redo, add page, inverse `remove_page`),
 * - every S1-08 fixture board in [FixtureBoards.allNamed],
 * - S1-14-shaped strokes built with [StrokeSplitter] and the S1-14 brush constants (pen, highlighter, >10,000 split),
 * - Sprint 2 grouped erase, split stroke, empty and non-empty page delete, and grouped undo/redo,
 * - every Sprint 2 group fixture board in [FixtureBoards.allGroupNamed] including the mixed 1.0/1.1 board,
 * - Sprint 3 board-level `set_board_title` writes (`CreateBoardUseCase`, `RenameBoardUseCase`) and
 *   [BoardFixtureLogs] (`1.2`, ADR 0009).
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
        val splitGroupId = assertSharedGroupId(splitOps, "s1-14-split")
        splitOps.forEachIndexed { index, op ->
            validateOp(op, "s1-14-split-part[$index]")
        }

        h.advanceClock()
        val undoOps = h.undoGroup(board.id)
        assertEquals(splitOps.size, undoOps.size)
        assertEquals(splitOps.asReversed().map { it.opId }, undoOps.map { it.revertsOpId })
        val undoRemoves = undoOps.map { assertIs<CanvasOp.RemoveElement>(it) }
        assertEquals(splitOps.asReversed().map { it.element.id }, undoRemoves.map { it.elementId })
        val undoGroupId = assertSharedGroupId(undoOps, "s1-14-split-undo")
        undoOps.forEachIndexed { index, op ->
            validateOp(op, "s1-14-split-undo[$index]")
        }

        h.advanceClock()
        val redoOps = h.redoGroup(board.id)
        assertEquals(splitOps.size, redoOps.size)
        assertEquals(undoOps.asReversed().map { it.opId }, redoOps.map { it.revertsOpId })
        val redoAdds = redoOps.map { assertIs<CanvasOp.AddElement>(it) }
        assertEquals(splitOps.map { it.element.id }, redoAdds.map { it.element.id })
        val redoGroupId = assertSharedGroupId(redoOps, "s1-14-split-redo")
        redoOps.forEachIndexed { index, op ->
            validateOp(op, "s1-14-split-redo[$index]")
        }

        assertEquals(GROUP_TRIPLET_COUNT, setOf(splitGroupId, undoGroupId, redoGroupId).size)
    }

    @Test
    fun `grouped erase and single erase with undo and redo validate against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        val strokes = List(GROUPED_ERASE_STROKE_COUNT) {
            h.advanceClock()
            h.addStroke(board.id, page0, h.penStroke()).element
        }

        h.advanceClock()
        val eraseOps = h.eraseStrokes(board.id, page0, strokes.map { it.id })
        assertEquals(GROUPED_ERASE_STROKE_COUNT, eraseOps.size)
        assertEquals(strokes.map { it.id }, eraseOps.map { it.elementId })
        val eraseGroupId = assertSharedGroupId(eraseOps, "grouped-erase")
        eraseOps.forEachIndexed { index, op -> validateOp(op, "grouped-erase[$index]") }

        h.advanceClock()
        val undoOps = h.undoGroup(board.id)
        assertEquals(GROUPED_ERASE_STROKE_COUNT, undoOps.size)
        assertEquals(eraseOps.asReversed().map { it.opId }, undoOps.map { it.revertsOpId })
        val undoAdds = undoOps.map { assertIs<CanvasOp.AddElement>(it) }
        assertEquals(strokes.asReversed().map { it.id }, undoAdds.map { it.element.id })
        val undoGroupId = assertSharedGroupId(undoOps, "grouped-erase-undo")
        undoOps.forEachIndexed { index, op -> validateOp(op, "grouped-erase-undo[$index]") }

        h.advanceClock()
        val redoOps = h.redoGroup(board.id)
        assertEquals(GROUPED_ERASE_STROKE_COUNT, redoOps.size)
        assertEquals(undoOps.asReversed().map { it.opId }, redoOps.map { it.revertsOpId })
        val redoRemoves = redoOps.map { assertIs<CanvasOp.RemoveElement>(it) }
        assertEquals(strokes.map { it.id }, redoRemoves.map { it.elementId })
        val redoGroupId = assertSharedGroupId(redoOps, "grouped-erase-redo")
        redoOps.forEachIndexed { index, op -> validateOp(op, "grouped-erase-redo[$index]") }
        assertEquals(GROUP_TRIPLET_COUNT, setOf(eraseGroupId, undoGroupId, redoGroupId).size)

        h.advanceClock()
        val singleStrokeOp = h.addStroke(board.id, page0, h.penStroke())
        assertUngroupedV10(singleStrokeOp, "single-stroke")
        validateOp(singleStrokeOp, "single-stroke")

        h.advanceClock()
        val singleErase = h.eraseStrokes(board.id, page0, singleStrokeOp.element.id)
        assertUngroupedV10(singleErase, "single-erase")
        validateOp(singleErase, "single-erase")

        h.advanceClock()
        val singleUndo = assertIs<CanvasOp.AddElement>(h.undoGroup(board.id).single())
        assertEquals(singleErase.opId, singleUndo.revertsOpId)
        assertUngroupedV10(singleUndo, "single-erase-undo")
        validateOp(singleUndo, "single-erase-undo")

        h.advanceClock()
        val singleRedo = assertIs<CanvasOp.RemoveElement>(h.redoGroup(board.id).single())
        assertEquals(singleUndo.opId, singleRedo.revertsOpId)
        assertUngroupedV10(singleRedo, "single-erase-redo")
        validateOp(singleRedo, "single-erase-redo")
    }

    @Test
    fun `empty page delete with undo and redo validates against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        h.advanceClock()
        val addedPage = h.addPage(board.id, afterPageId = page0)

        h.advanceClock()
        val deleteOp = assertIs<CanvasOp.RemovePage>(h.deletePage(board.id, addedPage.pageId).single())
        assertEquals(addedPage.pageId, deleteOp.pageId)
        assertUngroupedV10(deleteOp, "empty-page-delete")
        validateOp(deleteOp, "empty-page-delete")

        h.advanceClock()
        val undoOp = assertIs<CanvasOp.CreatePage>(h.undoGroup(board.id).single())
        assertEquals(deleteOp.opId, undoOp.revertsOpId)
        assertEquals(addedPage.pageId, undoOp.pageId)
        assertUngroupedV10(undoOp, "empty-page-delete-undo")
        validateOp(undoOp, "empty-page-delete-undo")

        h.advanceClock()
        val redoOp = assertIs<CanvasOp.RemovePage>(h.redoGroup(board.id).single())
        assertEquals(undoOp.opId, redoOp.revertsOpId)
        assertEquals(addedPage.pageId, redoOp.pageId)
        assertUngroupedV10(redoOp, "empty-page-delete-redo")
        validateOp(redoOp, "empty-page-delete-redo")
    }

    @Test
    fun `non-empty page delete with undo and redo validates against the schema`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        h.advanceClock()
        val addedPage = h.addPage(board.id, afterPageId = page0, background = PageBackground.GRID)
        val strokes = List(GROUPED_ERASE_STROKE_COUNT) {
            h.advanceClock()
            h.addStroke(board.id, addedPage.pageId, h.penStroke()).element
        }

        h.advanceClock()
        val deleteOps = h.deletePage(board.id, addedPage.pageId)
        assertEquals(GROUPED_PAGE_DELETE_OP_COUNT, deleteOps.size)
        val deleteRemoves = deleteOps.dropLast(1).map { assertIs<CanvasOp.RemoveElement>(it) }
        assertEquals(strokes.asReversed().map { it.id }, deleteRemoves.map { it.elementId })
        assertEquals(addedPage.pageId, assertIs<CanvasOp.RemovePage>(deleteOps.last()).pageId)
        val deleteGroupId = assertSharedGroupId(deleteOps, "delete-page")
        deleteOps.forEachIndexed { index, op -> validateOp(op, "delete-page[$index]") }

        h.advanceClock()
        val undoOps = h.undoGroup(board.id)
        assertEquals(GROUPED_PAGE_DELETE_OP_COUNT, undoOps.size)
        assertEquals(deleteOps.asReversed().map { it.opId }, undoOps.map { it.revertsOpId })
        assertEquals(addedPage.pageId, assertIs<CanvasOp.CreatePage>(undoOps.first()).pageId)
        val undoAdds = undoOps.drop(1).map { assertIs<CanvasOp.AddElement>(it) }
        assertEquals(strokes.map { it.id }, undoAdds.map { it.element.id })
        val undoGroupId = assertSharedGroupId(undoOps, "delete-page-undo")
        undoOps.forEachIndexed { index, op -> validateOp(op, "delete-page-undo[$index]") }

        h.advanceClock()
        val redoOps = h.redoGroup(board.id)
        assertEquals(GROUPED_PAGE_DELETE_OP_COUNT, redoOps.size)
        assertEquals(undoOps.asReversed().map { it.opId }, redoOps.map { it.revertsOpId })
        val redoRemoves = redoOps.dropLast(1).map { assertIs<CanvasOp.RemoveElement>(it) }
        assertEquals(strokes.asReversed().map { it.id }, redoRemoves.map { it.elementId })
        assertEquals(addedPage.pageId, assertIs<CanvasOp.RemovePage>(redoOps.last()).pageId)
        val redoGroupId = assertSharedGroupId(redoOps, "delete-page-redo")
        redoOps.forEachIndexed { index, op -> validateOp(op, "delete-page-redo[$index]") }
        assertEquals(GROUP_TRIPLET_COUNT, setOf(deleteGroupId, undoGroupId, redoGroupId).size)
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

    @Test
    fun `fixture boards map includes all expected Sprint 2 group boards and mixed versions`() {
        val groupBoards = FixtureBoards.allGroupNamed()
        assertEquals(
            setOf("grouped_erase", "split_stroke", "page_delete", MIXED_VERSION_BOARD_KEY),
            groupBoards.keys,
        )
        val mixed = assertNotNull(groupBoards[MIXED_VERSION_BOARD_KEY])
        assertTrue(
            mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_0 && it.groupId == null },
            "Mixed fixture board must include 1.0 ungrouped ops",
        )
        assertTrue(
            mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 && it.groupId == null },
            "Mixed fixture board must include a reader-valid 1.1 ungrouped op",
        )
        assertTrue(
            mixed.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 && it.groupId != null },
            "Mixed fixture board must include 1.1 grouped ops",
        )
    }

    @TestFactory
    fun `every Sprint 2 group fixture board op validates against the schema`(): List<DynamicTest> =
        FixtureBoards.allGroupNamed().entries.map { (name, ops) ->
            DynamicTest.dynamicTest(name) {
                assertTrue(ops.isNotEmpty(), "Group fixture board '$name' must not be empty")
                // mixed_version_board intentionally includes a reader-valid 1.1 op without groupId (ADR 0008).
                val enforceLowestVersion = name != MIXED_VERSION_BOARD_KEY
                ops.forEachIndexed { index, op ->
                    validateOp(op, "$name[$index]", enforceLowestVersion = enforceLowestVersion)
                }
            }
        }

    @Test
    fun `new board via CreateBoardUseCase emits ungrouped 1_0 create_page and 1_2 set_board_title`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val ops = h.repository.allOps()
        assertEquals(NEW_BOARD_OP_COUNT, ops.size)

        val createPage = assertIs<CanvasOp.CreatePage>(ops[0])
        val setTitle = assertIs<CanvasOp.SetBoardTitle>(ops[1])
        assertEquals(Author.System(SystemReason.TEMPLATE), createPage.author)
        assertEquals(Author.System(SystemReason.TEMPLATE), setTitle.author)
        assertEquals(board.id, createPage.boardId)
        assertEquals(board.id, setTitle.boardId)
        assertEquals(board.title, setTitle.title)
        assertUngroupedV10(createPage, "create-board-page")
        assertBoardLevelV12(setTitle, "create-board-title")
        validateOp(createPage, "create-board-page")
        validateOp(setTitle, "create-board-title")
    }

    @Test
    fun `rename via RenameBoardUseCase validates trimmed and 80-emoji titles and skips unchanged title`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()

        h.advanceClock()
        val trimmedOp = assertNotNull(h.renameBoard(board.id, "  $RENAMED_TITLE  "))
        assertEquals(RENAMED_TITLE, trimmedOp.title)
        assertIs<Author.Teacher>(trimmedOp.author)
        assertBoardLevelV12(trimmedOp, "rename-trimmed")
        validateOp(trimmedOp, "rename-trimmed")

        val countAfterRename = h.repository.allOps().size
        assertNull(h.renameBoard(board.id, "  $RENAMED_TITLE "))
        assertEquals(countAfterRename, h.repository.allOps().size)

        h.advanceClock()
        val emojiOp = assertNotNull(h.renameBoard(board.id, EMOJI_TITLE_80_CODE_POINTS))
        assertEquals(EMOJI_TITLE_80_CODE_POINTS, emojiOp.title)
        assertEquals(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS, emojiOp.title.codePointCount(0, emojiOp.title.length))
        assertIs<Author.Teacher>(emojiOp.author)
        assertBoardLevelV12(emojiOp, "rename-80-emoji")
        validateOp(emojiOp, "rename-80-emoji")
    }

    @TestFactory
    fun `every Sprint 3 multi-board fixture log validates against the schema`(): List<DynamicTest> =
        BoardFixtureLogs.allMultiBoardNamed().entries.map { (name, ops) ->
            DynamicTest.dynamicTest(name) {
                assertTrue(ops.isNotEmpty(), "Multi-board fixture '$name' must not be empty")
                ops.forEachIndexed { index, op ->
                    validateOp(op, "$name[$index]")
                }
            }
        }

    @Test
    fun `fifty-board benchmark fixture logs validate against the schema`() {
        val boards = BoardFixtureLogs.fiftyBoardsTwentyStrokesEach()
        assertEquals(BoardFixtureLogs.HOME_BENCHMARK_BOARD_COUNT, boards.size)
        boards.forEachIndexed { boardIndex, ops ->
            assertEquals(BoardFixtureLogs.HOME_BENCHMARK_STROKES_PER_BOARD + NEW_BOARD_OP_COUNT, ops.size)
            ops.forEachIndexed { opIndex, op ->
                validateOp(op, "benchmark-board[$boardIndex][$opIndex]")
            }
        }
    }

    private fun validateOp(op: CanvasOp, label: String, enforceLowestVersion: Boolean = true) {
        when {
            op is CanvasOp.SetBoardTitle -> assertBoardLevelV12(op, label)

            op.groupId != null -> assertEquals(
                CanvasOp.SCHEMA_VERSION_1_1,
                op.schemaVersion,
                "$label with groupId must use schemaVersion 1.1",
            )

            enforceLowestVersion -> assertEquals(
                CanvasOp.SCHEMA_VERSION_1_0,
                op.schemaVersion,
                "$label without groupId must use schemaVersion 1.0",
            )

            else -> assertTrue(
                op.schemaVersion != CanvasOp.SCHEMA_VERSION_1_2,
                "$label page-level op must never use schemaVersion 1.2",
            )
        }
        val json = CanvasOpJson.encodeOp(op)
        if (op is CanvasOp.SetBoardTitle) {
            assertFalse(""""pageId":""" in json, "$label must omit pageId")
            assertFalse(""""groupId":""" in json, "$label must omit groupId")
            assertFalse(""""revertsOpId":""" in json, "$label must omit revertsOpId")
        }
        val errors = schema.validate(json, InputFormat.JSON) { context ->
            // Format keywords (date-time) only annotate by default in 2020-12; we want them enforced.
            context.executionConfig { it.formatAssertionsEnabled(true) }
        }
        assertTrue(errors.isEmpty(), "$label (${op::class.simpleName}) failed schema validation: $errors\n$json")
        assertEquals(op, CanvasOpJson.decodeOp(json), "$label failed CanvasOpJson round-trip")
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val dispatchers = FakeDispatcherProvider(scheduler)
        val titleFormatter = FakeBoardTitleFormatter()

        val openOrCreate = OpenOrCreateBoardUseCase(repository, repository, ids, clock)
        val createBoard = CreateBoardUseCase(repository, titleFormatter, ids, clock)
        val renameBoard = RenameBoardUseCase(repository, repository, teacherIds, ids, clock)
        val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        val deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)

        suspend fun undoGroup(boardId: BoardId): List<CanvasOp> = undo.undoGroup(boardId)

        suspend fun redoGroup(boardId: BoardId): List<CanvasOp> = redo.redoGroup(boardId)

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
        const val NEW_BOARD_OP_COUNT = 2
        const val RENAMED_TITLE = "Grade 7 Geometry"
        const val EMOJI_TITLE_80_CODE_POINTS = "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00" +
            "\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00"
        const val GROUPED_ERASE_STROKE_COUNT = 3
        const val GROUPED_PAGE_DELETE_OP_COUNT = 4
        const val GROUP_TRIPLET_COUNT = 3
        const val MIXED_VERSION_BOARD_KEY = "mixed_version_board"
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

private fun assertSharedGroupId(ops: List<CanvasOp>, label: String): GroupId {
    assertTrue(ops.size > 1, "$label must contain multiple ops to share a groupId")
    val groupId = assertNotNull(ops.first().groupId, "$label ops must carry a non-null groupId")
    ops.forEachIndexed { index, op ->
        assertEquals(groupId, op.groupId, "$label[$index] must share groupId ${groupId.value}")
        assertEquals(CanvasOp.SCHEMA_VERSION_1_1, op.schemaVersion, "$label[$index] must use schemaVersion 1.1")
    }
    return groupId
}

private fun assertUngroupedV10(op: CanvasOp, label: String) {
    assertNull(op.groupId, "$label must omit groupId")
    assertEquals(CanvasOp.SCHEMA_VERSION_1_0, op.schemaVersion, "$label must use schemaVersion 1.0")
}

private fun assertBoardLevelV12(op: CanvasOp.SetBoardTitle, label: String) {
    assertNull(op.pageId, "$label must have null pageId")
    assertNull(op.groupId, "$label must have null groupId")
    assertNull(op.revertsOpId, "$label must have null revertsOpId")
    assertEquals(CanvasOp.SCHEMA_VERSION_1_2, op.schemaVersion, "$label must use schemaVersion 1.2")
}

private fun isFirstPageOp(op: CanvasOp): Boolean = op is CanvasOp.CreatePage &&
    op.author == Author.System(SystemReason.TEMPLATE) &&
    op.page.index == 0 &&
    op.revertsOpId == null
