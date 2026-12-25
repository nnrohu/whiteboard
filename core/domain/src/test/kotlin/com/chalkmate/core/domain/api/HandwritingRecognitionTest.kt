package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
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
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class HandwritingRecognitionTest {
    @Test
    fun `language code parser accepts canonical and BCP-47 tags`() {
        assertEquals(HandwritingLanguage.ENGLISH, HandwritingLanguage.fromCodeOrNull("en"))
        assertEquals(HandwritingLanguage.ENGLISH, HandwritingLanguage.fromCodeOrNull("EN-us"))
        assertEquals(HandwritingLanguage.HINDI, HandwritingLanguage.fromCodeOrNull("hi"))
        assertEquals(HandwritingLanguage.HINDI, HandwritingLanguage.fromCodeOrNull("hi-IN"))
        assertNull(HandwritingLanguage.fromCodeOrNull("fr"))
        assertNull(HandwritingLanguage.fromCodeOrNull(null))
    }

    @Test
    fun `UpdateHandwritingLanguageUseCase persists selected language`() = runTest {
        val settings = TestSettingsRepo()
        val useCase = UpdateHandwritingLanguageUseCase(settings)
        assertEquals(HandwritingLanguage.ENGLISH, settings.getSettings().handwritingLanguage)
        useCase(HandwritingLanguage.HINDI)
        assertEquals(HandwritingLanguage.HINDI, settings.getSettings().handwritingLanguage)
    }

    @Test
    fun `returns ModelNotDownloaded without mutating board when pack is missing`() = runTest {
        val env = TestEnv(downloaded = emptySet(), recognizeResult = Result.success("Hello"))
        val result = env.useCase(env.boardId, env.pageId, setOf(env.stroke1.id, env.stroke2.id)).getOrThrow()
        assertEquals(RecognizeStrokesResult.ModelNotDownloaded(HandwritingLanguage.ENGLISH), result)
        assertEquals(3, env.repo.getBoard(env.boardId)!!.pages.first().elements.size)
    }

    @Test
    fun `rejects empty and mixed non-stroke selections`() = runTest {
        val env = TestEnv(downloaded = setOf(HandwritingLanguage.ENGLISH), recognizeResult = Result.success("Hello"))
        assertEquals(
            RecognizeStrokesResult.InvalidSelection,
            env.useCase(env.boardId, env.pageId, emptySet()).getOrThrow(),
        )
        assertEquals(
            RecognizeStrokesResult.InvalidSelection,
            env.useCase(env.boardId, env.pageId, setOf(env.stroke1.id, env.shape.id)).getOrThrow(),
        )
    }

    @Test
    fun `returns Unrecognized on blank or failed recognition without mutating page`() = runTest {
        val blankEnv = TestEnv(downloaded = setOf(HandwritingLanguage.ENGLISH), recognizeResult = Result.success("  "))
        assertEquals(
            RecognizeStrokesResult.Unrecognized,
            blankEnv.useCase(blankEnv.boardId, blankEnv.pageId, setOf(blankEnv.stroke1.id)).getOrThrow(),
        )
        assertEquals(3, blankEnv.repo.getBoard(blankEnv.boardId)!!.pages.first().elements.size)

        val failEnv = TestEnv(
            downloaded = setOf(HandwritingLanguage.HINDI),
            language = HandwritingLanguage.HINDI,
            recognizeResult = Result.failure(IllegalStateException("boom")),
        )
        assertEquals(
            RecognizeStrokesResult.Unrecognized,
            failEnv.useCase(failEnv.boardId, failEnv.pageId, setOf(failEnv.stroke1.id)).getOrThrow(),
        )
    }

    @Test
    fun `replaces pure strokes atomically under one group and single undo restores exact strokes`() = runTest {
        val env = TestEnv(
            downloaded = setOf(HandwritingLanguage.HINDI),
            language = HandwritingLanguage.HINDI,
            recognizeResult = Result.success("  नमस्ते  "),
        )
        val result = env.useCase(env.boardId, env.pageId, setOf(env.stroke1.id, env.stroke2.id)).getOrThrow()
        val converted = assertIs<RecognizeStrokesResult.Converted>(result)
        assertEquals("नमस्ते", converted.element.text)
        assertEquals(HandwritingLanguage.HINDI, converted.language)
        assertEquals(TextFont.HAND, converted.element.style.font)
        assertEquals(ColorToken("ink.blue"), converted.element.style.color)

        val pageAfter = env.repo.getBoard(env.boardId)!!.pages.first()
        assertEquals(listOf(env.shape.id, converted.element.id), pageAfter.elements.map { it.id })

        val appended = env.repo.ops.takeLast(3)
        assertEquals(1, appended.mapNotNull { it.groupId }.distinct().size)

        val snapshot = UndoRedoHistory.rebuild(env.boardId, env.repo.ops)
        val undoOps = assertNotNull(snapshot.nextUndoGroup).toCanvasOps(
            groupId = env.ids.nextGroupId(),
            nextOpId = env.ids::nextOpId,
            createdAt = TestClock.now(),
        )
        env.repo.appendAll(undoOps)
        val restored = env.repo.getBoard(env.boardId)!!.pages.first().elements.map { it.id }
        assertTrue(env.stroke1.id in restored && env.stroke2.id in restored && env.shape.id in restored)
        assertTrue(converted.element.id !in restored)
    }

    @Test
    fun `rethrows CancellationException from recognizer`() = runTest {
        val env = TestEnv(
            downloaded = setOf(HandwritingLanguage.ENGLISH),
            recognizeBlock = { _, _ -> throw CancellationException("cancelled") },
        )
        assertFailsWith<CancellationException> {
            env.useCase(env.boardId, env.pageId, setOf(env.stroke1.id))
        }
    }

    @Test
    fun `checked exception during isModelDownloaded degrades to ModelNotDownloaded`() = runTest {
        val env = TestEnv(
            downloaded = emptySet(),
            isDownloadedBlock = { throw java.io.IOException("simulated MlKitException") },
        )
        val result = env.useCase(env.boardId, env.pageId, setOf(env.stroke1.id)).getOrThrow()
        assertEquals(RecognizeStrokesResult.ModelNotDownloaded(HandwritingLanguage.ENGLISH), result)
        assertEquals(3, env.repo.getBoard(env.boardId)!!.pages.first().elements.size)
    }

    private class TestEnv(
        downloaded: Set<HandwritingLanguage>,
        language: HandwritingLanguage = HandwritingLanguage.ENGLISH,
        recognizeResult: Result<String?> = Result.success("Hello"),
        recognizeBlock: (suspend (List<Element.Stroke>, HandwritingLanguage) -> Result<String?>)? = null,
        isDownloadedBlock: (suspend (HandwritingLanguage) -> Boolean)? = null,
    ) {
        val ids = TestIds()
        val teacherId = ids.nextUserId()
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        val repo = TestBoardRepo()
        val settings = TestSettingsRepo(SessionSettings(handwritingLanguage = language))
        val stroke1 = makeStroke(ids.nextElementId(), 100.0, 200.0, "ink.blue")
        val stroke2 = makeStroke(ids.nextElementId(), 220.0, 200.0, "ink.red")
        val shape = Element.Shape(
            id = ids.nextElementId(),
            bounds = Bounds(50.0, 50.0, 80.0, 80.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.default")),
        )
        val modelManager = object : HandwritingModelManager {
            override fun observeModelStates(): Flow<Map<HandwritingLanguage, HandwritingModelState>> = MutableStateFlow(
                HandwritingLanguage.entries.associateWith {
                    if (it in downloaded) HandwritingModelState.Ready else HandwritingModelState.NotDownloaded
                },
            ).asStateFlow()

            override suspend fun isModelDownloaded(language: HandwritingLanguage): Boolean =
                isDownloadedBlock?.invoke(language) ?: (language in downloaded)
            override suspend fun downloadModel(language: HandwritingLanguage): Result<Unit> = Result.success(Unit)
            override suspend fun deleteModel(language: HandwritingLanguage): Result<Unit> = Result.success(Unit)
        }
        val recognizer = StrokeRecognizer { strokes, lang ->
            recognizeBlock?.invoke(strokes, lang) ?: recognizeResult
        }
        val useCase = RecognizeStrokesToTextUseCase(
            boardReader = repo,
            opLogWriter = repo,
            teacherIdProvider = object : TeacherIdProvider {
                override suspend fun getOrCreateTeacherId(): UserId = teacherId
            },
            idGenerator = ids,
            modelManager = modelManager,
            strokeRecognizer = recognizer,
            sessionSettingsRepository = settings,
            clock = TestClock,
        )

        init {
            val now = TestClock.now()
            val sys = Author.System(SystemReason.TEMPLATE)
            repo.seed(
                listOf(
                    CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, sys, PageSpec(0, PageBackground.PLAIN), now),
                    CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, sys, stroke1, now),
                    CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, sys, stroke2, now),
                    CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, sys, shape, now),
                ),
            )
        }

        private fun makeStroke(id: ElementId, x: Double, y: Double, color: String): Element.Stroke = Element.Stroke(
            id = id,
            bounds = Bounds(x, y, 80.0, 60.0),
            brush = Brush(BrushFamily.PEN, 4.5, ColorToken(color)),
            points = listOf(StrokePoint(x, y, t = 0L), StrokePoint(x + 80.0, y + 60.0, t = 120L)),
        )
    }

    private class TestSettingsRepo(initial: SessionSettings = SessionSettings()) : SessionSettingsRepository {
        private val flow = MutableStateFlow(initial)
        override fun observeSettings(): Flow<SessionSettings> = flow.asStateFlow()
        override suspend fun getSettings(): SessionSettings = flow.value
        override suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings) {
            flow.value = transform(flow.value)
        }
    }

    private class TestBoardRepo :
        BoardReader,
        OpLogWriter {
        val ops = mutableListOf<CanvasOp>()
        private val state = MutableStateFlow<Board?>(null)
        fun seed(initial: List<CanvasOp>) {
            ops += initial
            state.value = UndoRedoHistory.rebuild(initial.first().boardId, ops).board
        }
        override fun observeBoardIds(): Flow<List<BoardId>> = state.map { listOfNotNull(it?.id) }
        override fun observeBoard(boardId: BoardId): Flow<Board?> = state.map { it?.takeIf { b -> b.id == boardId } }
        override suspend fun getBoard(boardId: BoardId): Board? = state.value?.takeIf { it.id == boardId }
        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))
        override suspend fun appendAll(ops: List<CanvasOp>) {
            this.ops += ops
            state.value = UndoRedoHistory.rebuild(ops.first().boardId, this.ops).board
        }
    }

    private class TestIds : IdGenerator {
        private val ulid = UlidGenerator(TestClock, Random(42))
        override fun nextOpId(): OpId = ulid.nextOpId()
        override fun nextBoardId(): BoardId = ulid.nextBoardId()
        override fun nextPageId(): PageId = ulid.nextPageId()
        override fun nextElementId(): ElementId = ulid.nextElementId()
        override fun nextGroupId(): GroupId = ulid.nextGroupId()
        override fun nextUserId(): UserId = ulid.nextUserId()
        override fun nextRunId(): RunId = ulid.nextRunId()
    }

    private object TestClock : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_766_500_000_000L)
    }
}
