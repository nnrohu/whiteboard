package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DEFAULT_EQUATION_SIZE
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InMemoryElementClipboard
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PasteElementsUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.ResizeElementsUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.domain.api.UpdateEquationUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelEquationTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `creates, edits, moves, resizes, copies, pastes, duplicates, deletes, and undoes equation in one step`() =
        runTest(testDispatcher) {
            val vm = createViewModel(this)
            advanceUntilIdle()

            vm.onInsertEquationClick()
            assertNotNull(vm.uiState.value.pendingEquationInsertBounds)
            vm.onSaveEquation("""\frac{a}{b}""", ColorToken("ink.blue"), DEFAULT_EQUATION_SIZE)
            advanceUntilIdle()

            val created = assertIs<Element.Equation>(vm.uiState.value.currentElements.single())
            assertEquals("""\frac{a}{b}""", created.latex)
            assertEquals(ColorToken("ink.blue"), created.style.color)
            assertEquals(DEFAULT_EQUATION_SIZE, created.style.size)
            assertNull(vm.uiState.value.pendingEquationInsertBounds)

            // Lasso Edit
            vm.onSelectLasso()
            vm.onSelectionChanged(listOf(created.id))
            assertTrue(vm.uiState.value.canEditSelectedElement)
            vm.onEditSelectedElement()
            assertEquals(created.id, vm.uiState.value.editingEquationElementId)
            vm.onSaveEquation("E = mc^2", ColorToken("ink.red"), 64.0)
            advanceUntilIdle()

            val edited = assertIs<Element.Equation>(vm.uiState.value.currentElements.single())
            assertEquals("E = mc^2", edited.latex)
            assertEquals(ColorToken("ink.red"), edited.style.color)
            assertEquals(64.0, edited.style.size)

            // Single-step Undo restores previous LaTeX
            vm.onUndo()
            advanceUntilIdle()
            assertEquals("""\frac{a}{b}""", assertIs<Element.Equation>(vm.uiState.value.currentElements.single()).latex)
            vm.onRedo()
            advanceUntilIdle()
            assertEquals("E = mc^2", assertIs<Element.Equation>(vm.uiState.value.currentElements.single()).latex)

            // Move, resize, copy/paste, duplicate, delete
            vm.onMoveSelectionCommit(listOf(edited.id), 30.0, 20.0)
            advanceUntilIdle()
            val moved = assertIs<Element.Equation>(vm.uiState.value.currentElements.single())
            assertEquals(edited.bounds.x + 30.0, moved.bounds.x)

            val resizedTo = Bounds(moved.bounds.x, moved.bounds.y, moved.bounds.w * 2.0, moved.bounds.h * 2.0)
            vm.onResizeSelectionCommit(listOf(moved.id), moved.bounds, resizedTo)
            advanceUntilIdle()
            val resized = assertIs<Element.Equation>(vm.uiState.value.currentElements.single())
            assertEquals(128.0, resized.style.size)

            vm.onSelectionChanged(listOf(resized.id))
            vm.onCopySelection()
            vm.onPasteClipboard()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.currentElements.size)

            vm.onDuplicateSelection()
            advanceUntilIdle()
            assertEquals(3, vm.uiState.value.currentElements.size)

            vm.onDeleteSelection()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.currentElements.size)
        }

    @Test
    fun `clears equation dialog on page switch and dismiss`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        advanceUntilIdle()

        vm.onInsertEquationClick()
        assertNotNull(vm.uiState.value.pendingEquationInsertBounds)
        vm.onDismissEquationDialog()
        assertNull(vm.uiState.value.pendingEquationInsertBounds)

        vm.onInsertEquationClick()
        assertNotNull(vm.uiState.value.pendingEquationInsertBounds)
        vm.onAddPage()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingEquationInsertBounds)
    }

    private fun createViewModel(scope: TestScope): BoardViewModel {
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacher = FakeTeacherIdProvider()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val dispatchers = FakeDispatcherProvider(scope.testScheduler)
        val clipboard = InMemoryElementClipboard()
        return BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids, clock),
            addStroke = AddStrokeUseCase(repo, teacher, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repo, teacher, ids, clock),
            addPage = AddPageUseCase(repo, repo, teacher, ids, clock),
            deletePage = DeletePageUseCase(repo, repo, teacher, ids, clock),
            undo = UndoUseCase(repo, repo, ids, dispatchers, clock),
            redo = RedoUseCase(repo, repo, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            moveElements = MoveElementsUseCase(repo, repo, teacher, ids, clock),
            duplicateElements = DuplicateElementsUseCase(repo, repo, teacher, ids, clock),
            deleteElements = DeleteElementsUseCase(repo, repo, teacher, ids, clock),
            resizeElements = ResizeElementsUseCase(repo, repo, teacher, ids, clock),
            elementClipboard = clipboard,
            pasteElements = PasteElementsUseCase(repo, repo, clipboard, teacher, ids, clock),
            addEquation = AddEquationUseCase(repo, repo, teacher, ids, clock),
            updateEquation = UpdateEquationUseCase(repo, repo, teacher, ids, clock),
        )
    }
}
