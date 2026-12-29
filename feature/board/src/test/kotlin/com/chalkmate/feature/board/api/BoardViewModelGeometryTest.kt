package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.CommitGeometryUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelGeometryTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(): BoardViewModel {
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val settings = FakeSessionSettingsRepository()
        val dispatchers = FakeDispatcherProvider(testDispatcher)
        return BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids),
            addStroke = AddStrokeUseCase(repo, teacher, ids),
            eraseStrokes = EraseStrokesUseCase(repo, teacher, ids),
            addPage = AddPageUseCase(repo, repo, teacher, ids),
            deletePage = DeletePageUseCase(repo, repo, teacher, ids),
            undo = UndoUseCase(repo, repo, ids, dispatchers, teacherIdProvider = teacher),
            redo = RedoUseCase(repo, repo, ids, dispatchers, teacherIdProvider = teacher),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            commitGeometry = CommitGeometryUseCase(repo, repo, teacher, ids),
        )
    }

    @Test
    fun `commits ruler protractor perigon and compass with single step undo`() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onOpenGeometryBox()
        assertEquals(GeometryToolKind.RULER, vm.uiState.value.geometryToolbox.activeTool)
        assertTrue(vm.uiState.value.geometryToolbox.snapEnabled)
        vm.onToggleGeometrySnap()
        assertFalse(vm.uiState.value.geometryToolbox.snapEnabled)

        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.itemCount)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onSelectGeometryTool(GeometryToolKind.PROTRACTOR)
        assertFalse(vm.uiState.value.geometryToolbox.angleTool.isPerigon)
        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.itemCount)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onSelectGeometryTool(GeometryToolKind.PERIGON)
        assertTrue(vm.uiState.value.geometryToolbox.angleTool.isPerigon)
        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.itemCount)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onSelectGeometryTool(GeometryToolKind.COMPASS)
        vm.onSetCompassSweep(360.0)
        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.itemCount)
        val circle = vm.uiState.value.currentElements.single() as Element.Shape
        assertEquals(ShapeKind.ELLIPSE, circle.shape)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onSetCompassSweep(90.0)
        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.itemCount)
        assertTrue(vm.uiState.value.currentElements.single() is Element.Stroke)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onCloseGeometryToolbox()
        assertNull(vm.uiState.value.geometryToolbox.activeTool)
    }

    @Test
    fun `commits set square preset switch and triangle stamp with single step undo`() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onOpenGeometryBox()
        vm.onSelectGeometryTool(GeometryToolKind.SET_SQUARE)
        assertEquals(SetSquarePreset.SQUARE_45, vm.uiState.value.geometryToolbox.setSquare.preset)

        vm.onSetSquarePreset(SetSquarePreset.SQUARE_30_60)
        assertEquals(SetSquarePreset.SQUARE_30_60, vm.uiState.value.geometryToolbox.setSquare.preset)

        vm.onCommitGeometry()
        advanceUntilIdle()
        assertEquals(6, vm.uiState.value.itemCount)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)
    }

    @Test
    fun `switching to lasso shape or text closes geometry box`() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onOpenGeometryBox()
        vm.onSelectLasso()
        assertNull(vm.uiState.value.geometryToolbox.activeTool)

        vm.onOpenGeometryBox()
        vm.onSelectShape(ShapeKind.RECTANGLE)
        assertNull(vm.uiState.value.geometryToolbox.activeTool)

        vm.onOpenGeometryBox()
        vm.onSelectTextTool()
        assertNull(vm.uiState.value.geometryToolbox.activeTool)
    }
}
