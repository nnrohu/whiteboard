package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.AddTextUseCase
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InsertImageUseCase
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.ReorderPagesUseCase
import com.chalkmate.core.domain.api.ResizeElementsUseCase
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.SetPageTitleUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.domain.api.UpdateImageAltUseCase
import com.chalkmate.core.domain.api.UpdateTextUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeLocalImageAssetStore
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.TeachingElementsFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelTeachingElementsTest {
    @Test
    fun `shape tool creates filled shape retains colour pick and supports undo redo`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        vm.onSelectShape(ShapeKind.RECTANGLE)
        vm.onToggleShapeFilled()
        vm.onSelectColor(ColorToken("ink.blue"))
        assertEquals(ShapeKind.RECTANGLE, vm.uiState.value.activeShapeKind)
        assertEquals(ColorToken("ink.blue"), vm.uiState.value.activeShapeFillColor)

        val rectBounds = Bounds(100.0, 120.0, 260.0, 140.0)
        vm.onShapeCreated(ShapeKind.RECTANGLE, rectBounds)
        advanceUntilIdle()

        val shape = vm.uiState.value.currentElements.filterIsInstance<Element.Shape>().single()
        assertEquals(ShapeKind.RECTANGLE, shape.shape)
        assertEquals(ColorToken("ink.blue"), shape.style.stroke)
        assertEquals(ColorToken("ink.blue"), shape.style.fill)
        assertEquals(rectBounds, shape.bounds)

        vm.onUndo()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.currentElements.isEmpty())

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentElements.size)

        vm.onSelectTool(DrawingTool.PEN)
        assertNull(vm.uiState.value.activeShapeKind)
    }

    @Test
    fun `text tool creates and edits text including Devanagari and clears dialogs on page switch`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        vm.onSelectTextTool()
        assertTrue(vm.uiState.value.isTextToolActive)
        vm.onPageTap(x = 120.0, y = 200.0, tappedElementId = null)
        assertNotNull(vm.uiState.value.pendingTextInsertBounds)

        vm.onSaveText(
            rawText = TeachingElementsFixtures.HINDI_TEXT,
            font = TextFont.HAND,
            color = ColorToken("ink.red"),
            size = 48.0,
        )
        advanceUntilIdle()

        val created = vm.uiState.value.currentElements.filterIsInstance<Element.Text>().single()
        assertEquals(TeachingElementsFixtures.HINDI_TEXT, created.text)
        assertEquals(TextFont.HAND, created.style.font)
        assertEquals(48.0, created.style.size)
        assertNull(vm.uiState.value.pendingTextInsertBounds)

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(created.id))
        assertTrue(vm.uiState.value.canEditSelectedElement)
        vm.onEditSelectedElement()
        assertEquals(created.id, vm.uiState.value.editingTextElementId)

        vm.onSaveText("Updated label", TextFont.PRINT, ColorToken("ink.green"), 36.0)
        advanceUntilIdle()
        val updated = vm.uiState.value.currentElements.filterIsInstance<Element.Text>().single()
        assertEquals("Updated label", updated.text)
        assertEquals(TextFont.PRINT, updated.style.font)
        assertNull(vm.uiState.value.editingTextElementId)

        // Adding page clears any pending dialog on switch.
        vm.onPageTap(x = 80.0, y = 80.0, tappedElementId = null)
        assertNotNull(vm.uiState.value.pendingTextInsertBounds)
        vm.onAddPage()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingTextInsertBounds)
    }

    @Test
    fun `image pick stores asset with alt edits alt and resizes mixed selection`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        vm.onImagePicked(FakeLocalImageAssetStore.MINIMAL_PNG_BYTES, pixelWidth = 1600, pixelHeight = 900)
        assertTrue(vm.uiState.value.hasPendingImageInsert)

        vm.onConfirmImageAlt(TeachingElementsFixtures.IMAGE_ALT)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.hasPendingImageInsert)

        val image = vm.uiState.value.currentElements.filterIsInstance<Element.Image>().single()
        assertEquals(TeachingElementsFixtures.IMAGE_ALT, image.alt)
        assertEquals(1, h.assetStore.listAssetIds().size)

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(image.id))
        vm.onEditSelectedElement()
        assertEquals(image.id, vm.uiState.value.editingImageAltElementId)

        vm.onConfirmImageAlt("Updated chloroplast diagram")
        advanceUntilIdle()
        assertEquals(
            "Updated chloroplast diagram",
            vm.uiState.value.currentElements.filterIsInstance<Element.Image>().single().alt,
        )

        val targetBounds = Bounds(image.bounds.x, image.bounds.y, image.bounds.w * 0.5, image.bounds.h * 0.5)
        vm.onResizeSelectionCommit(listOf(image.id), image.bounds, targetBounds)
        advanceUntilIdle()
        val resized = vm.uiState.value.currentElements.filterIsInstance<Element.Image>().single()
        assertEquals(targetBounds, resized.bounds)
    }

    @Test
    fun `reorder pages moves active page without switching selection and supports undo redo`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        val page1 = vm.uiState.value.pages.single().id
        vm.onAddPage()
        advanceUntilIdle()
        val page2 = vm.uiState.value.pages.last().id
        assertEquals(page2, vm.uiState.value.activePageId)
        assertTrue(vm.uiState.value.canReorderPages)

        // Move page 2 up -> [page2, page1], active page stays page2.
        vm.onReorderPage(page2, delta = -1)
        advanceUntilIdle()
        assertEquals(listOf(page2, page1), vm.uiState.value.pages.map { it.id })
        assertEquals(page2, vm.uiState.value.activePageId)
        assertIs<CanvasOp.ReorderPages>(h.repository.allOps().last())

        // Out-of-bounds move is ignored safely.
        val writeCount = h.repository.writeCount
        vm.onReorderPage(page2, delta = -1)
        advanceUntilIdle()
        assertEquals(writeCount, h.repository.writeCount)

        // Undo restores [page1, page2]; redo restores [page2, page1].
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(listOf(page1, page2), vm.uiState.value.pages.map { it.id })

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(listOf(page2, page1), vm.uiState.value.pages.map { it.id })
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock(Instant.parse("2026-12-23T15:00:00Z"))
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val assetStore = FakeLocalImageAssetStore()

        fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()): BoardViewModel = BoardViewModel(
            savedStateHandle = savedStateHandle,
            openOrCreateBoard = OpenOrCreateBoardUseCase(repository, repository, ids, clock),
            addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock),
            addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock),
            deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock),
            undo = UndoUseCase(repository, repository, ids, dispatchers, clock),
            redo = RedoUseCase(repository, repository, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repository, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            pageRevisionReader = repository,
            pageOpReader = repository,
            setPageBackground = SetPageBackgroundUseCase(repository, repository, teacherIds, ids, clock),
            setPageTitle = SetPageTitleUseCase(repository, repository, teacherIds, ids, clock),
            moveElements = MoveElementsUseCase(repository, repository, teacherIds, ids, clock),
            duplicateElements = DuplicateElementsUseCase(repository, repository, teacherIds, ids, clock),
            deleteElements = DeleteElementsUseCase(repository, repository, teacherIds, ids, clock),
            addShape = AddShapeUseCase(repository, repository, teacherIds, ids, clock),
            addText = AddTextUseCase(repository, repository, teacherIds, ids, clock),
            updateText = UpdateTextUseCase(repository, repository, teacherIds, ids, clock),
            insertImage = InsertImageUseCase(repository, repository, assetStore, teacherIds, ids, clock),
            updateImageAlt = UpdateImageAltUseCase(repository, repository, teacherIds, ids, clock),
            resizeElements = ResizeElementsUseCase(repository, repository, teacherIds, ids, clock),
            reorderPages = ReorderPagesUseCase(repository, repository, teacherIds, ids, clock),
        )
    }
}
