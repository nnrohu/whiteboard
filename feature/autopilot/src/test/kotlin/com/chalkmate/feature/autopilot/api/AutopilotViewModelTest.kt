package com.chalkmate.feature.autopilot.api

import com.chalkmate.core.domain.api.AcceptAiDraftUseCase
import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiPageTarget
import com.chalkmate.core.domain.api.AiStreamEvent
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.GenerateLessonPlanUseCase
import com.chalkmate.core.domain.api.TempPageId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.testing.api.FakeAiProvider
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeGatewayEndpointRepository
import com.chalkmate.core.testing.api.FakeIdGenerator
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
class AutopilotViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = FakeDispatcherProvider(testDispatcher)
    private val clock = FakeClock()
    private val ids = FakeIdGenerator()
    private val teacherIds = FakeTeacherIdProvider(ids.nextUserId())
    private lateinit var boardRepo: FakeBoardRepository
    private lateinit var aiProvider: FakeAiProvider
    private var boardId: BoardId = BoardId("b_autopilot01")
    private var pageId: PageId = PageId("p_autopilot01")

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        boardRepo = FakeBoardRepository()
        aiProvider = FakeAiProvider(isConfigured = true)
        boardId = ids.nextBoardId()
        pageId = ids.nextPageId()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `unconfigured provider disables generation cleanly`() = runTest(testDispatcher) {
        seedBoard()
        aiProvider.isConfigured = false
        val vm = createViewModel()
        assertFalse(vm.uiState.value.isConfigured)
        vm.onPromptChanged("Explain fractions")
        assertFalse(vm.uiState.value.canGenerate)
        vm.onGenerate()
        advanceUntilIdle()
        assertEquals(0, aiProvider.requests.size)
        assertEquals(AutopilotPhase.IDLE, vm.uiState.value.phase)
    }

    @Test
    fun `streaming draft never writes to board until Accept and apply`() = runTest(testDispatcher) {
        seedBoard()
        val runId = RunId("run_demo01")
        aiProvider.setEvents(
            listOf(
                AiStreamEvent.RunStarted(runId),
                AiStreamEvent.Status("Drafting..."),
                AiStreamEvent.ToolCall(
                    AiToolCall.AddText(
                        toolCallId = "tc_1",
                        target = AiPageTarget.Existing(pageId),
                        bounds = Bounds(80.0, 80.0, 600.0, 100.0),
                        text = "Slope-intercept form",
                        style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0),
                    ),
                ),
                AiStreamEvent.Completed(runId, "Ready to review"),
            ),
        )
        val writesBefore = boardRepo.writeCount
        val vm = createViewModel()
        vm.bindBoard(boardId, pageId)
        vm.onPromptChanged("Teach slope")
        vm.onGenerate()
        advanceUntilIdle()

        assertEquals(AutopilotPhase.PREVIEW, vm.uiState.value.phase)
        assertEquals(1, vm.uiState.value.previewItems.size)
        assertEquals(writesBefore, boardRepo.writeCount)

        vm.onAcceptAndApply()
        advanceUntilIdle()

        assertEquals(AutopilotPhase.APPLIED, vm.uiState.value.phase)
        assertEquals(writesBefore + 1, boardRepo.writeCount)
        val ops = boardRepo.getOps(boardId)
        assertTrue(ops.any { it.author == Author.Ai(runId) })
    }

    @Test
    fun `discard clears preview with zero board writes`() = runTest(testDispatcher) {
        seedBoard()
        val runId = RunId("run_disc01")
        aiProvider.setEvents(
            listOf(
                AiStreamEvent.RunStarted(runId),
                AiStreamEvent.ToolCall(AiToolCall.SetPageTitle("tc_t1", AiPageTarget.Existing(pageId), "Draft Title")),
                AiStreamEvent.Completed(runId, "Summary"),
            ),
        )
        val writesBefore = boardRepo.writeCount
        val vm = createViewModel()
        vm.bindBoard(boardId, pageId)
        vm.onPromptChanged("Title")
        vm.onGenerate()
        advanceUntilIdle()
        assertEquals(AutopilotPhase.PREVIEW, vm.uiState.value.phase)

        vm.onDiscard()
        assertEquals(AutopilotPhase.IDLE, vm.uiState.value.phase)
        assertNull(vm.uiState.value.draft)
        assertTrue(vm.uiState.value.previewItems.isEmpty())
        assertEquals(writesBefore, boardRepo.writeCount)
    }

    @Test
    fun `provider error transitions to ERROR phase with message`() = runTest(testDispatcher) {
        seedBoard()
        aiProvider.setEvents(listOf(AiStreamEvent.Error(AiErrorKind.QUOTA_EXCEEDED, "Daily budget reached.")))
        val vm = createViewModel()
        vm.bindBoard(boardId, pageId)
        vm.onPromptChanged("Fractions")
        vm.onGenerate()
        advanceUntilIdle()

        assertEquals(AutopilotPhase.ERROR, vm.uiState.value.phase)
        assertEquals(AiErrorKind.QUOTA_EXCEEDED, vm.uiState.value.errorKind)
        assertEquals("Daily budget reached.", vm.uiState.value.errorMessage)
    }

    @Test
    fun `toggling create_page cascades to dependents and filters Accept and apply`() = runTest(testDispatcher) {
        seedBoard()
        val runId = RunId("run_mp01")
        val tmp = TempPageId("tmp_page2")
        val style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0)
        aiProvider.setEvents(
            listOf(
                AiStreamEvent.RunStarted(runId),
                AiStreamEvent.ToolCall(
                    AiToolCall.AddText(
                        "tc_keep",
                        AiPageTarget.Existing(pageId),
                        Bounds(20.0, 20.0, 300.0, 60.0),
                        "Keep",
                        style,
                    ),
                ),
                AiStreamEvent.ToolCall(
                    AiToolCall.CreatePage("tc_new", PageBackground.RULED, "Practice", tempPageId = tmp),
                ),
                AiStreamEvent.ToolCall(
                    AiToolCall.AddText(
                        "tc_child",
                        AiPageTarget.Temp(tmp),
                        Bounds(20.0, 20.0, 300.0, 60.0),
                        "Child",
                        style,
                    ),
                ),
                AiStreamEvent.Completed(runId, "Multi-page ready"),
            ),
        )
        val vm = createViewModel()
        vm.bindBoard(boardId, pageId)
        vm.onPromptChanged("Multi-page lesson")
        vm.onGenerate()
        advanceUntilIdle()

        assertEquals(setOf("tc_keep", "tc_new", "tc_child"), vm.uiState.value.selectedToolCallIds)
        assertEquals(2, groupDraftItems(vm.uiState.value.previewItems).size)

        // Unchecking create_page cascades to its dependent child and blocks re-enabling child alone.
        vm.onToggleItem("tc_new")
        assertEquals(setOf("tc_keep"), vm.uiState.value.selectedToolCallIds)
        vm.onToggleItem("tc_child")
        assertEquals(setOf("tc_keep"), vm.uiState.value.selectedToolCallIds)

        // Unchecking the last item disables Accept.
        vm.onToggleItem("tc_keep")
        assertFalse(vm.uiState.value.canAccept)
        vm.onAcceptAndApply()
        advanceUntilIdle()
        assertEquals(AutopilotPhase.PREVIEW, vm.uiState.value.phase)

        // Re-check only the existing-page item and apply.
        vm.onToggleItem("tc_keep")
        assertTrue(vm.uiState.value.canAccept)
        vm.onAcceptAndApply()
        advanceUntilIdle()

        assertEquals(AutopilotPhase.APPLIED, vm.uiState.value.phase)
        val aiOps = boardRepo.getOps(boardId).filter { it.author == Author.Ai(runId) }
        assertEquals(1, aiOps.size)
        assertTrue(aiOps.single() is CanvasOp.AddElement)
    }

    @Test
    fun `observes GatewayEndpointRepository updates live`() = runTest(testDispatcher) {
        seedBoard()
        aiProvider.isConfigured = false
        val gatewayRepo = FakeGatewayEndpointRepository()
        val vm = AutopilotViewModel(
            generateLessonPlan = GenerateLessonPlanUseCase(boardRepo, aiProvider),
            acceptAiDraft = AcceptAiDraftUseCase(boardRepo, boardRepo, ids, clock),
            dispatchers = dispatchers,
            gatewayEndpointRepository = gatewayRepo,
        )
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isConfigured)

        gatewayRepo.setBaseUrl("https://gateway.example.com")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isConfigured)
    }

    @Test
    fun `resolves existing page labels starts prompt regenerates and returns created page`() = runTest(testDispatcher) {
        val secondPageId = seedSecondTitledPage("Fractions")
        val runId = RunId("run_s20a01")
        aiProvider.setEvents(existingAndNewPageEvents(runId, secondPageId))
        val vm = AutopilotViewModel(
            generateLessonPlan = GenerateLessonPlanUseCase(boardRepo, aiProvider),
            acceptAiDraft = AcceptAiDraftUseCase(boardRepo, boardRepo, ids, clock),
            dispatchers = dispatchers,
            boardReader = boardRepo,
        )
        vm.bindBoard(boardId, pageId)
        advanceUntilIdle()

        vm.onStarterPromptSelected("Solve 2x + 5 = 17 step by step")
        advanceUntilIdle()
        assertEquals("Solve 2x + 5 = 17 step by step", vm.uiState.value.prompt)
        assertEquals(0, aiProvider.requests.size)

        vm.onGenerate()
        advanceUntilIdle()
        assertEquals("Page 2: Fractions", vm.uiState.value.previewItems.first().pageLabel)

        vm.onRegenerate()
        advanceUntilIdle()
        assertEquals(2, aiProvider.requests.size)

        vm.onAcceptAndApply()
        advanceUntilIdle()
        val expectedCreatedId = boardRepo.getOps(boardId)
            .filterIsInstance<CanvasOp.CreatePage>()
            .first { it.author == Author.Ai(runId) }
            .pageId
        assertEquals(expectedCreatedId, vm.uiState.value.appliedFirstCreatedPageId)
    }

    private suspend fun seedSecondTitledPage(title: String): PageId {
        seedBoard()
        return ids.nextPageId().also { secondPageId ->
            boardRepo.append(
                CanvasOp.CreatePage(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = secondPageId,
                    author = Author.Teacher(teacherIds.getOrCreateTeacherId()),
                    page = PageSpec(index = 1, background = PageBackground.RULED, title = title),
                    createdAt = clock.now(),
                ),
            )
        }
    }

    private fun existingAndNewPageEvents(runId: RunId, existingPageId: PageId): List<AiStreamEvent> = listOf(
        AiStreamEvent.RunStarted(runId),
        AiStreamEvent.ToolCall(
            AiToolCall.AddText(
                toolCallId = "tc_other1",
                target = AiPageTarget.Existing(existingPageId),
                bounds = Bounds(80.0, 80.0, 400.0, 80.0),
                text = "Note on page 2",
                style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), 32.0),
            ),
        ),
        AiStreamEvent.ToolCall(
            AiToolCall.CreatePage(
                toolCallId = "tc_newpage1",
                background = PageBackground.GRID,
                title = "Practice",
                tempPageId = TempPageId("tmp_page2"),
            ),
        ),
        AiStreamEvent.Completed(runId, "Draft ready"),
    )

    @Test
    fun `applyInitialPromptIfEmpty pre-fills once without auto-sending or overwriting`() = runTest(testDispatcher) {
        seedBoard()
        val vm = createViewModel()
        vm.applyInitialPromptIfEmpty("   ")
        assertEquals("", vm.uiState.value.prompt)
        vm.applyInitialPromptIfEmpty("Explain step by step how to factor x^2 - 5*x + 6")
        assertEquals("Explain step by step how to factor x^2 - 5*x + 6", vm.uiState.value.prompt)
        assertEquals(0, aiProvider.requests.size)
        vm.applyInitialPromptIfEmpty("Should not overwrite")
        assertEquals("Explain step by step how to factor x^2 - 5*x + 6", vm.uiState.value.prompt)
    }

    private suspend fun seedBoard() {
        boardRepo.append(
            CanvasOp.CreatePage(
                opId = ids.nextOpId(),
                boardId = boardId,
                pageId = pageId,
                author = Author.Teacher(teacherIds.getOrCreateTeacherId()),
                page = PageSpec(index = 0, background = PageBackground.PLAIN),
                createdAt = clock.now(),
            ),
        )
    }

    private fun createViewModel(): AutopilotViewModel = AutopilotViewModel(
        generateLessonPlan = GenerateLessonPlanUseCase(boardRepo, aiProvider),
        acceptAiDraft = AcceptAiDraftUseCase(boardRepo, boardRepo, ids, clock),
        dispatchers = dispatchers,
    )
}
