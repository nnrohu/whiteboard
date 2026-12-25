package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class RotationAndPdfOptionsTest {
    @Test
    fun `first rotation uses grouped remove and add with single-step undo then updates in place`() = runTest {
        val boardId = BoardId("b_01J9ZROTATION000000000000")
        val pageId = PageId("p_01J9ZPAGE0000000000000001")
        val shapeId = ElementId("e_01J9ZSHAPE000000000000001")
        val topShapeId = ElementId("e_01J9ZSHAPE000000000000002")
        val repo = InMemoryRotationRepo(boardId)
        val ids = TestRotationIds()
        val teacher = TestTeacherId()
        val clock = FixedRotationClock(Instant.fromEpochMilliseconds(1_700_000_000_000L))
        seedTwoShapes(repo, boardId, pageId, shapeId, topShapeId, ids, teacher, clock)

        val useCase = RotateSelectionUseCase(repo, repo, teacher, ids, clock)
        val firstRotated = useCase.rotateBy(boardId, pageId, shapeId, 15.0).getOrThrow()
        assertNotNull(firstRotated)
        assertNotEquals(shapeId, firstRotated.id)
        assertEquals(15.0, firstRotated.rotation)
        val groupOps = repo.ops.takeLast(2)
        assertTrue(groupOps.all { it.groupId != null })
        assertEquals(groupOps.first().groupId, groupOps.last().groupId)

        val beforeCount = repo.ops.size
        val secondRotated = useCase.rotateBy(boardId, pageId, firstRotated.id, 90.0).getOrThrow()
        assertEquals(firstRotated.id, secondRotated?.id)
        assertEquals(105.0, secondRotated?.rotation)
        assertEquals(beforeCount + 1, repo.ops.size)
        assertTrue(repo.ops.last() is CanvasOp.UpdateElement)

        val reset = useCase.resetRotation(boardId, pageId, secondRotated!!.id).getOrThrow()
        assertEquals(0.0, reset?.rotation)

        val undo = UndoUseCase(repo, repo, ids, TestRotationDispatchers, clock)
        undo.undoGroup(boardId)
        assertEquals(105.0, elementRotation(repo, boardId, firstRotated.id))
        undo.undoGroup(boardId)
        assertEquals(15.0, elementRotation(repo, boardId, firstRotated.id))
        undo.undoGroup(boardId)
        val restored = repo.getBoard(boardId)!!.pages.single().elements
        assertEquals(listOf(shapeId, topShapeId), restored.map { it.id })
        assertNull(restored.first().rotation)
    }

    @Test
    fun `export pdf with options validates current page and forwards flags`() = runTest {
        val boardId = BoardId("b_01J9ZPDFOPT00000000000000")
        val page1 = PageId("p_01J9ZPAGE0000000000000001")
        val missingPage = PageId("p_01J9ZPAGE0000000000000099")
        val repo = InMemoryRotationRepo(boardId)
        val ids = TestRotationIds()
        repo.append(
            CanvasOp.CreatePage(
                opId = ids.nextOpId(),
                boardId = boardId,
                pageId = page1,
                author = Author.System(SystemReason.MIGRATION),
                page = PageSpec(index = 0, background = PageBackground.PLAIN),
                createdAt = Instant.fromEpochMilliseconds(1_700_000_000_000L),
            ),
        )
        var captured: PdfExportOptions? = null
        val useCase = ExportBoardPdfWithOptionsUseCase(repo) { _, options ->
            captured = options
            ExportedPdf("out.pdf", 1, 512L, "content://share/out.pdf")
        }
        val expected = PdfExportOptions(
            scope = PdfExportScope.CURRENT_PAGE,
            includeTitleHeader = false,
            includePageNumbers = true,
            currentPageId = page1,
        )
        val result = useCase(boardId, expected)
        assertEquals(1, result.pageCount)
        assertEquals(expected, captured)

        assertFailsWith<IllegalArgumentException> {
            useCase(boardId, PdfExportOptions(scope = PdfExportScope.CURRENT_PAGE, currentPageId = missingPage))
        }
    }

    private suspend fun elementRotation(repo: InMemoryRotationRepo, boardId: BoardId, id: ElementId): Double? =
        repo.getBoard(boardId)?.pages?.single()?.elements?.find { it.id == id }?.rotation

    @Suppress("LongParameterList")
    private suspend fun seedTwoShapes(
        repo: InMemoryRotationRepo,
        boardId: BoardId,
        pageId: PageId,
        shapeId: ElementId,
        topShapeId: ElementId,
        ids: IdGenerator,
        teacher: TeacherIdProvider,
        clock: Clock,
    ) {
        val author = Author.Teacher(teacher.getOrCreateTeacherId())
        repo.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = Author.System(SystemReason.MIGRATION),
                    page = PageSpec(index = 0, background = PageBackground.PLAIN),
                    createdAt = clock.now(),
                ),
                CanvasOp.AddElement(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    element = Element.Shape(
                        id = shapeId,
                        bounds = Bounds(100.0, 100.0, 200.0, 120.0),
                        shape = ShapeKind.RECTANGLE,
                        style = ShapeStyle(stroke = ColorToken("ink.default")),
                    ),
                    createdAt = clock.now(),
                ),
                CanvasOp.AddElement(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    element = Element.Shape(
                        id = topShapeId,
                        bounds = Bounds(400.0, 100.0, 100.0, 100.0),
                        shape = ShapeKind.ELLIPSE,
                        style = ShapeStyle(stroke = ColorToken("ink.default")),
                    ),
                    createdAt = clock.now(),
                ),
            ),
        )
    }

    private object TestRotationDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private class FixedRotationClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }

    private class TestTeacherId : TeacherIdProvider {
        private val userId = UserId("u_01J9ZTEACHER00000000000001")
        override suspend fun getOrCreateTeacherId(): UserId = userId
    }

    private class TestRotationIds : IdGenerator {
        private val ulid = UlidGenerator(
            FixedRotationClock(Instant.fromEpochMilliseconds(1_700_000_000_000L)),
            Random(42),
        )
        override fun nextOpId(): OpId = ulid.nextOpId()
        override fun nextBoardId(): BoardId = ulid.nextBoardId()
        override fun nextPageId(): PageId = ulid.nextPageId()
        override fun nextElementId(): ElementId = ulid.nextElementId()
        override fun nextGroupId(): GroupId = ulid.nextGroupId()
        override fun nextAssetId(): AssetId = AssetId("a_01J9ZASSET000000000000001")
        override fun nextUserId(): UserId = ulid.nextUserId()
        override fun nextRunId(): RunId = ulid.nextRunId()
    }

    private class InMemoryRotationRepo(private val boardId: BoardId) :
        BoardReader,
        OpLogReader,
        OpLogWriter {
        val ops = mutableListOf<CanvasOp>()
        private val state = MutableStateFlow<List<CanvasOp>>(emptyList())

        override fun observeBoardIds(): Flow<List<BoardId>> =
            state.map { if (it.isEmpty()) emptyList() else listOf(boardId) }

        override suspend fun getBoard(boardId: BoardId): Board? =
            if (boardId == this.boardId && ops.isNotEmpty()) UndoRedoHistory.rebuild(boardId, ops).board else null

        override fun observeBoard(boardId: BoardId): Flow<Board?> = state.map { list ->
            if (boardId == this.boardId && list.isNotEmpty()) UndoRedoHistory.rebuild(boardId, list).board else null
        }

        override suspend fun getOps(boardId: BoardId): List<CanvasOp> =
            if (boardId == this.boardId) ops.toList() else emptyList()

        override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = state.asStateFlow()

        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))

        override suspend fun appendAll(ops: List<CanvasOp>) {
            UndoRedoHistory.validateAppendAll(boardId, this.ops, ops)
            this.ops += ops
            state.value = this.ops.toList()
        }
    }
}
