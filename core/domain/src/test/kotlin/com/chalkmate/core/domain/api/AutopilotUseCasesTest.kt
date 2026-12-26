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
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class AutopilotUseCasesTest {
    private val fixedInstant = Instant.parse("2026-12-25T10:00:00Z")
    private val fixedClock = object : Clock {
        override fun now(): Instant = fixedInstant
    }
    private val boardId = BoardId("b_board01")
    private val pageId = PageId("p_page01")
    private val runId = RunId("run_abc123")
    private val ink = ColorToken("ink.default")
    private val accent = ColorToken("accent.primary")

    @Test
    fun `toAiSnapshot strips raw image bytes and truncates long labels`() {
        val longText = "x".repeat(300)
        val board = Board(
            id = boardId,
            title = "Fractions",
            pages = listOf(
                Page(
                    id = pageId,
                    background = PageBackground.GRID,
                    title = "Intro",
                    elements = listOf(
                        Element.Text(
                            id = ElementId("e_txt01"),
                            bounds = Bounds(10.0, 20.0, 200.0, 50.0),
                            text = longText,
                            style = TextStyle(TextFont.PRINT, ink, 24.0),
                        ),
                        Element.Image(
                            id = ElementId("e_img01"),
                            bounds = Bounds(50.0, 60.0, 300.0, 200.0),
                            assetId = AssetId("a_asset01"),
                            alt = "Fraction pie chart",
                        ),
                    ),
                ),
            ),
        )

        val snapshot = board.toAiSnapshot(activePageId = pageId, maxLabelChars = 50)
        assertEquals(1, snapshot.pages.size)
        assertEquals(50, snapshot.pages.first().elements[0].label?.length)
        assertEquals("image", snapshot.pages.first().elements[1].kind)
        assertEquals("Fraction pie chart", snapshot.pages.first().elements[1].label)
    }

    @Test
    fun `GenerateLessonPlanUseCase rejects unconfigured provider and blank prompts`() = runTest {
        val boardReader = singleBoardReader(sampleBoard())
        val unconfigured = RecordingAiProvider(isConfigured = false, events = emptyList())
        val useCase = GenerateLessonPlanUseCase(boardReader, unconfigured)

        val unconfiguredEvents = useCase(boardId, pageId, "Explain fractions").toList()
        assertEquals(1, unconfiguredEvents.size)
        assertEquals(AiErrorKind.UNCONFIGURED, (unconfiguredEvents.single() as AiStreamEvent.Error).kind)
        assertEquals(0, unconfigured.requests.size)

        val configured = RecordingAiProvider(isConfigured = true, events = emptyList())
        val blankEvents = GenerateLessonPlanUseCase(boardReader, configured)(boardId, pageId, "   ").toList()
        assertEquals(AiErrorKind.INVALID_RESPONSE, (blankEvents.single() as AiStreamEvent.Error).kind)
        assertEquals(0, configured.requests.size)
    }

    @Test
    fun `GenerateLessonPlanUseCase trims prompt and streams provider events`() = runTest {
        val expected = listOf(
            AiStreamEvent.RunStarted(runId),
            AiStreamEvent.Status("Planning lesson"),
            AiStreamEvent.Completed(runId, "Done"),
        )
        val provider = RecordingAiProvider(isConfigured = true, events = expected)
        val useCase = GenerateLessonPlanUseCase(singleBoardReader(sampleBoard()), provider)

        val actual = useCase(boardId, pageId, "  Explain fractions  ").toList()
        assertEquals(expected, actual)
        assertEquals("Explain fractions", provider.requests.single().prompt)
    }

    @Test
    fun `AcceptAiDraftUseCase writes Author Ai ops and skips unchanged page updates`() = runTest {
        val writer = RecordingOpLogWriter()
        val idGen = SequentialIdGenerator()
        val useCase = AcceptAiDraftUseCase(singleBoardReader(sampleBoard()), writer, idGen, fixedClock)

        val draft = AiDraft(
            runId = runId,
            boardId = boardId,
            prompt = "Teach quadratics",
            toolCalls = listOf(
                AiToolCall.SetPageBackground("tc_1", AiPageTarget.Existing(pageId), PageBackground.PLAIN),
                AiToolCall.SetPageBackground("tc_2", AiPageTarget.Existing(pageId), PageBackground.RULED),
                AiToolCall.SetPageTitle("tc_3", AiPageTarget.Existing(pageId), "Quadratic Formula"),
                AiToolCall.AddText(
                    "tc_4",
                    AiPageTarget.Existing(pageId),
                    Bounds(80.0, 80.0, 600.0, 100.0),
                    "Solve ax^2 + bx + c = 0",
                    TextStyle(TextFont.PRINT, ink, 36.0),
                ),
                AiToolCall.AddShape(
                    "tc_5",
                    AiPageTarget.Existing(pageId),
                    Bounds(80.0, 200.0, 300.0, 120.0),
                    ShapeKind.RECTANGLE,
                    ShapeStyle(stroke = accent, strokeWidth = 4.0),
                ),
                AiToolCall.AddEquation(
                    "tc_6",
                    AiPageTarget.Existing(pageId),
                    Bounds(80.0, 360.0, 500.0, 100.0),
                    """x = \frac{-b \pm \sqrt{b^2-4ac}}{2a}""",
                    TextStyle(TextFont.PRINT, ink, 40.0),
                ),
                AiToolCall.CreatePage("tc_7", PageBackground.GRID, "Practice"),
            ),
        )

        val ops = useCase(draft)
        assertEquals(6, ops.size)
        assertEquals(ops, writer.appended)
        assertTrue(ops.all { it.author == Author.Ai(runId) && it.revertsOpId == null })
        assertTrue(ops[0] is CanvasOp.SetPageBackground && ops[0].groupId == null)
        assertTrue(ops[1] is CanvasOp.SetPageTitle && ops[1].groupId == null)
        val sharedGroupId = ops[2].groupId
        assertTrue(sharedGroupId != null)
        assertEquals(listOf(sharedGroupId, sharedGroupId, sharedGroupId), ops.subList(2, 5).map { it.groupId })
        assertTrue(ops.subList(2, 5).all { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertTrue((ops[2] as CanvasOp.AddElement).element is Element.Text)
        assertTrue((ops[3] as CanvasOp.AddElement).element is Element.Shape)
        assertTrue((ops[4] as CanvasOp.AddElement).element is Element.Equation)
        val createdPage = ops[5] as CanvasOp.CreatePage
        assertNull(createdPage.groupId)
        assertEquals(PageSpec(index = 1, background = PageBackground.GRID, title = "Practice"), createdPage.page)
    }

    @Test
    fun `AcceptAiDraftUseCase rejects unknown pageId without writing`() = runTest {
        val writer = RecordingOpLogWriter()
        val useCase =
            AcceptAiDraftUseCase(singleBoardReader(sampleBoard()), writer, SequentialIdGenerator(), fixedClock)
        val badDraft = AiDraft(
            runId = runId,
            boardId = boardId,
            prompt = "Bad page ref",
            toolCalls = listOf(
                AiToolCall.AddText(
                    "tc_bad",
                    AiPageTarget.Existing(PageId("p_missing")),
                    Bounds(10.0, 10.0, 100.0, 50.0),
                    "Hello",
                    TextStyle(TextFont.PRINT, ink, 24.0),
                ),
            ),
        )

        assertFailsWith<IllegalArgumentException> { useCase(badDraft) }
        assertTrue(writer.appended.isEmpty())
    }

    @Test
    fun `AiToolCall validates bounds and toolCallId prefix`() {
        assertFailsWith<IllegalArgumentException> {
            AiToolCall.AddText(
                "bad_id",
                AiPageTarget.Existing(pageId),
                Bounds(0.0, 0.0, 100.0, 50.0),
                "Hi",
                TextStyle(TextFont.PRINT, ink),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            AiToolCall.AddShape(
                "tc_oob",
                AiPageTarget.Existing(pageId),
                Bounds(1700.0, 0.0, 100.0, 50.0),
                ShapeKind.LINE,
                ShapeStyle(stroke = ink),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            AiToolCall.CreatePage(
                toolCallId = "tc_badver",
                background = PageBackground.PLAIN,
                tempPageId = TempPageId("tmp_p2"),
                schemaVersion = AGENT_TOOLS_SCHEMA_VERSION,
            )
        }
        assertFailsWith<IllegalArgumentException> { TempPageId("p_wrongprefix") }
        val cleared = AiToolCall.SetPageTitle("tc_clr", AiPageTarget.Existing(pageId), null)
        assertNull(cleared.title)
    }

    @Test
    fun `AcceptAiDraftUseCase resolves tempPageId sequentially and filters selectedToolCallIds`() = runTest {
        val writer = RecordingOpLogWriter()
        val idGen = SequentialIdGenerator()
        val useCase = AcceptAiDraftUseCase(singleBoardReader(sampleBoard()), writer, idGen, fixedClock)
        val tmp = TempPageId("tmp_page2")
        val style = TextStyle(TextFont.PRINT, ink, 32.0)
        val draft = AiDraft(
            runId = runId,
            boardId = boardId,
            prompt = "Multi-page lesson",
            toolCalls = listOf(
                AiToolCall.CreatePage("tc_p2", PageBackground.RULED, "Practice", tempPageId = tmp),
                AiToolCall.AddText("tc_t1", AiPageTarget.Temp(tmp), Bounds(40.0, 40.0, 300.0, 80.0), "Keep", style),
                AiToolCall.AddText("tc_t2", AiPageTarget.Temp(tmp), Bounds(40.0, 140.0, 300.0, 80.0), "Skip", style),
                AiToolCall.AddText("tc_t3", AiPageTarget.Temp(tmp), Bounds(40.0, 240.0, 300.0, 80.0), "Keep 2", style),
            ),
        )

        val ops = useCase(draft, selectedToolCallIds = setOf("tc_p2", "tc_t1", "tc_t3"))
        assertEquals(3, ops.size)
        val createdPage = ops[0] as CanvasOp.CreatePage
        assertEquals(PageSpec(1, PageBackground.RULED, "Practice"), createdPage.page)
        val add1 = ops[1] as CanvasOp.AddElement
        val add2 = ops[2] as CanvasOp.AddElement
        assertEquals(createdPage.pageId, add1.pageId)
        assertEquals(createdPage.pageId, add2.pageId)
        assertTrue(add1.groupId != null && add1.groupId == add2.groupId)
    }

    @Test
    fun `AcceptAiDraftUseCase rejects duplicate forward and dangling tempPageId without writing`() = runTest {
        val writer = RecordingOpLogWriter()
        val useCase =
            AcceptAiDraftUseCase(singleBoardReader(sampleBoard()), writer, SequentialIdGenerator(), fixedClock)
        val tmp = TempPageId("tmp_page2")
        val style = TextStyle(TextFont.PRINT, ink, 32.0)

        val duplicate = AiDraft(
            runId,
            boardId,
            "Dup",
            listOf(
                AiToolCall.CreatePage("tc_a", PageBackground.PLAIN, tempPageId = tmp),
                AiToolCall.CreatePage("tc_b", PageBackground.GRID, tempPageId = tmp),
            ),
        )
        assertFailsWith<IllegalArgumentException> { useCase(duplicate) }

        val forward = AiDraft(
            runId,
            boardId,
            "Fwd",
            listOf(
                AiToolCall.AddText("tc_t", AiPageTarget.Temp(tmp), Bounds(10.0, 10.0, 100.0, 40.0), "Early", style),
                AiToolCall.CreatePage("tc_p", PageBackground.PLAIN, tempPageId = tmp),
            ),
        )
        assertFailsWith<IllegalArgumentException> { useCase(forward) }

        val danglingSelection = AiDraft(
            runId,
            boardId,
            "Dangling",
            listOf(
                AiToolCall.CreatePage("tc_p", PageBackground.PLAIN, tempPageId = tmp),
                AiToolCall.AddText("tc_t", AiPageTarget.Temp(tmp), Bounds(10.0, 10.0, 100.0, 40.0), "Orphan", style),
            ),
        )
        assertFailsWith<IllegalArgumentException> {
            useCase(danglingSelection, selectedToolCallIds = setOf("tc_t"))
        }
        assertTrue(writer.appended.isEmpty())
    }

    @Test
    fun `UndoUseCase and RedoUseCase revert accepted AI element group as teacher`() = runTest {
        val log = mutableListOf<CanvasOp>()
        val idGen = SequentialIdGenerator()
        val teacherId = UserId("u_teacher01")
        val teacher = Author.Teacher(teacherId)
        log.add(
            CanvasOp.CreatePage(
                idGen.nextOpId(),
                boardId,
                pageId,
                Author.System(SystemReason.TEMPLATE),
                PageSpec(0, PageBackground.PLAIN),
                fixedInstant,
            ),
        )
        val reader = object : OpLogReader {
            override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = flowOf(log.toList())
            override suspend fun getOps(boardId: BoardId): List<CanvasOp> = log.toList()
        }
        val writer = object : OpLogWriter {
            override suspend fun append(op: CanvasOp) {
                log.add(op)
            }
            override suspend fun appendAll(ops: List<CanvasOp>) {
                log.addAll(ops)
            }
        }
        val accept = AcceptAiDraftUseCase(singleBoardReader(sampleBoard()), writer, idGen, fixedClock)
        val style = TextStyle(TextFont.PRINT, ink, 24.0)
        val target = AiPageTarget.Existing(pageId)
        val aiOps = accept(
            AiDraft(
                runId,
                boardId,
                "Add two notes",
                listOf(
                    AiToolCall.AddText("tc_a", target, Bounds(10.0, 10.0, 200.0, 60.0), "One", style),
                    AiToolCall.AddText("tc_b", target, Bounds(10.0, 90.0, 200.0, 60.0), "Two", style),
                ),
            ),
        )
        assertEquals(2, aiOps.size)
        assertEquals(aiOps[0].groupId, aiOps[1].groupId)
        assertTrue(aiOps[0].groupId != null)

        val dispatchers = object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
        val teacherProvider = object : TeacherIdProvider {
            override suspend fun getOrCreateTeacherId(): UserId = teacherId
        }
        assertFailsWith<IllegalStateException> {
            UndoUseCase(reader, writer, idGen, dispatchers, fixedClock).undoGroup(boardId)
        }
        val undone = UndoUseCase(reader, writer, idGen, dispatchers, fixedClock, teacherProvider).undoGroup(boardId)
        assertTrue(undone.size == 2 && undone.all { it.author == teacher })
        assertTrue(UndoRedoHistory.rebuild(boardId, log).aiAuthoredElementIds.isEmpty())

        val redone = RedoUseCase(reader, writer, idGen, dispatchers, fixedClock, teacherProvider).redoGroup(boardId)
        assertTrue(redone.size == 2 && redone.all { it.author == teacher })
        assertEquals(2, UndoRedoHistory.rebuild(boardId, log).aiAuthoredElementIds.size)
    }

    private fun sampleBoard(): Board = Board(
        id = boardId,
        title = "Algebra",
        pages = listOf(Page(id = pageId, background = PageBackground.PLAIN)),
    )

    private fun singleBoardReader(board: Board): BoardReader = object : BoardReader {
        override fun observeBoardIds(): Flow<List<BoardId>> = flowOf(listOf(board.id))
        override fun observeBoard(boardId: BoardId): Flow<Board?> = flowOf(board.takeIf { it.id == boardId })
        override suspend fun getBoard(boardId: BoardId): Board? = board.takeIf { it.id == boardId }
    }

    private class RecordingAiProvider(override val isConfigured: Boolean, private val events: List<AiStreamEvent>) :
        AiProvider {
        val requests = mutableListOf<AiRunRequest>()
        override fun streamRun(request: AiRunRequest): Flow<AiStreamEvent> {
            requests.add(request)
            return if (events.isEmpty()) emptyFlow() else flowOf(*events.toTypedArray())
        }
    }

    private class RecordingOpLogWriter : OpLogWriter {
        val appended = mutableListOf<CanvasOp>()
        override suspend fun append(op: CanvasOp) {
            appended.add(op)
        }

        override suspend fun appendAll(ops: List<CanvasOp>) {
            appended.addAll(ops)
        }
    }

    private class SequentialIdGenerator : IdGenerator {
        private val random = Random(42)
        private var counter = 1
        override fun nextOpId(): OpId = OpId(Ulid.generate(1_700_000_000_000L + counter++, random))
        override fun nextGroupId(): GroupId = GroupId(Ulid.generate(1_700_000_100_000L + counter++, random))
        override fun nextBoardId(): BoardId = BoardId("b_${counter++}")
        override fun nextPageId(): PageId = PageId("p_${counter++}")
        override fun nextElementId(): ElementId = ElementId("e_${counter++}")
        override fun nextAssetId(): AssetId = AssetId("a_${counter++}")
        override fun nextUserId(): UserId = UserId("u_${counter++}")
        override fun nextRunId(): RunId = RunId("run_${counter++}")
    }
}
