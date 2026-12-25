package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RecognizeStrokesToTextUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeHandwritingModelManager
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeStrokeRecognizer
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.HandwritingFixtures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelHandwritingTest {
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
    fun `converting pure stroke selection replaces with text, selects it, announces, and undoes in one step`() =
        runTest(testDispatcher) {
            val vm = createViewModel(
                scope = this,
                downloaded = setOf(HandwritingLanguage.ENGLISH),
                recognizeResult = Result.success("Hello class"),
            )
            advanceUntilIdle()
            val pageId = vm.uiState.value.currentPage!!.id
            val strokes = HandwritingFixtures.englishStrokes()
            vm.onStrokesFinished(pageId, strokes)
            advanceUntilIdle()

            vm.onSelectLasso()
            vm.onSelectionChanged(strokes.map { it.id })
            advanceUntilIdle()
            assertEquals(strokes.map { it.id }, vm.uiState.value.selectedPureStrokeIds)
            assertTrue(vm.uiState.value.canConvertSelectedStrokesToText)

            vm.onConvertSelectionToText()
            advanceUntilIdle()
            val converted = assertIs<Element.Text>(vm.uiState.value.currentElements.single())
            assertEquals("Hello class", converted.text)
            assertEquals(TextFont.HAND, converted.style.font)
            assertEquals(strokes.first().brush.color, converted.style.color)
            assertEquals(listOf(converted.id), vm.uiState.value.selectedElementIds)
            assertEquals(HandwritingFeedback.Converted, vm.uiState.value.handwritingFeedback)

            vm.onHandwritingFeedbackShown()
            assertNull(vm.uiState.value.handwritingFeedback)

            vm.onUndo()
            advanceUntilIdle()
            assertEquals(strokes, vm.uiState.value.currentElements)
        }

    @Test
    fun `missing language model keeps strokes untouched and emits ModelNotDownloaded feedback`() =
        runTest(testDispatcher) {
            val vm = createViewModel(scope = this, downloaded = emptySet())
            advanceUntilIdle()
            val pageId = vm.uiState.value.currentPage!!.id
            val strokes = HandwritingFixtures.englishStrokes()
            vm.onStrokesFinished(pageId, strokes)
            advanceUntilIdle()

            vm.onSelectLasso()
            vm.onSelectionChanged(strokes.map { it.id })
            vm.onConvertSelectionToText()
            advanceUntilIdle()

            assertEquals(strokes, vm.uiState.value.currentElements)
            assertEquals(
                HandwritingFeedback.ModelNotDownloaded(HandwritingLanguage.ENGLISH),
                vm.uiState.value.handwritingFeedback,
            )
        }

    @Test
    fun `blank recognition result keeps strokes untouched and emits Unrecognized feedback`() = runTest(testDispatcher) {
        val vm = createViewModel(
            scope = this,
            downloaded = setOf(HandwritingLanguage.ENGLISH),
            recognizeResult = Result.success("   "),
        )
        advanceUntilIdle()
        val pageId = vm.uiState.value.currentPage!!.id
        val stroke = HandwritingFixtures.hindiStroke()
        vm.onStrokesFinished(pageId, listOf(stroke))
        advanceUntilIdle()

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(stroke.id))
        vm.onConvertSelectionToText()
        advanceUntilIdle()

        assertEquals(listOf(stroke), vm.uiState.value.currentElements)
        assertEquals(HandwritingFeedback.Unrecognized, vm.uiState.value.handwritingFeedback)
    }

    @Test
    fun `mixed stroke and shape selection disables Convert to text`() = runTest(testDispatcher) {
        val vm = createViewModel(scope = this, downloaded = setOf(HandwritingLanguage.ENGLISH))
        advanceUntilIdle()
        val pageId = vm.uiState.value.currentPage!!.id
        val stroke = HandwritingFixtures.hindiStroke()
        vm.onStrokesFinished(pageId, listOf(stroke))
        vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(x = 400.0, y = 200.0, w = 120.0, h = 80.0))
        advanceUntilIdle()
        val allIds = vm.uiState.value.currentElements.map { it.id }
        assertEquals(2, allIds.size)

        vm.onSelectLasso()
        vm.onSelectionChanged(allIds)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.selectedPureStrokeIds.isEmpty())
        assertFalse(vm.uiState.value.canConvertSelectedStrokesToText)
    }

    @Test
    fun `delayed model lookup shows checking pill after 300ms and clears when lookup completes`() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val slowManager = object : HandwritingModelManager {
                override fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>> =
                    MutableStateFlow(HandwritingLanguage.entries.associateWith { HandwritingModelState.Checking })

                override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean {
                    gate.await()
                    return true
                }

                override suspend fun downloadModel(language: HandwritingLanguage): Result<Unit> = Result.success(Unit)

                override suspend fun deleteModel(language: HandwritingLanguage): Result<Unit> = Result.success(Unit)
            }
            val vm = createViewModel(
                scope = this,
                downloaded = emptySet(),
                overrideModelManager = slowManager,
            )
            advanceUntilIdle()
            val pageId = vm.uiState.value.currentPage!!.id
            val strokes = HandwritingFixtures.englishStrokes()
            vm.onStrokesFinished(pageId, strokes)
            advanceUntilIdle()

            vm.onSelectLasso()
            vm.onSelectionChanged(strokes.map { it.id })
            vm.onConvertSelectionToText()
            advanceTimeBy(150L)
            runCurrent()
            assertFalse(vm.uiState.value.isCheckingHandwritingModel)

            advanceTimeBy(200L)
            runCurrent()
            assertTrue(vm.uiState.value.isCheckingHandwritingModel)

            gate.complete(Unit)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isCheckingHandwritingModel)
            assertEquals(HandwritingFeedback.Converted, vm.uiState.value.handwritingFeedback)
        }

    private fun createViewModel(
        scope: TestScope,
        downloaded: Set<HandwritingLanguage>,
        recognizeResult: Result<String?> = Result.success("Hello"),
        overrideModelManager: HandwritingModelManager? = null,
    ): BoardViewModel {
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacher = FakeTeacherIdProvider()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val dispatchers = FakeDispatcherProvider(scope.testScheduler)
        val modelManager = overrideModelManager ?: FakeHandwritingModelManager(downloaded)
        val recognizer = FakeStrokeRecognizer(recognizeResult)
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
            addShape = AddShapeUseCase(repo, repo, teacher, ids, clock),
            recognizeStrokesToText = RecognizeStrokesToTextUseCase(
                boardReader = repo,
                opLogWriter = repo,
                teacherIdProvider = teacher,
                idGenerator = ids,
                modelManager = modelManager,
                strokeRecognizer = recognizer,
                sessionSettingsRepository = settings,
                clock = clock,
            ),
        )
    }
}
