package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class TeachingElementsUseCasesTest {
    @Test
    fun `addShape, addText, and updateText emit valid ops and suppress no-op edits`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id

        val shapeOp = h.addShape(
            boardId = board.id,
            pageId = pageId,
            shape = ShapeKind.TRIANGLE,
            bounds = Bounds(100.0, 100.0, 160.0, 140.0),
            strokeColor = ColorToken("ink.blue"),
            fillColor = ColorToken("ink.blue"),
        )
        val shape = assertIs<Element.Shape>(shapeOp.element)
        assertEquals(DEFAULT_SHAPE_STROKE_WIDTH, shape.style.strokeWidth)
        assertEquals(ColorToken("ink.blue"), shape.style.fill)

        val textOp = h.addText(
            boardId = board.id,
            pageId = pageId,
            bounds = Bounds(300.0, 120.0, 240.0, 80.0),
            rawText = "  नमस्ते कक्षा  ",
            font = TextFont.HAND,
            color = ColorToken("ink.default"),
        )
        val text = assertIs<Element.Text>(textOp.element)
        assertEquals("नमस्ते कक्षा", text.text)
        assertEquals(DEFAULT_TEXT_FONT_SIZE, text.style.size)

        assertNull(h.updateText(board.id, pageId, text.id, "नमस्ते कक्षा", text.style))
        val nextStyle = TextStyle(TextFont.PRINT, ColorToken("ink.red"), size = 48.0)
        val updated = assertIs<CanvasOp.UpdateElement>(
            h.updateText(board.id, pageId, text.id, "Updated", nextStyle),
        )
        assertEquals("Updated", updated.changes.text)
        assertEquals(nextStyle, updated.changes.style)

        assertFailsWith<IllegalArgumentException> {
            h.addText(board.id, pageId, Bounds(0.0, 0.0, 50.0, 40.0), "   ", color = ColorToken("ink.default"))
        }
    }

    @Test
    fun `addEquation and updateEquation validate latex, suppress no-op edits, and support editing`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id

        val eqOp = h.addEquation(
            boardId = board.id,
            pageId = pageId,
            bounds = Bounds(200.0, 200.0, 320.0, 96.0),
            rawLatex = """  \frac{a}{b}  """,
            color = ColorToken("ink.blue"),
        )
        val eq = assertIs<Element.Equation>(eqOp.element)
        assertEquals("""\frac{a}{b}""", eq.latex)
        assertEquals(DEFAULT_EQUATION_SIZE, eq.style.size)

        assertNull(h.updateEquation(board.id, pageId, eq.id, """\frac{a}{b}""", eq.style))
        val nextStyle = TextStyle(TextFont.PRINT, ColorToken("ink.red"), size = 60.0)
        val updated = assertIs<CanvasOp.UpdateElement>(
            h.updateEquation(board.id, pageId, eq.id, "E = mc^2", nextStyle),
        )
        assertEquals("E = mc^2", updated.changes.latex)
        assertEquals(nextStyle, updated.changes.style)

        assertFailsWith<IllegalArgumentException> {
            h.addEquation(board.id, pageId, Bounds(0.0, 0.0, 100.0, 60.0), "   ", color = ColorToken("ink.default"))
        }
        assertFailsWith<IllegalArgumentException> {
            h.addEquation(
                board.id,
                pageId,
                Bounds(0.0, 0.0, 100.0, 60.0),
                "x".repeat(Element.Equation.MAX_LENGTH + 1),
                color = ColorToken("ink.default"),
            )
        }

        val moveOps = h.moveElements(board.id, pageId, listOf(eq.id), 20.0, 10.0)
        assertEquals(1, moveOps.size)
        val resizeOps = h.resizeElements(
            board.id,
            pageId,
            listOf(eq.id),
            Bounds(220.0, 210.0, 320.0, 96.0),
            Bounds(220.0, 210.0, 640.0, 192.0),
        )
        assertEquals(1, resizeOps.size)
    }

    @Test
    fun `insertImage stores PNG, cleans up on append failure, and updateImageAlt validates alt`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

        assertIs<IllegalArgumentException>(
            h.insertImage(board.id, pageId, Bounds(10.0, 10.0, 200.0, 150.0), pngBytes, "   ").exceptionOrNull(),
        )
        assertTrue(h.assets.bytes.isEmpty())

        val op = h.insertImage(board.id, pageId, Bounds(20.0, 20.0, 200.0, 150.0), pngBytes, "  Cell diagram  ")
            .getOrThrow()
        val image = assertIs<Element.Image>(op.element)
        assertEquals("Cell diagram", image.alt)
        assertTrue(h.assets.bytes.containsKey(image.assetId))

        assertNull(h.updateImageAlt(board.id, pageId, image.id, "Cell diagram"))
        val altOp = assertIs<CanvasOp.UpdateElement>(h.updateImageAlt(board.id, pageId, image.id, "Plant cell"))
        assertEquals("Plant cell", altOp.changes.alt)

        val failingWriter = object : OpLogWriter by h.repository {
            override suspend fun append(op: CanvasOp): Unit = throw InvalidCanvasOpException("Rejected write")
        }
        val failingInsert = InsertImageUseCase(
            h.repository,
            failingWriter,
            h.assets,
            h.teacherIds,
            h.ids,
            h.clock,
        )
        val failedResult = failingInsert(board.id, pageId, Bounds(0.0, 0.0, 100.0, 100.0), pngBytes, "Retry")
        assertIs<InvalidCanvasOpException>(failedResult.exceptionOrNull())
        assertEquals(setOf(image.assetId), h.assets.bytes.keys)
    }

    @Test
    fun `mixed move, duplicate, resize, delete, and reorderPages work with undo and redo`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val p1 = board.pages.single().id
        val p2 = h.addPage(board.id, afterPageId = p1).pageId

        val shape = h.addShape(
            board.id,
            p1,
            ShapeKind.RECTANGLE,
            Bounds(100.0, 100.0, 120.0, 80.0),
            ColorToken("ink.default"),
        ).element
        val text = h.addText(
            board.id,
            p1,
            Bounds(120.0, 200.0, 140.0, 50.0),
            "Label",
            color = ColorToken("ink.blue"),
        ).element
        val image = h.insertImage(
            board.id,
            p1,
            Bounds(300.0, 100.0, 200.0, 100.0),
            byteArrayOf(1, 2, 3),
            "Diagram",
        ).getOrThrow().element

        val ids = listOf(shape.id, text.id, image.id)
        val moveOps = h.moveElements(board.id, p1, ids, 20.0, 10.0)
        assertEquals(3, moveOps.size)
        assertNotNull(moveOps.first().groupId)

        val dupIds = h.duplicateElements(board.id, p1, ids).getOrThrow()
        assertEquals(3, dupIds.size)

        val from = Bounds(120.0, 110.0, 400.0, 150.0)
        val to = Bounds(120.0, 110.0, 800.0, 300.0)
        val resizeOps = h.resizeElements(board.id, p1, ids, from, to)
        assertEquals(3, resizeOps.size)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_1, resizeOps.first().schemaVersion)
        assertEquals(emptyList(), h.resizeElements(board.id, p1, ids, from, from))

        assertEquals(3, h.deleteElements(board.id, p1, dupIds).size)

        assertNull(h.reorderPages(board.id, listOf(p1, p2)))
        val reorderOp = assertIs<CanvasOp.ReorderPages>(h.reorderPages(board.id, listOf(p2, p1)))
        assertEquals(listOf(p2, p1), h.repository.getBoard(board.id)!!.pages.map(Page::id))
        assertEquals(reorderOp.opId, h.undo(board.id)!!.revertsOpId)
        assertEquals(listOf(p1, p2), h.repository.getBoard(board.id)!!.pages.map(Page::id))
        h.redo(board.id)
        assertEquals(listOf(p2, p1), h.repository.getBoard(board.id)!!.pages.map(Page::id))
    }

    private class MemoryAssetStore : LocalImageAssetStore {
        val bytes = linkedMapOf<AssetId, ByteArray>()

        override suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit> {
            bytes[assetId] = pngBytes.copyOf()
            return Result.success(Unit)
        }

        override suspend fun getPngBytes(assetId: AssetId): ByteArray? = bytes[assetId]?.copyOf()

        override suspend fun deleteAsset(assetId: AssetId) {
            bytes.remove(assetId)
        }

        override suspend fun listAssetIds(): Set<AssetId> = bytes.keys.toSet()

        override suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int {
            val stale = bytes.keys - referencedAssetIds
            stale.forEach(bytes::remove)
            return stale.size
        }
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock(Instant.parse("2026-12-23T12:00:00Z"))
        val ids = FakeIdGenerator()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val assets = MemoryAssetStore()
        val dispatchers = FakeDispatcherProvider(scheduler)
        val createBoard = CreateBoardUseCase(repository, FakeBoardTitleFormatter(), ids, clock)
        val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        val addShape = AddShapeUseCase(repository, repository, teacherIds, ids, clock)
        val addText = AddTextUseCase(repository, repository, teacherIds, ids, clock)
        val updateText = UpdateTextUseCase(repository, repository, teacherIds, ids, clock)
        val addEquation = AddEquationUseCase(repository, repository, teacherIds, ids, clock)
        val updateEquation = UpdateEquationUseCase(repository, repository, teacherIds, ids, clock)
        val insertImage = InsertImageUseCase(repository, repository, assets, teacherIds, ids, clock)
        val updateImageAlt = UpdateImageAltUseCase(repository, repository, teacherIds, ids, clock)
        val moveElements = MoveElementsUseCase(repository, repository, teacherIds, ids, clock)
        val duplicateElements = DuplicateElementsUseCase(repository, repository, teacherIds, ids, clock)
        val resizeElements = ResizeElementsUseCase(repository, repository, teacherIds, ids, clock)
        val deleteElements = DeleteElementsUseCase(repository, repository, teacherIds, ids, clock)
        val reorderPages = ReorderPagesUseCase(repository, repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
    }
}
