package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class PowerToolsUseCasesTest {
    private val t0 = Instant.parse("2026-12-24T09:00:00Z")
    private val fixedClock = object : Clock {
        override fun now(): Instant = t0
    }

    @Test
    fun `duplicate page clones elements reusing AssetId in one 1_1 group and truncates title`() = runTest {
        val h = Harness(fixedClock)
        val boardId = BoardId("b_dup")
        val p1 = PageId("p_1")
        val p2 = PageId("p_2")
        val longTitle = "A".repeat(80)
        val assetId = AssetId("a_diagram1")
        val img = Element.Image(ElementId("e_img"), Bounds(10.0, 10.0, 100.0, 100.0), assetId, "Diagram")
        val rect = Element.Shape(
            ElementId("e_rect"),
            Bounds(20.0, 20.0, 80.0, 60.0),
            ShapeKind.RECTANGLE,
            ShapeStyle(ColorToken("ink.blue")),
        )
        h.repo.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    h.ids.nextOpId(),
                    boardId,
                    p1,
                    Author.System(SystemReason.TEMPLATE),
                    PageSpec(0, PageBackground.GRID, longTitle),
                    t0,
                ),
                CanvasOp.CreatePage(
                    h.ids.nextOpId(),
                    boardId,
                    p2,
                    Author.System(SystemReason.TEMPLATE),
                    PageSpec(1, PageBackground.PLAIN),
                    t0,
                ),
                CanvasOp.AddElement(h.ids.nextOpId(), boardId, p1, h.teacher, img, t0),
                CanvasOp.AddElement(h.ids.nextOpId(), boardId, p1, h.teacher, rect, t0),
            ),
        )

        val ops = h.duplicatePage(boardId, p1)
        assertEquals(3, ops.size)
        val groupId = ops.first().groupId
        assertTrue(groupId != null && ops.all { it.groupId == groupId })
        assertTrue(ops.all { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })

        val createOp = assertIs<CanvasOp.CreatePage>(ops.first())
        assertEquals(1, createOp.page.index)
        assertEquals(PageBackground.GRID, createOp.page.background)
        assertEquals("A".repeat(75) + " copy", createOp.page.title)

        val board = h.repo.getBoard(boardId)!!
        assertEquals(listOf(p1, createOp.pageId, p2), board.pages.map { it.id })
        val cloned = board.pages[1].elements
        assertEquals(2, cloned.size)
        val clonedImg = assertIs<Element.Image>(cloned[0])
        assertNotEquals(img.id, clonedImg.id)
        assertEquals(assetId, clonedImg.assetId)
        assertNotEquals(rect.id, cloned[1].id)

        h.undo.undoGroup(boardId)
        assertEquals(listOf(p1, p2), h.repo.getBoard(boardId)!!.pages.map { it.id })
    }

    @Test
    fun `clear page removes top-down in one 1_1 group and skips empty pages`() = runTest {
        val h = Harness(fixedClock)
        val boardId = BoardId("b_clear")
        val p1 = PageId("p_1")
        val e1 = Element.Text(
            ElementId("e_1"),
            Bounds(0.0, 0.0, 100.0, 40.0),
            "First",
            TextStyle(TextFont.PRINT, ColorToken("ink.default"), 24.0),
        )
        val e2 = e1.copy(id = ElementId("e_2"), text = "Second")
        h.repo.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    h.ids.nextOpId(),
                    boardId,
                    p1,
                    Author.System(SystemReason.TEMPLATE),
                    PageSpec(0, PageBackground.PLAIN),
                    t0,
                ),
                CanvasOp.AddElement(h.ids.nextOpId(), boardId, p1, h.teacher, e1, t0),
                CanvasOp.AddElement(h.ids.nextOpId(), boardId, p1, h.teacher, e2, t0),
            ),
        )

        val cleared = h.clearPage(boardId, p1)
        assertEquals(listOf(e2.id, e1.id), cleared.map { it.elementId })
        assertTrue(cleared.all { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertTrue(h.repo.getBoard(boardId)!!.pages.single().elements.isEmpty())
        assertTrue(h.clearPage(boardId, p1).isEmpty())

        h.undo.undoGroup(boardId)
        assertEquals(listOf(e1.id, e2.id), h.repo.getBoard(boardId)!!.pages.single().elements.map { it.id })
    }

    @Test
    fun `reorder elements preserves relative order, skips no-ops, and rejects bad permutations`() = runTest {
        val h = Harness(fixedClock)
        val boardId = BoardId("b_zo")
        val p1 = PageId("p_1")
        val e1 = ElementId("e_1")
        val e2 = ElementId("e_2")
        val e3 = ElementId("e_3")
        h.repo.appendAll(
            listOf(
                CanvasOp.CreatePage(
                    h.ids.nextOpId(),
                    boardId,
                    p1,
                    Author.System(SystemReason.TEMPLATE),
                    PageSpec(0, PageBackground.PLAIN),
                    t0,
                ),
                addTextOp(h, boardId, p1, e1),
                addTextOp(h, boardId, p1, e2),
                addTextOp(h, boardId, p1, e3),
            ),
        )

        val frontOp = assertIs<CanvasOp.ReorderElements>(h.reorderElements.bringToFront(boardId, p1, setOf(e1, e2)))
        assertEquals(listOf(e3, e1, e2), frontOp.elementIds)
        assertNull(h.reorderElements.bringToFront(boardId, p1, setOf(e1, e2)))

        val backOp = assertIs<CanvasOp.ReorderElements>(h.reorderElements.sendToBack(boardId, p1, setOf(e2)))
        assertEquals(listOf(e2, e3, e1), backOp.elementIds)
        assertNull(h.reorderElements.sendToBack(boardId, p1, setOf(e2)))

        assertFailsWith<IllegalArgumentException> { h.reorderElements(boardId, p1, listOf(e1, e2)) }
        h.undo.undoGroup(boardId)
        assertEquals(listOf(e3, e1, e2), h.repo.getBoard(boardId)!!.pages.single().elements.map { it.id })
    }

    @Test
    fun `width preset use cases, backup guards, and duplicatePageTitle emoji boundary work`() = runTest {
        val h = Harness(fixedClock)
        h.updatePenWidth(PenWidthPreset.BOLD)
        h.updateHighlighterWidth(HighlighterWidthPreset.WIDE)
        assertEquals(PenWidthPreset.BOLD, h.settings.getSettings().penWidthPreset)
        assertEquals(HighlighterWidthPreset.WIDE, h.settings.getSettings().highlighterWidthPreset)

        val emojiTitle = "😀".repeat(80)
        val truncated = duplicatePageTitle(emojiTitle)
        assertEquals(80, truncated.codePointCount(0, truncated.length))
        assertTrue(truncated.endsWith(" copy"))

        val importFail = h.importBackup("   ")
        assertTrue(importFail.isFailure)
        assertTrue(h.importBackup("content://doc/1").isSuccess)
        assertTrue(h.exportBackup(BoardId("b_missing")).isFailure)
    }

    private fun addTextOp(h: Harness, boardId: BoardId, pageId: PageId, elementId: ElementId) = CanvasOp.AddElement(
        h.ids.nextOpId(),
        boardId,
        pageId,
        h.teacher,
        Element.Text(
            elementId,
            Bounds(10.0, 10.0, 100.0, 40.0),
            elementId.value,
            TextStyle(TextFont.PRINT, ColorToken("ink.default"), 24.0),
        ),
        t0,
    )

    private class Harness(clock: Clock) {
        val teacher = Author.Teacher(UserId("u_teacher"))
        val ids = SequentialIdGenerator()
        val repo = InMemoryRepo()
        val settings = InMemorySettings()
        val teacherProvider = object : TeacherIdProvider {
            override suspend fun getOrCreateTeacherId(): UserId = teacher.userId
        }
        val duplicatePage = DuplicatePageUseCase(repo, repo, teacherProvider, ids, clock)
        val clearPage = ClearPageUseCase(repo, repo, teacherProvider, ids, clock)
        val reorderElements = ReorderElementsUseCase(repo, repo, teacherProvider, ids, clock)
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val undo = UndoUseCase(repo, repo, ids, dispatchers, clock)
        val updatePenWidth = UpdatePenWidthPresetUseCase(settings)
        val updateHighlighterWidth = UpdateHighlighterWidthPresetUseCase(settings)
        val exportBackup = ExportBoardBackupUseCase(repo) {
            Result.success(ExportedBackup("content://export/b.chalkmate", "b.chalkmate", sizeBytes = 42L))
        }
        val importBackup = ImportBoardBackupUseCase {
            Result.success(
                ImportedBoardResult(BoardId("b_imp"), "Imported", pageCount = 1, opCount = 2, assetCount = 0),
            )
        }
    }

    private class InMemoryRepo :
        BoardReader,
        OpLogReader,
        OpLogWriter {
        private val logs = linkedMapOf<BoardId, MutableStateFlow<List<CanvasOp>>>()

        private fun flowOf(boardId: BoardId) = logs.getOrPut(boardId) { MutableStateFlow(emptyList()) }

        override fun observeBoardIds(): Flow<List<BoardId>> = MutableStateFlow(logs.keys.toList())
        override fun observeBoard(boardId: BoardId): Flow<Board?> = flowOf(boardId).map {
            if (it.isEmpty()) null else BoardReducer.reduce(boardId, it)
        }
        override suspend fun getBoard(boardId: BoardId): Board? =
            flowOf(boardId).value.takeIf { it.isNotEmpty() }?.let { BoardReducer.reduce(boardId, it) }
        override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = flowOf(boardId)
        override suspend fun getOps(boardId: BoardId): List<CanvasOp> = flowOf(boardId).value
        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))
        override suspend fun appendAll(ops: List<CanvasOp>) {
            if (ops.isEmpty()) return
            val boardId = ops.first().boardId
            val flow = flowOf(boardId)
            UndoRedoHistory.validateAppendAll(boardId, flow.value, ops)
            flow.value = flow.value + ops
        }
    }

    private class InMemorySettings : SessionSettingsRepository {
        private val state = MutableStateFlow(SessionSettings())
        override fun observeSettings(): Flow<SessionSettings> = state
        override suspend fun getSettings(): SessionSettings = state.value
        override suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings) {
            state.value = transform(state.value)
        }
    }

    private class SequentialIdGenerator : IdGenerator {
        private var counter = 1L
        private fun next(prefix: String): String = "${prefix}_${counter++}"
        override fun nextOpId(): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S${(counter++).toString().padStart(4, '0')}")
        override fun nextGroupId(): GroupId =
            GroupId("01J9ZQ4X7M2K8B3N5P6R7T${(counter++).toString().padStart(4, '0')}")
        override fun nextBoardId(): BoardId = BoardId(next("b"))
        override fun nextPageId(): PageId = PageId(next("p"))
        override fun nextElementId(): ElementId = ElementId(next("e"))
        override fun nextAssetId(): AssetId = AssetId(next("a"))
        override fun nextUserId(): UserId = UserId(next("u"))
        override fun nextRunId(): RunId = RunId(next("run"))
    }
}
