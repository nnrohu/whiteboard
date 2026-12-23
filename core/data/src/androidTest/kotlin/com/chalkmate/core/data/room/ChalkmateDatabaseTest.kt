package com.chalkmate.core.data.room

import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.Trace
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.data.repository.OpLogTransactionRunner
import com.chalkmate.core.data.repository.RoomBoardDeleter
import com.chalkmate.core.data.repository.RoomBoardRepository
import com.chalkmate.core.data.repository.RoomBoardSummaryReader
import com.chalkmate.core.data.repository.RoomPageOpReader
import com.chalkmate.core.data.repository.fileDryPageCacheCleaner
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.derivedFilesFolderName
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FixtureBoards
import com.chalkmate.core.testing.api.PageFirstFixtureLogs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class ChalkmateDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: ChalkmateDatabase
    private lateinit var repository: RoomBoardRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder<ChalkmateDatabase>(context)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        repository = createRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun daoPersistsAndOrdersOpsPerBoardAndRejectsDuplicateOpId() = runTest {
        val dao = db.canvasOpDao()
        val ops = FixtureBoards.severalPagesOps()
        val boardId = ops.first().boardId
        val entities = ops.map { op ->
            CanvasOpEntity(
                opId = op.opId.value,
                boardId = op.boardId.value,
                payloadJson = CanvasOpJson.encodeOp(op),
                pageId = op.pageId?.value,
            )
        }

        dao.insertAll(entities)

        val rows = dao.getByBoardId(boardId.value)
        assertEquals(ops.size, rows.size)
        assertEquals((1L..ops.size.toLong()).toList(), rows.map { it.seq })
        assertEquals(ops.map { it.pageId?.value }, rows.map { it.pageId })
        assertEquals(ops, rows.map { CanvasOpJson.decodeOp(it.payloadJson) })
        assertEquals(rows, dao.observeByBoardId(boardId.value).first())
        assertEquals(listOf(boardId.value), dao.observeBoardIds().first())

        assertFailsWith<SQLiteException> { dao.insertAll(listOf(entities.first().copy(seq = 0L))) }
    }

    @Test
    fun repositoryCommitsTransactionRollsBackInvalidBatchAndRejectsUpdatesAndDeletes() = runTest {
        val severalOps = FixtureBoards.severalPagesOps()
        val boardId = severalOps.first().boardId
        val undoOp = severalOps.last() as CanvasOp.AddElement
        assertNull(repository.getBoard(boardId))

        repository.append(severalOps.first())
        repository.appendAll(severalOps.drop(1).dropLast(1))
        val beforeRollback = repository.getOps(boardId)

        val badTarget = undoOp.copy(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T00"),
            revertsOpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T99"),
        )
        assertFailsWith<InvalidCanvasOpException> { repository.appendAll(listOf(undoOp, badTarget)) }
        assertEquals(beforeRollback, repository.getOps(boardId))

        repository.append(undoOp)
        val expectedBoard = BoardReducer.reduce(boardId, severalOps)
        assertEquals(severalOps, repository.getOps(boardId))
        assertEquals(expectedBoard, repository.getBoard(boardId))
        assertEquals(expectedBoard, repository.observeBoard(boardId).first())

        val writableDb = db.openHelper.writableDatabase
        val updateError = assertFailsWith<SQLiteException> {
            writableDb.execSQL("UPDATE canvas_ops SET payload_json = '{}' WHERE seq = 1")
        }
        assertTrue("append-only" in updateError.message.orEmpty())

        val deleteError = assertFailsWith<SQLiteException> {
            writableDb.execSQL("DELETE FROM canvas_ops WHERE seq = 1")
        }
        assertTrue("append-only" in deleteError.message.orEmpty())
        assertEquals(severalOps, repository.getOps(boardId))
    }

    @Test
    fun fileBackedDatabaseRetainsCommittedOpsAcrossReopen() = runTest {
        val dbName = "chalkmate-test-reopen.db"
        context.deleteDatabase(dbName)
        val ops = FixtureBoards.onePageOfStrokesOps()
        val boardId = ops.first().boardId

        val firstDb = Room.databaseBuilder<ChalkmateDatabase>(context, dbName)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        try {
            createRepository(firstDb).appendAll(ops)
        } finally {
            firstDb.close()
        }

        val reopenedDb = Room.databaseBuilder<ChalkmateDatabase>(context, dbName)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        try {
            val reopenedRepo = createRepository(reopenedDb)
            assertEquals(ops, reopenedRepo.getOps(boardId))
            assertNotNull(reopenedRepo.getBoard(boardId))
            assertEquals(BoardReducer.reduce(boardId, ops), reopenedRepo.getBoard(boardId))
        } finally {
            reopenedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun summariesUpdateTransactionallyRebuildAfterClearAndPageRevisionIgnoresBoardOps() = runTest {
        val boardAOps = BoardFixtureLogs.renamedBoard()
        val boardA = boardAOps.first().boardId
        val pageA0 = checkNotNull(boardAOps.first().pageId)
        val boardBOps = BoardFixtureLogs.titledBoard()
        val boardB = boardBOps.first().boardId
        val pageB0 = checkNotNull(boardBOps.first().pageId)
        val summaryReader = createSummaryReader(db)

        repository.appendAll(boardAOps)
        repository.appendAll(boardBOps)

        val expectedA = summaryReader.getSummary(boardA)
        assertNotNull(expectedA)
        assertEquals(BoardFixtureLogs.RENAMED_BOARD_TITLE, expectedA.title)
        assertEquals(1, expectedA.pageCount)
        assertEquals(boardAOps.size.toLong(), expectedA.lastSeq)

        // Append a second page and rename to verify live updates + PageRevisionReader ignores set_board_title.
        val pageA1 = PageId("p_secondPage0001")
        val teacher = boardAOps.last().author as Author.Teacher
        val tNext = boardAOps.last().createdAt + 1.seconds
        val addPageOp = CanvasOp.CreatePage(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8TP1"),
            boardId = boardA,
            pageId = pageA1,
            author = teacher,
            page = PageSpec(index = 1, background = PageBackground.PLAIN),
            createdAt = tNext,
        )
        val renameOp = CanvasOp.SetBoardTitle(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8TP2"),
            boardId = boardA,
            author = teacher,
            title = "Updated Title",
            createdAt = tNext + 1.seconds,
        )
        repository.appendAll(listOf(addPageOp, renameOp))

        val expectedUpdated = summaryReader.getSummary(boardA)
        assertEquals("Updated Title", expectedUpdated?.title)
        assertEquals(2, expectedUpdated?.pageCount)
        val allBeforeClear = summaryReader.observeSummaries().first()

        val expectedSeqA0 = boardAOps.size.toLong()
        val expectedSeqA1 = (boardAOps.size + boardBOps.size + 1).toLong()
        assertEquals(PageRevision(boardA, pageA0, expectedSeqA0), summaryReader.getPageRevision(boardA, pageA0))
        assertEquals(PageRevision(boardA, pageA1, expectedSeqA1), summaryReader.getPageRevision(boardA, pageA1))
        assertNull(summaryReader.getPageRevision(boardA, PageId("p_missingPage001")))
        assertEquals(
            PageRevision(boardB, pageB0, (boardAOps.size + 1).toLong()),
            summaryReader.getPageRevision(boardB, pageB0),
        )

        // Wipe board_summaries and verify automatic rebuild returns the identical list.
        db.openHelper.writableDatabase.execSQL("DELETE FROM board_summaries")
        assertEquals(allBeforeClear, summaryReader.observeSummaries().first())
    }

    @Test
    fun setPageBackgroundPersistsBumpsRevisionAndReadsBackViaPageOpReader() = runTest {
        val boardOps = BoardFixtureLogs.titledBoard()
        val boardId = boardOps.first().boardId
        val pageId = checkNotNull(boardOps.first().pageId)
        val teacher = Author.Teacher(com.chalkmate.core.model.UserId("u_teacherBg"))
        val summaryReader = createSummaryReader(db)
        val pageOpReader = RoomPageOpReader(db.canvasOpDao(), TestIoDispatchers)

        repository.appendAll(boardOps)
        val revisionBefore = checkNotNull(summaryReader.getPageRevision(boardId, pageId))

        val setBgOp = CanvasOp.SetPageBackground(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8TB9"),
            boardId = boardId,
            pageId = pageId,
            author = teacher,
            background = PageBackground.DOTS,
            createdAt = boardOps.last().createdAt + 1.seconds,
        )
        repository.append(setBgOp)

        val revisionAfter = checkNotNull(summaryReader.getPageRevision(boardId, pageId))
        assertTrue(revisionAfter.lastSeq > revisionBefore.lastSeq)
        val pageOps = pageOpReader.getPageOps(boardId, pageId)
        assertTrue(pageOps.contains(setBgOp))
        assertEquals(PageBackground.DOTS, BoardReducer.reduce(boardId, pageOps).pages.single().background)
    }

    @Test
    fun guardedDeleteRemovesOnlyTargetBoardAndRollsBackOnMidTransactionFailure() = runTest {
        val boardAOps = BoardFixtureLogs.renamedBoard()
        val boardA = boardAOps.first().boardId
        val pageA = checkNotNull(boardAOps.first().pageId)
        val boardBOps = BoardFixtureLogs.titledBoard()
        val boardB = boardBOps.first().boardId
        val pageB = checkNotNull(boardBOps.first().pageId)
        val summaryReader = createSummaryReader(db)
        val settings = FakeSessionSettingsRepository()
        val dryPagesDir = File(context.cacheDir, "dry_pages_test_${System.nanoTime()}")
        dryPagesDir.mkdirs()
        try {
            val cachedPng = File(dryPagesDir, "${boardA.derivedFilesFolderName()}/rev_aa_bb.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val otherBoardPng = File(dryPagesDir, "${boardB.derivedFilesFolderName()}/rev_cc_dd.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(4))
            }
            repository.appendAll(boardAOps)
            repository.appendAll(boardBOps)
            settings.updateSettings { it.withLastLocation(boardB, pageB).withLastLocation(boardA, pageA) }
            val beforeSettings = settings.getSettings()
            val beforeSummaryA = summaryReader.getSummary(boardA)

            // Mid-transaction failure rolls back real SQLite delete and leaves derived state intact.
            val delegateDao = db.boardDeleteDao()
            val failingDao = object : BoardDeleteDao by delegateDao {
                override suspend fun deleteSummaryForBoard(boardId: String): Int = error("simulated mid-delete failure")
            }
            val failingDeleter = RoomBoardDeleter(
                deleteDao = failingDao,
                transactions = OpLogTransactionRunner { block -> db.withTransaction(block) },
                boardRepository = repository,
                dryPageCacheCleaner = fileDryPageCacheCleaner(dryPagesDir),
                sessionSettingsRepository = settings,
                dispatchers = TestIoDispatchers,
            )
            assertFailsWith<IllegalStateException> { failingDeleter(boardA) }
            assertEquals(boardAOps.size, db.canvasOpDao().getByBoardId(boardA.value).size)
            assertEquals(beforeSummaryA, summaryReader.getSummary(boardA))
            assertEquals(0, queryGuardCount())
            assertTrue(cachedPng.exists())
            assertEquals(beforeSettings, settings.getSettings())

            // Happy-path guarded delete removes only board A and only board A's saved page images.
            val deleter = RoomBoardDeleter(
                deleteDao = delegateDao,
                transactions = OpLogTransactionRunner { block -> db.withTransaction(block) },
                boardRepository = repository,
                dryPageCacheCleaner = fileDryPageCacheCleaner(dryPagesDir),
                sessionSettingsRepository = settings,
                dispatchers = TestIoDispatchers,
            )
            deleter(boardA)
            assertTrue(db.canvasOpDao().getByBoardId(boardA.value).isEmpty())
            assertNull(summaryReader.getSummary(boardA))
            assertEquals(0, queryGuardCount())
            assertFalse(cachedPng.parentFile?.exists() == true)
            assertTrue(otherBoardPng.exists())
            assertNull(repository.getBoard(boardA))
            assertNull(settings.getSettings().lastBoardId)
            assertTrue(settings.getSettings().startOnHome)
            assertEquals(mapOf(boardB to pageB), settings.getSettings().lastPageByBoard)
            assertEquals(BoardReducer.reduce(boardB, boardBOps), repository.getBoard(boardB))
            assertEquals(listOf(boardB), summaryReader.observeSummaries().first().map { it.id })
        } finally {
            dryPagesDir.deleteRecursively()
        }
    }

    @Test
    fun pageOpReaderQueriesIndexedPageRowsAndDecodesOnlyRequestedPage() = runTest {
        val ops = PageFirstFixtureLogs.deletedPageBoard()
        val boardId = ops.first().boardId
        val (p0, p1) = ops.mapNotNull { it.pageId }.distinct()
        repository.appendAll(ops)
        val decoded = mutableListOf<String>()
        val pageReader = RoomPageOpReader(
            opDao = db.canvasOpDao(),
            dispatchers = TestIoDispatchers,
            decodeOp = { json ->
                decoded += json
                CanvasOpJson.decodeOp(json)
            },
        )
        val fullBoard = checkNotNull(repository.getBoard(boardId))

        val p0Ops = pageReader.getPageOps(boardId, p0)
        assertEquals(ops.count { it.pageId == p0 }, decoded.size)
        val p0Reduced = BoardReducer.reduce(
            boardId,
            p0Ops.map { if (it is CanvasOp.CreatePage) it.copy(page = it.page.copy(index = 0)) else it },
        ).pages.single()
        assertEquals(fullBoard.pages.single { it.id == p0 }, p0Reduced)

        decoded.clear()
        val p1Ops = pageReader.getPageOps(boardId, p1)
        assertEquals(ops.count { it.pageId == p1 }, decoded.size)
        val p1Reduced = BoardReducer.reduce(
            boardId,
            p1Ops.map { if (it is CanvasOp.CreatePage) it.copy(page = it.page.copy(index = 0)) else it },
        ).pages.singleOrNull()
        assertNull(p1Reduced)
    }

    @Test
    fun measureSummaryUpdateCostOnThousandStrokeBoard() = runTest {
        val dbName = "chalkmate-s4-07-summary-bench.db"
        context.deleteDatabase(dbName)
        val benchDb = Room.databaseBuilder<ChalkmateDatabase>(context, dbName)
            .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
            .build()
        val summarySamplesNs = LongArray(SUMMARY_BENCH_SAMPLES)
        val fullAppendSamplesNs = LongArray(SUMMARY_BENCH_SAMPLES)
        var traceStartNs = 0L
        var traceCalls = 0
        val benchRepo = RoomBoardRepository(
            dao = benchDb.canvasOpDao(),
            summaryDao = benchDb.boardSummaryDao(),
            transactions = OpLogTransactionRunner { block -> benchDb.withTransaction(block) },
            dispatchers = TestIoDispatchers,
            beginTrace = { section ->
                Trace.beginSection(section)
                traceStartNs = System.nanoTime()
            },
            endTrace = {
                val elapsed = System.nanoTime() - traceStartNs
                Trace.endSection()
                if (traceCalls >= SUMMARY_BENCH_WARMUP) {
                    summarySamplesNs[traceCalls - SUMMARY_BENCH_WARMUP] = elapsed
                }
                traceCalls++
            },
        )
        try {
            val seedOps = FixtureBoards.thousandStrokeBoardOps()
            val boardId = seedOps.first().boardId
            val pageId = checkNotNull(seedOps.first().pageId)
            val teacher = seedOps.last().author as Author.Teacher
            benchRepo.appendAll(seedOps)
            traceCalls = 0
            val baseTime = seedOps.last().createdAt
            repeat(SUMMARY_BENCH_WARMUP + SUMMARY_BENCH_SAMPLES) { idx ->
                val stroke = Element.Stroke(
                    id = ElementId("e_bench${idx.toString().padStart(4, '0')}"),
                    bounds = Bounds(10.0, 10.0, 20.0, 20.0),
                    brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
                    points = listOf(StrokePoint(10.0, 10.0, 0.5, 0L), StrokePoint(30.0, 30.0, 0.5, 8L)),
                )
                val op = CanvasOp.AddElement(
                    opId = OpId("01J9ZQ4X7M2K8B3N5P6R9S${idx.toString().padStart(4, '0')}"),
                    boardId = boardId,
                    pageId = pageId,
                    author = teacher,
                    element = stroke,
                    createdAt = baseTime + (idx + 1).seconds,
                )
                val appendStart = System.nanoTime()
                benchRepo.append(op)
                val appendElapsed = System.nanoTime() - appendStart
                if (idx >= SUMMARY_BENCH_WARMUP) {
                    fullAppendSamplesNs[idx - SUMMARY_BENCH_WARMUP] = appendElapsed
                }
            }
            val sortedSummary = summarySamplesNs.sorted()
            val sortedAppend = fullAppendSamplesNs.sorted()
            val medianSummaryMs = sortedSummary[SUMMARY_BENCH_SAMPLES / 2] / 1_000_000.0
            val p90SummaryMs = sortedSummary[(SUMMARY_BENCH_SAMPLES * 9) / 10] / 1_000_000.0
            val maxSummaryMs = sortedSummary.last() / 1_000_000.0
            val medianAppendMs = sortedAppend[SUMMARY_BENCH_SAMPLES / 2] / 1_000_000.0
            Log.i(
                "S4_07_BENCH",
                "summaryUpdate n=$SUMMARY_BENCH_SAMPLES median=${"%.3f".format(medianSummaryMs)}ms " +
                    "p90=${"%.3f".format(p90SummaryMs)}ms max=${"%.3f".format(maxSummaryMs)}ms " +
                    "fullAppendMedian=${"%.3f".format(medianAppendMs)}ms",
            )
            assertTrue(medianSummaryMs >= 0.0)
        } finally {
            benchDb.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun queryGuardCount(): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM board_deletions").use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private fun createRepository(database: ChalkmateDatabase): RoomBoardRepository = RoomBoardRepository(
        dao = database.canvasOpDao(),
        summaryDao = database.boardSummaryDao(),
        transactions = OpLogTransactionRunner { block -> database.withTransaction(block) },
        dispatchers = TestIoDispatchers,
    )

    private fun createSummaryReader(database: ChalkmateDatabase): RoomBoardSummaryReader = RoomBoardSummaryReader(
        opDao = database.canvasOpDao(),
        summaryDao = database.boardSummaryDao(),
        transactions = OpLogTransactionRunner { block -> database.withTransaction(block) },
        dispatchers = TestIoDispatchers,
    )
}

private object TestIoDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

private const val SUMMARY_BENCH_WARMUP = 5
private const val SUMMARY_BENCH_SAMPLES = 50
