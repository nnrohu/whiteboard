package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeTransform
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class PresentLassoPngUseCasesTest {
    @Test
    fun `exportedImage validates fields and defaults mimeType to image png`() {
        val image = ExportedImage(
            uri = "content://com.advik.whiteboard.fileprovider/exports/page.png",
            displayName = "page.png",
            sizeBytes = 4096L,
        )
        assertEquals(MIME_TYPE_PNG, image.mimeType)
        assertFailsWith<IllegalArgumentException> { ExportedImage("", "page.png", sizeBytes = 10L) }
        assertFailsWith<IllegalArgumentException> { ExportedImage("u", "   ", sizeBytes = 10L) }
        assertFailsWith<IllegalArgumentException> { ExportedImage("u", "p.png", mimeType = "", sizeBytes = 10L) }
        assertFailsWith<IllegalArgumentException> { ExportedImage("u", "p.png", sizeBytes = 0L) }
    }

    @Test
    fun `exportPageImage delegates valid page and wraps missing page, missing board, corrupt log and failures`() =
        runTest {
            val h = Harness(testScheduler)
            val board = h.createBoard()
            val pageId = board.pages.single().id
            val exporter = TestBoardImageExporter()
            val useCase = ExportPageImageUseCase(h.repository, exporter)

            val expected = exporter.nextImage
            assertEquals(Result.success(expected), useCase(board.id, pageId))
            assertEquals(listOf(board.id to pageId), exporter.calls)

            val ioFailure = IllegalStateException("Disk full")
            exporter.failNextWith(ioFailure)
            assertEquals(ioFailure, useCase(board.id, pageId).exceptionOrNull())

            assertIs<IllegalArgumentException>(useCase(BoardId("b_missing"), pageId).exceptionOrNull())
            assertIs<IllegalArgumentException>(useCase(board.id, PageId("p_missing")).exceptionOrNull())

            val corruptUseCase = ExportPageImageUseCase(corruptRepository(h, board.id), exporter)
            assertIs<CorruptOpLogException>(corruptUseCase(board.id, pageId).exceptionOrNull())
        }

    @Test
    fun `setPageTitle trims, clears, suppresses no-ops, rejects invalid or corrupt, and undoes cleanly`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id
        val writesAfterCreate = h.repository.writeCount

        // Blank / null on untitled page is a no-op.
        assertNull(h.setPageTitle(board.id, pageId, null))
        assertNull(h.setPageTitle(board.id, pageId, "   \t  "))
        assertEquals(writesAfterCreate, h.repository.writeCount)
        assertEquals(0, h.teacherIds.generationCount)

        // Setting trims whitespace and emits 1.4 ungrouped teacher op.
        val setOp = assertIs<CanvasOp.SetPageTitle>(h.setPageTitle(board.id, pageId, "  Quadratic Formula  "))
        assertEquals(CanvasOp.SCHEMA_VERSION_1_4, setOp.schemaVersion)
        assertNull(setOp.groupId)
        assertEquals("Quadratic Formula", setOp.title)
        assertEquals(h.teacherAuthor(), setOp.author)
        assertEquals("Quadratic Formula", h.page(board.id, pageId).title)

        // Repeating normalized title suppresses append.
        val writesAfterSet = h.repository.writeCount
        assertNull(h.setPageTitle(board.id, pageId, "Quadratic Formula"))
        assertNull(h.setPageTitle(board.id, pageId, " Quadratic Formula "))
        assertEquals(writesAfterSet, h.repository.writeCount)

        // Invalid titles are rejected before writing; 80-code-point emoji title succeeds.
        val emojiTitle = "📘".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS)
        val emojiOp = assertIs<CanvasOp.SetPageTitle>(h.setPageTitle(board.id, pageId, emojiTitle))
        assertEquals(emojiTitle, emojiOp.title)
        val writesAfterEmoji = h.repository.writeCount
        assertFailsWith<IllegalArgumentException> { h.setPageTitle(board.id, pageId, "Line 1\nLine 2") }
        assertFailsWith<IllegalArgumentException> { h.setPageTitle(board.id, pageId, "a".repeat(81)) }
        assertFailsWith<IllegalArgumentException> { h.setPageTitle(board.id, pageId, "bad\u0000title") }
        assertEquals(writesAfterEmoji, h.repository.writeCount)

        // Clearing emits 1.4 op with title = null; undo/redo restore both values.
        val clearOp = assertIs<CanvasOp.SetPageTitle>(h.setPageTitle(board.id, pageId, "   "))
        assertNull(clearOp.title)
        assertNull(h.page(board.id, pageId).title)

        val undoClear = assertIs<CanvasOp.SetPageTitle>(h.undo(board.id))
        assertEquals(clearOp.opId, undoClear.revertsOpId)
        assertEquals(emojiTitle, h.page(board.id, pageId).title)
        assertIs<CanvasOp.SetPageTitle>(h.undo(board.id))
        assertEquals("Quadratic Formula", h.page(board.id, pageId).title)
        val undoSet = assertIs<CanvasOp.SetPageTitle>(h.undo(board.id))
        assertEquals(setOp.opId, undoSet.revertsOpId)
        assertNull(h.page(board.id, pageId).title)
        assertIs<CanvasOp.SetPageTitle>(h.redo(board.id))
        assertEquals("Quadratic Formula", h.page(board.id, pageId).title)

        // Missing board/page and corrupt log rejection.
        assertFailsWith<IllegalArgumentException> { h.setPageTitle(BoardId("b_missing"), pageId, "Title") }
        assertFailsWith<IllegalArgumentException> { h.setPageTitle(board.id, PageId("p_missing"), "Title") }
        val corruptRepo = corruptRepository(h, board.id)
        val corruptUseCase = SetPageTitleUseCase(corruptRepo, corruptRepo, h.teacherIds, h.ids, h.clock)
        assertFailsWith<CorruptOpLogException> { corruptUseCase(board.id, pageId, "Title") }
    }

    @Test
    fun `moveElements handles single 1_0, multi 1_1 group clamping, zero-delta skip, undo and corrupt log`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id
        val s1 = h.stroke(x = 100.0, y = 200.0, w = 50.0, h = 40.0)
        val s2 = h.stroke(x = 1520.0, y = 830.0, w = 60.0, h = 50.0)
        h.addStroke(board.id, pageId, listOf(s1, s2))

        // Single move emits ungrouped 1.0 update_element preserving pressure/time.
        val singleOps = h.moveElements(board.id, pageId, listOf(s1.id), dx = 10.0, dy = -20.0)
        val singleOp = singleOps.single()
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleOp.schemaVersion)
        assertNull(singleOp.groupId)
        assertEquals(Bounds(110.0, 180.0, 50.0, 40.0), singleOp.changes.bounds)
        assertEquals(s1.points.map { it.p }, singleOp.changes.points?.map { it.p })
        assertEquals(s1.points.map { it.t }, singleOp.changes.points?.map { it.t })

        // Multi move clamps combined bounds against 1600x900 page edges (only +20, +20 room left).
        val groupOps = h.moveElements(board.id, pageId, listOf(s2.id, s1.id, s1.id), dx = 100.0, dy = 80.0)
        assertEquals(listOf(s1.id, s2.id), groupOps.map { it.elementId })
        val groupId = assertNotNull(groupOps.first().groupId)
        assertTrue(groupOps.all { it.groupId == groupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertEquals(Bounds(130.0, 200.0, 50.0, 40.0), groupOps[0].changes.bounds)
        assertEquals(Bounds(1540.0, 850.0, 60.0, 50.0), groupOps[1].changes.bounds)

        // Pushing further past bottom-right edge clamps to (0.0, 0.0) and skips writing.
        val writesBeforeNoOp = h.repository.writeCount
        assertEquals(emptyList(), h.moveElements(board.id, pageId, listOf(s1.id, s2.id), dx = 50.0, dy = 50.0))
        assertEquals(emptyList(), h.moveElements(board.id, pageId, emptyList(), dx = 5.0, dy = 5.0))
        assertEquals(writesBeforeNoOp, h.repository.writeCount)

        // Single undo reverts both strokes in the move group together.
        val undoOps = h.undo.undoGroup(board.id)
        assertEquals(2, undoOps.size)
        assertEquals(Bounds(110.0, 180.0, 50.0, 40.0), h.strokeOnPage(board.id, pageId, s1.id).bounds)
        assertEquals(Bounds(1520.0, 830.0, 60.0, 50.0), h.strokeOnPage(board.id, pageId, s2.id).bounds)

        // Reject non-finite deltas, missing board/page, and corrupt op log.
        assertFailsWith<IllegalArgumentException> {
            h.moveElements(board.id, pageId, listOf(s1.id), dx = Double.NaN, dy = 0.0)
        }
        assertFailsWith<IllegalArgumentException> {
            h.moveElements(BoardId("b_missing"), pageId, listOf(s1.id), dx = 1.0, dy = 1.0)
        }
        assertFailsWith<IllegalArgumentException> {
            h.moveElements(board.id, PageId("p_missing"), listOf(s1.id), dx = 1.0, dy = 1.0)
        }
        val corruptRepo = corruptRepository(h, board.id)
        val corruptMove = MoveElementsUseCase(corruptRepo, corruptRepo, h.teacherIds, h.ids, h.clock)
        assertFailsWith<CorruptOpLogException> { corruptMove(board.id, pageId, listOf(s1.id), 1.0, 1.0) }
    }

    @Test
    fun `duplicateElements handles stacking order, 1_0 vs 1_1 group, edge flip, undo and failures`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id
        val s1 = h.stroke(x = 100.0, y = 100.0, w = 40.0, h = 30.0)
        val s2 = h.stroke(x = 180.0, y = 140.0, w = 40.0, h = 30.0)
        val edge = h.stroke(x = 1550.0, y = 860.0, w = 40.0, h = 30.0)
        h.addStroke(board.id, pageId, listOf(s1, s2, edge))

        // Empty or unmatched selection returns empty success without writes.
        val writesBeforeEmpty = h.repository.writeCount
        assertEquals(Result.success(emptyList()), h.duplicateElements(board.id, pageId, emptyList()))
        assertEquals(Result.success(emptyList()), h.duplicateElements(board.id, pageId, listOf(ElementId("e_nope"))))
        assertEquals(writesBeforeEmpty, h.repository.writeCount)

        // Single near bottom-right edge flips offset to (-24, -24) and emits ungrouped 1.0 add_element.
        val edgeCopyId = h.duplicateElements(board.id, pageId, listOf(edge.id)).getOrThrow().single()
        assertNotEquals(edge.id, edgeCopyId)
        val edgeAddOp = h.repository.getOps(board.id).filterIsInstance<CanvasOp.AddElement>()
            .first { it.element.id == edgeCopyId }
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, edgeAddOp.schemaVersion)
        assertNull(edgeAddOp.groupId)
        val offset = StrokeTransform.duplicateOffset(edge.bounds)
        assertEquals(
            Bounds(edge.bounds.x + offset.dx, edge.bounds.y + offset.dy, edge.bounds.w, edge.bounds.h),
            h.strokeOnPage(board.id, pageId, edgeCopyId).bounds,
        )

        // Multi duplicate preserves stacking order despite reversed input and emits one 1.1 group.
        val copyIds = h.duplicateElements(board.id, pageId, listOf(s2.id, s1.id)).getOrThrow()
        assertEquals(2, copyIds.size)
        val addOps = h.repository.getOps(board.id).filterIsInstance<CanvasOp.AddElement>()
            .filter { it.element.id in copyIds }
        val groupId = assertNotNull(addOps.first().groupId)
        assertTrue(addOps.all { it.groupId == groupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertEquals(Bounds(124.0, 124.0, 40.0, 30.0), h.strokeOnPage(board.id, pageId, copyIds[0]).bounds)
        assertEquals(Bounds(204.0, 164.0, 40.0, 30.0), h.strokeOnPage(board.id, pageId, copyIds[1]).bounds)

        // Undo removes both copies in one step; redo restores them.
        assertEquals(2, h.undo.undoGroup(board.id).size)
        assertTrue(h.page(board.id, pageId).elements.none { it.id in copyIds })
        assertEquals(2, h.redo.redoGroup(board.id).size)
        assertTrue(copyIds.all { id -> h.page(board.id, pageId).elements.any { it.id == id } })

        // Missing board/page and corrupt log return Result.failure.
        assertIs<IllegalArgumentException>(
            h.duplicateElements(BoardId("b_missing"), pageId, listOf(s1.id)).exceptionOrNull(),
        )
        assertIs<IllegalArgumentException>(
            h.duplicateElements(board.id, PageId("p_missing"), listOf(s1.id)).exceptionOrNull(),
        )
        val corruptRepo = corruptRepository(h, board.id)
        val corruptDup = DuplicateElementsUseCase(corruptRepo, corruptRepo, h.teacherIds, h.ids, h.clock)
        assertIs<CorruptOpLogException>(corruptDup(board.id, pageId, listOf(s1.id)).exceptionOrNull())
    }

    @Test
    fun `deleteElements emits single 1_0, top-down 1_1 group restoring stacking order, and rejects corrupt log`() =
        runTest {
            val h = Harness(testScheduler)
            val board = h.createBoard()
            val pageId = board.pages.single().id
            val (s1, s2, s3) = List(3) { i -> h.stroke(x = 50.0 * (i + 1), y = 60.0, w = 20.0, h = 20.0) }
            h.addStroke(board.id, pageId, listOf(s1, s2, s3))

            // Empty / unmatched returns empty list without writes.
            val writesBeforeNoOp = h.repository.writeCount
            assertEquals(emptyList(), h.deleteElements(board.id, pageId, emptyList()))
            assertEquals(emptyList(), h.deleteElements(board.id, pageId, listOf(ElementId("e_missing"))))
            assertEquals(writesBeforeNoOp, h.repository.writeCount)

            // Single delete emits 1.0 ungrouped remove_element.
            val singleDelete = h.deleteElements(board.id, pageId, listOf(s2.id)).single()
            assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleDelete.schemaVersion)
            assertNull(singleDelete.groupId)
            assertEquals(listOf(s1.id, s3.id), h.page(board.id, pageId).elements.map { it.id })
            h.undo(board.id)
            assertEquals(listOf(s1.id, s2.id, s3.id), h.page(board.id, pageId).elements.map { it.id })

            // Multi delete emits one atomic 1.1 group top-down and undo restores exact stacking order.
            val deleteOps = h.deleteElements(board.id, pageId, listOf(s1.id, s3.id, s1.id))
            assertEquals(listOf(s3.id, s1.id), deleteOps.map { it.elementId })
            val groupId = assertNotNull(deleteOps.first().groupId)
            assertTrue(deleteOps.all { it.groupId == groupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
            assertEquals(listOf(s2.id), h.page(board.id, pageId).elements.map { it.id })

            assertEquals(2, h.undo.undoGroup(board.id).size)
            assertEquals(listOf(s1.id, s2.id, s3.id), h.page(board.id, pageId).elements.map { it.id })

            assertFailsWith<IllegalArgumentException> {
                h.deleteElements(BoardId("b_missing"), pageId, listOf(s1.id))
            }
            assertFailsWith<IllegalArgumentException> {
                h.deleteElements(board.id, PageId("p_missing"), listOf(s1.id))
            }
            val corruptRepo = corruptRepository(h, board.id)
            val corruptDelete = DeleteElementsUseCase(corruptRepo, corruptRepo, h.teacherIds, h.ids, h.clock)
            assertFailsWith<CorruptOpLogException> { corruptDelete(board.id, pageId, listOf(s1.id)) }
        }

    private suspend fun corruptRepository(h: Harness, boardId: BoardId): FakeBoardRepository = FakeBoardRepository(
        initialOps = h.repository.getOps(boardId),
        projector = { id, _ -> throw CorruptOpLogException(id, "Simulated corrupt op log") },
    )

    private class TestBoardImageExporter : BoardImageExporter {
        val calls = mutableListOf<Pair<BoardId, PageId>>()
        var nextImage: ExportedImage = ExportedImage(
            uri = "content://com.advik.whiteboard.fileprovider/exports/page_1.png",
            displayName = "page_1.png",
            sizeBytes = 2048L,
        )
        private var pendingFailure: Throwable? = null

        override suspend fun exportPagePng(boardId: BoardId, pageId: PageId): Result<ExportedImage> {
            calls += boardId to pageId
            pendingFailure?.let {
                pendingFailure = null
                return Result.failure(it)
            }
            return Result.success(nextImage)
        }

        fun failNextWith(error: Throwable) {
            pendingFailure = error
        }
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock(Instant.parse("2026-12-23T12:00:00Z"))
        val ids = FakeIdGenerator()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val dispatchers = FakeDispatcherProvider(scheduler)
        val createBoard = CreateBoardUseCase(repository, FakeBoardTitleFormatter(), ids, clock)
        val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        val setPageTitle = SetPageTitleUseCase(repository, repository, teacherIds, ids, clock)
        val moveElements = MoveElementsUseCase(repository, repository, teacherIds, ids, clock)
        val duplicateElements = DuplicateElementsUseCase(repository, repository, teacherIds, ids, clock)
        val deleteElements = DeleteElementsUseCase(repository, repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)

        suspend fun teacherAuthor() = Author.Teacher(teacherIds.getOrCreateTeacherId())

        suspend fun page(boardId: BoardId, pageId: PageId): Page =
            requireNotNull(repository.getBoard(boardId)?.pages?.find { it.id == pageId })

        suspend fun strokeOnPage(boardId: BoardId, pageId: PageId, elementId: ElementId): Element.Stroke =
            page(boardId, pageId).elements.filterIsInstance<Element.Stroke>().first { it.id == elementId }

        fun stroke(x: Double, y: Double, w: Double, h: Double): Element.Stroke = Element.Stroke(
            id = ids.nextElementId(),
            bounds = Bounds(x, y, w, h),
            brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
            points = listOf(StrokePoint(x, y, 0.4, 0L), StrokePoint(x + w, y + h, 0.7, 16L)),
        )
    }
}
