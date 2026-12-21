package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelSprint2Test {
    @Test
    fun `delete page is disabled with one page and writes no ops`() = runTest {
        val harness = Harness(testScheduler)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isReady)
        assertFalse(vm.uiState.value.canDeletePage)
        val opsBefore = harness.repository.allOps().size

        vm.onDeletePage()
        advanceUntilIdle()

        assertEquals(opsBefore, harness.repository.allOps().size)
        assertEquals(1, vm.uiState.value.pageCount)
        assertNull(vm.uiState.value.deletedPageNumber)
    }

    @Test
    fun `delete middle page shows previous page, undo restores elements and order, redo deletes again`() = runTest {
        val harness = Harness(testScheduler)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(vm.uiState.value.currentPage).id
        vm.onAddPage()
        advanceUntilIdle()
        val page2 = assertNotNull(vm.uiState.value.currentPage).id
        val s1 = harness.stroke()
        val s2 = harness.stroke()
        vm.onStrokesFinished(page2, listOf(s1))
        vm.onStrokesFinished(page2, listOf(s2))
        vm.onAddPage()
        vm.onPreviousPage()
        advanceUntilIdle()
        val page3 = vm.uiState.value.pages.last().id
        assertEquals(page2, vm.uiState.value.currentPage?.id)
        assertTrue(vm.uiState.value.canDeletePage)

        vm.onDeletePage()
        advanceUntilIdle()

        assertEquals(listOf(page1, page3), vm.uiState.value.pages.map { it.id })
        assertEquals(page1, vm.uiState.value.currentPage?.id)
        assertEquals(1, vm.uiState.value.pageNumber)
        assertEquals(2, vm.uiState.value.deletedPageNumber)
        vm.onDeletedPageAnnouncementShown()
        assertNull(vm.uiState.value.deletedPageNumber)

        vm.onUndo()
        advanceUntilIdle()

        assertEquals(listOf(page1, page2, page3), vm.uiState.value.pages.map { it.id })
        assertEquals(page2, vm.uiState.value.currentPage?.id)
        assertEquals(2, vm.uiState.value.pageNumber)
        assertEquals(PageBackground.PLAIN, vm.uiState.value.currentPage?.background)
        assertEquals(listOf(s1, s2), vm.uiState.value.currentStrokes)

        vm.onRedo()
        advanceUntilIdle()

        assertEquals(listOf(page1, page3), vm.uiState.value.pages.map { it.id })
        assertEquals(page1, vm.uiState.value.currentPage?.id)
        assertEquals(1, vm.uiState.value.pageNumber)
    }

    @Test
    fun `delete first page shows new first page and delete last page shows previous without flashing first`() =
        runTest {
            val harness = Harness(testScheduler)
            val vm = harness.createViewModel()
            advanceUntilIdle()

            val page1 = assertNotNull(vm.uiState.value.currentPage).id
            vm.onAddPage()
            vm.onAddPage()
            advanceUntilIdle()
            val page2 = vm.uiState.value.pages[1].id
            val page3 = vm.uiState.value.pages[2].id

            val seenPageIds = mutableListOf<PageId?>()
            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                vm.uiState.collect { seenPageIds += it.currentPage?.id }
            }

            // Delete page 3 of 3 -> transitions straight to page 2 without flashing page 1.
            seenPageIds.clear()
            vm.onDeletePage()
            advanceUntilIdle()
            assertEquals(page2, vm.uiState.value.currentPage?.id)
            assertEquals(3, vm.uiState.value.deletedPageNumber)
            assertFalse(page1 in seenPageIds)
            assertEquals(listOf(page1, page2), vm.uiState.value.pages.map { it.id })

            // Move to page 1 (index 0) and delete it -> shows new first page (page 2).
            vm.onPreviousPage()
            advanceUntilIdle()
            vm.onDeletePage()
            advanceUntilIdle()
            assertEquals(listOf(page2), vm.uiState.value.pages.map { it.id })
            assertEquals(page2, vm.uiState.value.currentPage?.id)
            assertEquals(1, vm.uiState.value.pageNumber)
            assertEquals(1, vm.uiState.value.deletedPageNumber)
            assertFalse(vm.uiState.value.canDeletePage)

            // Undo brings back page 1 at index 0 and shows it.
            vm.onUndo()
            advanceUntilIdle()
            assertEquals(listOf(page1, page2), vm.uiState.value.pages.map { it.id })
            assertEquals(page1, vm.uiState.value.currentPage?.id)

            // Redo removes page 1 again and shows new first page (page 2).
            vm.onRedo()
            advanceUntilIdle()
            assertEquals(listOf(page2), vm.uiState.value.pages.map { it.id })
            assertEquals(page2, vm.uiState.value.currentPage?.id)
            assertNotNull(page3)

            collector.cancel()
        }

    @Test
    fun `grouped erase undoes and redoes as a single step preserving stacking order`() = runTest {
        val harness = Harness(testScheduler)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(vm.uiState.value.currentPage).id
        val a = harness.stroke()
        val b = harness.stroke()
        val c = harness.stroke()
        vm.onStrokesFinished(page1, listOf(a))
        vm.onStrokesFinished(page1, listOf(b))
        vm.onStrokesFinished(page1, listOf(c))
        advanceUntilIdle()

        vm.onEraseHits(listOf(a.id, b.id, c.id))
        advanceUntilIdle()
        assertEquals(emptyList(), vm.uiState.value.currentStrokes)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(listOf(a, b, c), vm.uiState.value.currentStrokes)

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(emptyList(), vm.uiState.value.currentStrokes)
    }

    @Test
    fun `undo redo and delete page are disabled while a group write is in flight`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val harness = Harness(testScheduler, writeGate = gate)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(vm.uiState.value.currentPage).id
        val s1 = harness.stroke()
        val s2 = harness.stroke()
        vm.onStrokesFinished(page1, listOf(s1))
        vm.onAddPage()
        vm.onPreviousPage()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canUndo)
        assertTrue(vm.uiState.value.canDeletePage)

        // Start a write that suspends in appendAll.
        harness.armWriteGate()
        vm.onStrokesFinished(page1, listOf(s2))
        runCurrent()

        assertTrue(vm.uiState.value.isWritingGroup)
        assertFalse(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)
        assertFalse(vm.uiState.value.canDeletePage)

        // Tapping undo or redo during the in-flight write must be ignored.
        vm.onUndo()
        vm.onRedo()
        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isWritingGroup)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)
        assertTrue(vm.uiState.value.canDeletePage)
        assertEquals(listOf(s1, s2), vm.uiState.value.currentStrokes)
    }

    @Test
    fun `stylusOnly defaults false and persists across SavedStateHandle and settings repo recreation`() = runTest {
        val harness = Harness(testScheduler)
        val savedState = SavedStateHandle()
        val firstVm = harness.createViewModel(savedState)
        advanceUntilIdle()

        assertFalse(firstVm.uiState.value.stylusOnly)
        firstVm.onToggleStylusOnly()
        advanceUntilIdle()
        assertTrue(firstVm.uiState.value.stylusOnly)
        assertTrue(harness.settings.getSettings().stylusOnly)

        // Rotation / same SavedStateHandle reflects stylusOnly synchronously before init completes.
        val rotatedVm = harness.createViewModel(savedState)
        assertTrue(rotatedVm.uiState.value.stylusOnly)
        advanceUntilIdle()
        assertTrue(rotatedVm.uiState.value.stylusOnly)

        // Process death / fresh SavedStateHandle restores from SessionSettingsRepository.
        val restartedVm = harness.createViewModel(SavedStateHandle())
        advanceUntilIdle()
        assertTrue(restartedVm.uiState.value.stylusOnly)

        // Toggle back off.
        restartedVm.onToggleStylusOnly()
        advanceUntilIdle()
        assertFalse(restartedVm.uiState.value.stylusOnly)
        assertFalse(harness.settings.getSettings().stylusOnly)
    }

    @Test
    fun `stylusOnly hint shows once per board open and not when stylusOnly is off`() = runTest {
        val harness = Harness(testScheduler)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        vm.onStylusOnlyFingerIgnored()
        assertFalse(vm.uiState.value.showStylusOnlyHint)

        vm.onToggleStylusOnly()
        advanceUntilIdle()

        vm.onStylusOnlyFingerIgnored()
        assertTrue(vm.uiState.value.showStylusOnlyHint)

        vm.onStylusOnlyHintDismissed()
        assertFalse(vm.uiState.value.showStylusOnlyHint)

        // Same board open: does not show again even after toggling off and back on.
        vm.onStylusOnlyFingerIgnored()
        assertFalse(vm.uiState.value.showStylusOnlyHint)
        vm.onToggleStylusOnly()
        vm.onToggleStylusOnly()
        advanceUntilIdle()
        vm.onStylusOnlyFingerIgnored()
        assertFalse(vm.uiState.value.showStylusOnlyHint)

        // New board open (fresh ViewModel) with stylusOnly persisted true: shows once again.
        val reopenedVm = harness.createViewModel(SavedStateHandle())
        advanceUntilIdle()
        assertTrue(reopenedVm.uiState.value.stylusOnly)
        reopenedVm.onStylusOnlyFingerIgnored()
        assertTrue(reopenedVm.uiState.value.showStylusOnlyHint)
    }

    @Test
    fun `corrupt op log on getBoard sets isCorrupt and blocks all writes`() = runTest {
        val harness = Harness(testScheduler)
        val corruptBoardId = harness.ids.nextBoardId()
        harness.settings.updateSettings { it.copy(lastBoardId = corruptBoardId) }
        harness.corruptOnGetBoard = CorruptOpLogException(corruptBoardId, "bad json")

        val vm = harness.createViewModel()
        advanceUntilIdle()

        assertCorruptAndBlocksWrites(vm, harness)
    }

    @Test
    fun `corrupt op log on observeOps sets isCorrupt without hanging and blocks all writes`() = runTest {
        val harness = Harness(testScheduler)
        val corruptBoardId = harness.ids.nextBoardId()
        harness.settings.updateSettings { it.copy(lastBoardId = corruptBoardId) }
        harness.seedOnePage(corruptBoardId)
        harness.corruptOnObserveOps = CorruptOpLogException(corruptBoardId, "corrupt row")

        val vm = harness.createViewModel()
        advanceUntilIdle()

        assertCorruptAndBlocksWrites(vm, harness)
    }

    @Test
    fun `corrupt op log on write switches board to corrupt error state`() = runTest {
        val harness = Harness(testScheduler)
        val vm = harness.createViewModel()
        advanceUntilIdle()

        val boardId = assertNotNull(vm.uiState.value.boardId)
        val page1 = assertNotNull(vm.uiState.value.currentPage).id
        harness.repository.failNextWriteWith(CorruptOpLogException(boardId, "corrupt during write"))
        val writesBefore = harness.repository.writeCount

        vm.onStrokesFinished(page1, listOf(harness.stroke()))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isCorrupt)
        assertFalse(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)
        assertFalse(vm.uiState.value.canDeletePage)
        assertEquals(writesBefore, harness.repository.writeCount)
    }

    private fun assertCorruptAndBlocksWrites(vm: BoardViewModel, harness: Harness) {
        val state = vm.uiState.value
        assertTrue(state.isReady)
        assertTrue(state.isCorrupt)
        assertFalse(state.canUndo)
        assertFalse(state.canRedo)
        assertFalse(state.canDeletePage)

        val writesBefore = harness.repository.writeCount
        val pageId = harness.ids.nextPageId()
        val stroke = harness.stroke()
        vm.onStrokesFinished(pageId, listOf(stroke))
        vm.onEraseHits(listOf(stroke.id))
        vm.onAddPage()
        vm.onDeletePage()
        vm.onUndo()
        vm.onRedo()

        assertEquals(writesBefore, harness.repository.writeCount)
    }

    private class Harness(scheduler: TestCoroutineScheduler, private val writeGate: CompletableDeferred<Unit>? = null) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        var corruptOnGetBoard: CorruptOpLogException? = null
        var corruptOnObserveOps: CorruptOpLogException? = null
        private var gateArmed = false

        fun armWriteGate() {
            gateArmed = true
        }

        private val boardReader = object : BoardReader {
            override fun observeBoardIds(): Flow<List<BoardId>> = repository.observeBoardIds()

            override fun observeBoard(boardId: BoardId): Flow<Board?> = repository.observeBoard(boardId)

            override suspend fun getBoard(boardId: BoardId): Board? {
                corruptOnGetBoard?.let { throw it }
                return repository.getBoard(boardId)
            }
        }

        private val opLogReader = object : OpLogReader {
            override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> {
                val error = corruptOnObserveOps ?: return repository.observeOps(boardId)
                return flow { throw error }
            }

            override suspend fun getOps(boardId: BoardId): List<CanvasOp> = repository.getOps(boardId)
        }

        private val opLogWriter = object : OpLogWriter {
            override suspend fun append(op: CanvasOp) {
                awaitGateIfArmed()
                repository.append(op)
            }

            override suspend fun appendAll(ops: List<CanvasOp>) {
                awaitGateIfArmed()
                repository.appendAll(ops)
            }

            private suspend fun awaitGateIfArmed() {
                if (gateArmed && writeGate != null) {
                    gateArmed = false
                    writeGate.await()
                }
            }
        }

        private val openOrCreateBoard = OpenOrCreateBoardUseCase(boardReader, opLogWriter, ids, clock)
        private val addStroke = AddStrokeUseCase(opLogWriter, teacherIds, ids, clock)
        private val eraseStrokes = EraseStrokesUseCase(opLogWriter, teacherIds, ids, clock)
        private val addPage = AddPageUseCase(boardReader, opLogWriter, teacherIds, ids, clock)
        private val deletePage = DeletePageUseCase(boardReader, opLogWriter, teacherIds, ids, clock)
        private val undo = UndoUseCase(opLogReader, opLogWriter, ids, dispatchers, clock)
        private val redo = RedoUseCase(opLogReader, opLogWriter, ids, dispatchers, clock)
        private val observeBoardHistory = ObserveBoardHistoryUseCase(opLogReader, dispatchers)

        suspend fun seedOnePage(boardId: BoardId) {
            openOrCreateBoard(boardId)
        }

        fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()): BoardViewModel = BoardViewModel(
            savedStateHandle = savedStateHandle,
            openOrCreateBoard = openOrCreateBoard,
            addStroke = addStroke,
            eraseStrokes = eraseStrokes,
            addPage = addPage,
            deletePage = deletePage,
            undo = undo,
            redo = redo,
            observeBoardHistory = observeBoardHistory,
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
        )

        fun stroke(id: ElementId = ids.nextElementId()): Element.Stroke = Element.Stroke(
            id = id,
            brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken(ChalkmateStrokeTokens.INK_DEFAULT)),
            points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L), StrokePoint(10.0, 10.0, 0.5, 16L)),
            bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        )
    }
}
