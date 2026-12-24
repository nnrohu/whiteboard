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
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class BetaPolishUseCasesTest {
    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-24T10:00:00Z")
    }

    @Test
    fun `every board template creates expected pages backgrounds titles and system ops`() = runTest {
        val ids = SequentialIds()
        val store = InMemoryOpStore()
        val useCase = CreateBoardFromTemplateUseCase(store, ids, fixedClock)

        BoardTemplate.entries.forEach { template ->
            val created = useCase(template)
            assertEquals(template.defaultTitle, created.title)
            assertEquals(template.pages.size, created.pages.size)
            template.pages.forEachIndexed { idx, spec ->
                assertEquals(spec.background, created.pages[idx].background)
                assertEquals(spec.title, created.pages[idx].title)
            }
            val boardOps = store.ops.filter { it.boardId == created.id }
            assertEquals(template.pages.size + 1, boardOps.size)
            assertTrue(boardOps.all { it.author == Author.System(SystemReason.TEMPLATE) })
            assertEquals(CanvasOp.SCHEMA_VERSION_1_2, boardOps.last().schemaVersion)
        }
    }

    @Test
    fun `duplicate board remaps all ids reuses asset ids and truncates long title safely`() = runTest {
        val ids = SequentialIds()
        val sharedAsset = AssetId("a_01J9ZQ4X7M2K8B3N5P6R7S8T9V")
        val longTitle = "A".repeat(79) + "😀"
        val sourceId = BoardId("b_01J9ZQ4X7M2K8B3N5P6R7S0001")
        val sourcePage = Page(
            id = PageId("p_01J9ZQ4X7M2K8B3N5P6R7S0002"),
            background = PageBackground.GRID,
            title = "Diagram",
            elements = listOf(
                Element.Shape(
                    id = ElementId("e_01J9ZQ4X7M2K8B3N5P6R7S0003"),
                    bounds = Bounds(10.0, 10.0, 100.0, 80.0),
                    shape = ShapeKind.RECTANGLE,
                    style = ShapeStyle(stroke = ColorToken("ink.blue")),
                ),
                Element.Image(
                    id = ElementId("e_01J9ZQ4X7M2K8B3N5P6R7S0004"),
                    bounds = Bounds(20.0, 20.0, 200.0, 150.0),
                    assetId = sharedAsset,
                    alt = "Cell diagram",
                ),
            ),
        )
        val sourceBoard = Board(id = sourceId, pages = listOf(sourcePage), title = longTitle)
        val store = InMemoryOpStore(boards = mapOf(sourceId to sourceBoard))
        val useCase = DuplicateBoardUseCase(store, store, ids, fixedClock)

        val copy = requireNotNull(useCase(sourceId))
        assertNotEquals(sourceId, copy.id)
        val copyTitle = requireNotNull(copy.title)
        assertTrue(copyTitle.endsWith(" copy"))
        assertTrue(copyTitle.codePointCount(0, copyTitle.length) <= CanvasOp.BOARD_TITLE_MAX_CODE_POINTS)

        val clonedPage = copy.pages.single()
        assertNotEquals(sourcePage.id, clonedPage.id)
        assertEquals(PageBackground.GRID, clonedPage.background)
        assertEquals("Diagram", clonedPage.title)
        assertEquals(2, clonedPage.elements.size)
        assertNotEquals(sourcePage.elements[0].id, clonedPage.elements[0].id)
        assertNotEquals(sourcePage.elements[1].id, clonedPage.elements[1].id)
        assertEquals(sharedAsset, (clonedPage.elements[1] as Element.Image).assetId)

        assertNull(useCase(BoardId("b_01J9ZQ4X7M2K8B3N5P6R7S9999")))
    }

    @Test
    fun `duplicate board returns null for empty board without writing`() = runTest {
        val ids = SequentialIds()
        val emptyBoardId = BoardId("b_01J9ZQ4X7M2K8B3N5P6R7S0010")
        val store = InMemoryOpStore(boards = mapOf(emptyBoardId to Board(emptyBoardId, emptyList())))
        val useCase = DuplicateBoardUseCase(store, store, ids, fixedClock)

        assertNull(useCase(emptyBoardId))
        assertTrue(store.ops.isEmpty())
    }

    private class InMemoryOpStore(private val boards: Map<BoardId, Board> = emptyMap()) :
        BoardReader,
        OpLogWriter {
        val ops = mutableListOf<CanvasOp>()

        override fun observeBoardIds(): Flow<List<BoardId>> = emptyFlow()

        override fun observeBoard(boardId: BoardId): Flow<Board?> = emptyFlow()

        override suspend fun getBoard(boardId: BoardId): Board? = boards[boardId]

        override suspend fun append(op: CanvasOp) {
            ops += op
        }

        override suspend fun appendAll(ops: List<CanvasOp>) {
            this.ops += ops
        }
    }

    private class SequentialIds : IdGenerator {
        private var counter = 100

        private fun suffix(): String = (counter++).toString().padStart(4, '0')

        override fun nextOpId(): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextGroupId(): GroupId = GroupId("g_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextBoardId(): BoardId = BoardId("b_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextPageId(): PageId = PageId("p_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextElementId(): ElementId = ElementId("e_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextUserId(): UserId = UserId("u_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")

        override fun nextRunId(): RunId = RunId("run_01J9ZQ4X7M2K8B3N5P6R7S${suffix()}")
    }
}
