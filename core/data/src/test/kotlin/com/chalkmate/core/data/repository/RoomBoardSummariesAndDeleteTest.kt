package com.chalkmate.core.data.repository

import com.chalkmate.core.data.room.BoardSummaryEntity
import com.chalkmate.core.data.room.CanvasOpEntity
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UNSCOPED_DERIVED_FILES_FOLDER
import com.chalkmate.core.model.derivedFilesFolderName
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FixtureBoards
import com.chalkmate.core.testing.api.GroupFixtureLogs
import com.chalkmate.core.testing.api.PageFirstFixtureLogs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RoomBoardSummariesAndDeleteTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `appendAll updates board_summaries live across stroke, add page, delete page, rename, and ordering`() =
        runTest {
            val env = testEnv(testScheduler)
            val clock = FakeClock()
            val ids = FakeIdGenerator(clock, Random(SEED_LIVE_SUMMARY))
            val teacher = Author.Teacher(ids.nextUserId())
            val system = Author.System(SystemReason.TEMPLATE)

            val boardA = ids.nextBoardId()
            val pA0 = ids.nextPageId()
            val pA1 = ids.nextPageId()
            val boardB = ids.nextBoardId()
            val pB0 = ids.nextPageId()

            val t0 = clock.now()
            env.repo.appendAll(
                listOf(
                    createPage(ids, boardA, pA0, 0, system, t0),
                    setTitle(ids, boardA, system, "Lesson A", t0),
                ),
            )
            assertEquals(
                listOf(BoardSummary(boardA, "Lesson A", 1, t0, lastSeq = 2L, createdAt = t0)),
                env.summaryReader.observeSummaries().first(),
            )

            // Board B created later appears first.
            val t1 = t0 + 1.minutes
            env.repo.appendAll(listOf(createPage(ids, boardB, pB0, 0, system, t1)))
            assertEquals(listOf(boardB, boardA), env.summaryReader.observeSummaries().first().map { it.id })

            // Stroke on A moves A back to the top.
            val t2 = t1 + 1.minutes
            val stroke = newStroke(ids)
            env.repo.append(CanvasOp.AddElement(ids.nextOpId(), boardA, pA0, teacher, stroke, t2))
            val afterStroke = env.summaryReader.getSummary(boardA)
            assertEquals(BoardSummary(boardA, "Lesson A", 1, t2, lastSeq = 4L, createdAt = t0), afterStroke)
            assertEquals(listOf(boardA, boardB), env.summaryReader.observeSummaries().first().map { it.id })

            // Add page increments pageCount.
            val t3 = t2 + 1.minutes
            env.repo.append(createPage(ids, boardA, pA1, 1, teacher, t3))
            assertEquals(2, env.summaryReader.getSummary(boardA)?.pageCount)

            // Delete empty page decrements pageCount.
            val t4 = t3 + 1.minutes
            env.repo.append(CanvasOp.RemovePage(ids.nextOpId(), boardA, pA1, teacher, t4))
            assertEquals(1, env.summaryReader.getSummary(boardA)?.pageCount)

            // Rename updates title and lastChangedAt while preserving createdAt and pageCount.
            val t5 = t4 + 1.minutes
            env.repo.append(setTitle(ids, boardA, teacher, "Renamed A", t5))
            assertEquals(
                BoardSummary(boardA, "Renamed A", 1, t5, lastSeq = 7L, createdAt = t0),
                env.summaryReader.getSummary(boardA),
            )
            // Rollback leaves summary unchanged.
            env.tx.failOnCommit = IllegalStateException("commit failed")
            assertFailsWith<IllegalStateException> {
                env.repo.append(setTitle(ids, boardA, teacher, "Should Rollback", t5 + 1.minutes))
            }
            assertEquals("Renamed A", env.summaryReader.getSummary(boardA)?.title)
        }

    @Test
    fun `deleting, emptying, or invalidating summaries rebuilds identical list on every fixture`() = runTest {
        val fixtures = BoardFixtureLogs.allMultiBoardNamed() +
            FixtureBoards.allNamed() +
            FixtureBoards.allGroupNamed()
        val env = testEnv(testScheduler)
        val expectedByBoard = LinkedHashMap<BoardId, BoardSummary>()
        fixtures.values.forEach { ops ->
            env.repo.appendAll(ops)
            val boardId = ops.first().boardId
            expectedByBoard[boardId] = checkNotNull(env.summaryReader.getSummary(boardId))
        }
        val expectedSorted = expectedByBoard.values.sortedWith(
            compareByDescending<BoardSummary> { it.lastChangedAt }.thenByDescending { it.lastSeq },
        )

        // 1. Completely cleared summaries (reopen scenario).
        env.summaryDao.clearAll()
        val reopenedReader = RoomBoardSummaryReader(
            opDao = env.opDao,
            summaryDao = env.summaryDao,
            transactions = env.tx,
            dispatchers = FakeDispatcherProvider(testScheduler),
        )
        assertEquals(expectedSorted, reopenedReader.observeSummaries().first())

        // 2. Negative page_count and negative last_seq rows.
        val firstId = expectedSorted.first().id
        val secondId = expectedSorted[1].id
        env.summaryDao.upsert(
            BoardSummaryEntity(firstId.value, "Bad", pageCount = -1, 0L, 0L, lastSeq = 1L),
        )
        env.summaryDao.upsert(
            BoardSummaryEntity(secondId.value, "BadSeq", pageCount = 1, 0L, 0L, lastSeq = -5L),
        )
        assertEquals(expectedSorted, env.summaryReader.observeSummaries().first())

        // 3. Missing single summary + orphan summary with no ops.
        env.summaryDao.deleteByBoardId(firstId.value)
        env.summaryDao.upsert(
            BoardSummaryEntity("b_orphanBoard001", "Ghost", pageCount = 2, 10L, 20L, lastSeq = 99L),
        )
        assertEquals(expectedSorted, env.summaryReader.observeSummaries().first())
        assertNull(env.summaryDao.getByBoardId("b_orphanBoard001"))

        // 4. Stale last_seq triggers rebuild.
        val stale = checkNotNull(env.summaryDao.getByBoardId(firstId.value))
        env.summaryDao.upsert(stale.copy(lastSeq = stale.lastSeq - 1L, title = "Stale"))
        assertEquals(
            expectedSorted,
            env.summaryReader.getSummary(firstId)?.let { env.summaryReader.observeSummaries().first() },
        )
    }

    @Test
    fun `rebuild skips corrupt Q5 board without crashing or looping`() = runTest {
        var decodeCalls = 0
        val env = testEnv(testScheduler) { json ->
            decodeCalls++
            CanvasOpJson.decodeOp(json)
        }
        val healthyOps = BoardFixtureLogs.renamedBoard()
        val healthyId = healthyOps.first().boardId
        env.repo.appendAll(healthyOps)
        val corruptId = BoardId("b_corruptBoard01")
        env.opDao.insertRaw(
            CanvasOpEntity(opId = "01J9ZQ4X7M2K8B3N5P6R7S8TBD", boardId = corruptId.value, payloadJson = "{bad"),
        )
        env.summaryDao.clearAll()

        val firstRead = env.summaryReader.observeSummaries().first()
        val callsAfterFirst = decodeCalls
        val secondRead = env.summaryReader.observeSummaries().first()

        assertEquals(listOf(healthyId), firstRead.map { it.id })
        assertEquals(firstRead, secondRead)
        assertEquals(callsAfterFirst, decodeCalls, "Corrupt board must not trigger repeated rebuilds")
        assertNull(env.summaryReader.getSummary(corruptId))
    }

    @Test
    fun `PageRevisionReader ignores set_board_title and other pages with zero payload decodes`() = runTest {
        var decodeCalls = 0
        val env = testEnv(testScheduler) { json ->
            decodeCalls++
            CanvasOpJson.decodeOp(json)
        }
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(SEED_PAGE_REVISION))
        val system = Author.System(SystemReason.TEMPLATE)
        val teacher = Author.Teacher(ids.nextUserId())
        val boardId = ids.nextBoardId()
        val p0 = ids.nextPageId()
        val p1 = ids.nextPageId()
        val pMissing = ids.nextPageId()

        env.repo.appendAll(
            listOf(
                createPage(ids, boardId, p0, 0, system, clock.now()), // seq 1
                createPage(ids, boardId, p1, 1, teacher, clock.now() + 1.minutes), // seq 2
                CanvasOp.AddElement(ids.nextOpId(), boardId, p0, teacher, newStroke(ids), clock.now() + 2.minutes), // 3
                setTitle(ids, boardId, teacher, "Ignore Me", clock.now() + 3.minutes), // seq 4
            ),
        )
        decodeCalls = 0

        assertEquals(PageRevision(boardId, p0, 3L), env.summaryReader.getPageRevision(boardId, p0))
        assertEquals(PageRevision(boardId, p1, 2L), env.summaryReader.getPageRevision(boardId, p1))
        assertNull(env.summaryReader.getPageRevision(boardId, pMissing))
        assertNull(env.summaryReader.getPageRevision(BoardId("b_missingBoard01"), p0))
        assertEquals(0, decodeCalls)
    }

    @Test
    fun `BoardDeleter happy path removes ops, summary, cache, dry_pages, and session state leaving other boards`() =
        runTest {
            val env = testEnv(testScheduler)
            val boardAOps = BoardFixtureLogs.renamedBoard()
            val boardA = boardAOps.first().boardId
            val pageA = checkNotNull(boardAOps.first().pageId)
            val boardBOps = BoardFixtureLogs.titledBoard()
            val boardB = boardBOps.first().boardId
            val pageB = checkNotNull(boardBOps.first().pageId)
            env.repo.appendAll(boardAOps)
            env.repo.appendAll(boardBOps)
            assertNotNull(env.repo.getBoard(boardA))

            val imageA = env.dryPageFile("${boardA.derivedFilesFolderName()}/rev_aa_bb.png")
            val imageB = env.dryPageFile("${boardB.derivedFilesFolderName()}/rev_ee_ff.png")
            val sharedImage = env.dryPageFile("$UNSCOPED_DERIVED_FILES_FOLDER/gg_hh.png")
            val legacyImage = env.dryPageFile("rev_cc_dd.png")

            env.settings.updateSettings {
                it.withLastLocation(boardB, pageB).withLastLocation(boardA, pageA)
            }

            val observedBoard = mutableListOf<Board?>()
            val ready = CompletableDeferred<Unit>()
            val deleted = CompletableDeferred<Unit>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                env.repo.observeBoard(boardA).collect { board ->
                    observedBoard += board
                    if (board != null) ready.complete(Unit)
                    if (ready.isCompleted && board == null) deleted.complete(Unit)
                }
            }
            ready.await()
            assertNotNull(observedBoard.last())

            env.deleter(boardA)
            deleted.await()

            assertEquals(emptyList(), env.opDao.getByBoardId(boardA.value))
            assertNull(env.summaryDao.getByBoardId(boardA.value))
            assertTrue(env.deleteDao.guardRows().isEmpty())
            assertFalse(imageA.exists() || imageA.parentFile?.exists() == true)
            assertFalse(sharedImage.exists() || legacyImage.exists())
            assertTrue(imageB.exists(), "other boards keep their saved page images")
            assertNull(env.repo.getBoard(boardA))
            assertNull(observedBoard.last())
            val afterSettings = env.settings.getSettings()
            assertNull(afterSettings.lastBoardId)
            assertNull(afterSettings.lastPageId)
            assertTrue(afterSettings.startOnHome)
            assertEquals(mapOf(boardB to pageB), afterSettings.lastPageByBoard)

            // Other board completely untouched.
            assertEquals(BoardReducer.reduce(boardB, boardBOps), env.repo.getBoard(boardB))
            assertEquals(listOf(boardB), env.summaryReader.observeSummaries().first().map { it.id })
            job.cancel()
        }

    @Test
    fun `BoardDeleter SV2 failure mid-transaction rolls back and leaves cache, dry_pages, and session intact`() =
        runTest {
            val env = testEnv(testScheduler)
            val ops = BoardFixtureLogs.renamedBoard()
            val boardId = ops.first().boardId
            val pageId = checkNotNull(ops.first().pageId)
            env.repo.appendAll(ops)
            val expectedBoard = env.repo.getBoard(boardId)
            val expectedSummary = env.summaryReader.getSummary(boardId)
            val cachedFile = File(env.dryPagesDir, "rev_11_22.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(7, 8))
            }
            env.settings.updateSettings { it.withLastLocation(boardId, pageId) }
            val expectedSettings = env.settings.getSettings()
            val baselineDecodeCalls = env.opDao.getByBoardIdCallCount

            env.deleteDao.failOnDeleteSummary = IllegalStateException("summary delete failed")
            assertFailsWith<IllegalStateException> { env.deleter(boardId) }

            assertEquals(ops.size, env.opDao.getByBoardId(boardId.value).size)
            assertEquals(expectedSummary, env.summaryReader.getSummary(boardId))
            assertTrue(env.deleteDao.guardRows().isEmpty())
            assertTrue(cachedFile.exists())
            assertEquals(expectedSettings, env.settings.getSettings())
            // Verify in-memory cache was NOT evicted.
            env.opDao.getByBoardIdCallCount = baselineDecodeCalls
            assertEquals(expectedBoard, env.repo.getBoard(boardId))
            assertEquals(baselineDecodeCalls, env.opDao.getByBoardIdCallCount)
        }

    @Test
    fun `BoardDeleter on missing board is a no-op and cleaner ignores absent dry_pages dir`() = runTest {
        val env = testEnv(testScheduler)
        val ops = BoardFixtureLogs.titledBoard()
        val boardId = ops.first().boardId
        env.repo.appendAll(ops)
        val cachedFile = File(env.dryPagesDir, "rev_keep.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(9))
        }

        env.deleter(BoardId("b_nonExistent001"))

        assertTrue(cachedFile.exists())
        assertEquals(listOf(boardId), env.summaryReader.observeSummaries().first().map { it.id })

        val missingCleaner = fileDryPageCacheCleaner(File(tempDir, "does_not_exist"))
        missingCleaner.clearAll()
        assertFalse(File(tempDir, "does_not_exist").exists())
    }

    @Test
    fun `OrphanDerivedDataCleaner prunes orphan summaries, session entries, and dry_pages when needed`() = runTest {
        val env = testEnv(testScheduler)
        val liveOps = BoardFixtureLogs.titledBoard()
        val liveBoard = liveOps.first().boardId
        val livePage = checkNotNull(liveOps.first().pageId)
        val orphanBoard = BoardId("b_orphanSession1")
        val orphanPage = PageId("p_orphanPage0001")
        env.repo.appendAll(liveOps)

        // Healthy case: no orphans -> live board's and unscoped images retained.
        val cachedFile = env.dryPageFile("${liveBoard.derivedFilesFolderName()}/rev_live.png")
        val sharedFile = env.dryPageFile("$UNSCOPED_DERIVED_FILES_FOLDER/fp_live.png")
        env.settings.updateSettings { it.withLastLocation(liveBoard, livePage) }
        env.orphanCleaner.cleanupOrphans()
        assertTrue(cachedFile.exists() && sharedFile.exists())
        assertEquals(liveBoard, env.settings.getSettings().lastBoardId)

        // Orphan summary + orphan active board in session -> pruned, and only the orphan's images go.
        val orphanImage = env.dryPageFile("${orphanBoard.derivedFilesFolderName()}/rev_orphan.png")
        env.summaryDao.upsert(BoardSummaryEntity(orphanBoard.value, "Orphan", 1, 0L, 1L, 1L))
        env.settings.updateSettings { it.withLastLocation(orphanBoard, orphanPage) }
        env.orphanCleaner.cleanupOrphans()

        assertNull(env.summaryDao.getByBoardId(orphanBoard.value))
        val afterPrune = env.settings.getSettings()
        assertNull(afterPrune.lastBoardId)
        assertTrue(afterPrune.startOnHome)
        assertEquals(mapOf(liveBoard to livePage), afterPrune.lastPageByBoard)
        assertFalse(orphanImage.parentFile?.exists() == true)
        assertTrue(cachedFile.exists() && sharedFile.exists())

        // Empty canvas_ops clears dry_pages even without orphan session entries.
        val emptyEnv = testEnv(testScheduler, dryDir = File(tempDir, "empty_dry_pages"))
        val staleFile = File(emptyEnv.dryPagesDir, "rev_stale.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(2))
        }
        emptyEnv.orphanCleaner.cleanupOrphans()
        assertFalse(staleFile.exists())
        assertEquals(SessionSettings(), emptyEnv.settings.getSettings())
    }

    @Test
    fun `PreloadedPageOpsStore avoids re-decoding single-page cold open`() = runTest {
        val store = PreloadedPageOpsStore()
        val decodedPayloads = mutableListOf<String>()
        val opDao = FakeCanvasOpDao()
        val summaryDao = FakeBoardSummaryDao(opDao)
        val tx = FakeTransactionRunner(opDao, summaryDao)
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val decodeOp: (String) -> CanvasOp = { json ->
            decodedPayloads += json
            CanvasOpJson.decodeOp(json)
        }
        val repo = RoomBoardRepository(opDao, summaryDao, tx, dispatchers, decodeOp, preloadedStore = store)
        val pageReader = RoomPageOpReader(opDao, dispatchers, decodeOp, preloadedStore = store)

        val singleOps = FixtureBoards.onePageOfStrokesOps()
        val singleBoardId = singleOps.first().boardId
        val singlePageId = singleOps.filterIsInstance<CanvasOp.CreatePage>().single().pageId
        repo.appendAll(singleOps)
        val expectedSingle = checkNotNull(repo.getBoard(singleBoardId))
        repo.clearCache(singleBoardId)
        decodedPayloads.clear()

        pageReader.getPageOps(singleBoardId, singlePageId)
        assertEquals(singleOps.size, decodedPayloads.size)
        decodedPayloads.clear()
        val reopenedSingle = checkNotNull(repo.getBoard(singleBoardId))
        assertEquals(0, decodedPayloads.size)
        assertEquals(expectedSingle, reopenedSingle)
    }

    @Test
    fun `PreloadedPageOpsStore merges multi-page ops concurrent appends and clears on delete`() = runTest {
        val store = PreloadedPageOpsStore()
        val decodedPayloads = mutableListOf<String>()
        val opDao = FakeCanvasOpDao()
        val summaryDao = FakeBoardSummaryDao(opDao)
        val deleteDao = FakeBoardDeleteDao(opDao, summaryDao)
        val tx = FakeTransactionRunner(opDao, summaryDao, deleteDao)
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val decodeOp: (String) -> CanvasOp = { json ->
            decodedPayloads += json
            CanvasOpJson.decodeOp(json)
        }
        val repo = RoomBoardRepository(opDao, summaryDao, tx, dispatchers, decodeOp, preloadedStore = store)
        val pageReader = RoomPageOpReader(opDao, dispatchers, decodeOp, preloadedStore = store)
        val deleter = RoomBoardDeleter(
            deleteDao,
            tx,
            repo,
            fileDryPageCacheCleaner(tempDir),
            FakeSessionSettingsRepository(),
            dispatchers,
        )

        val ids = FakeIdGenerator(FakeClock())
        val clock = FakeClock()
        val author = Author.Teacher(ids.nextUserId())
        val multiBoardId = ids.nextBoardId()
        val p1 = ids.nextPageId()
        val p2 = ids.nextPageId()
        val initialOps = listOf(
            createPage(ids, multiBoardId, p1, 0, Author.System(SystemReason.TEMPLATE), clock.now()),
            setTitle(ids, multiBoardId, author, "Optics", clock.now()),
            createPage(ids, multiBoardId, p2, 1, author, clock.now()),
            CanvasOp.AddElement(ids.nextOpId(), multiBoardId, p2, author, newStroke(ids), clock.now()),
        )
        repo.appendAll(initialOps)
        repo.clearCache(multiBoardId)
        decodedPayloads.clear()

        pageReader.getPageOps(multiBoardId, p2)
        assertEquals(2, decodedPayloads.size)
        val lateOpOnP2 = CanvasOp.AddElement(ids.nextOpId(), multiBoardId, p2, author, newStroke(ids), clock.now())
        val lateOpOnP1 = CanvasOp.AddElement(ids.nextOpId(), multiBoardId, p1, author, newStroke(ids), clock.now())
        tx.runInTransaction {
            opDao.insertAll(
                listOf(lateOpOnP2, lateOpOnP1).map { op ->
                    CanvasOpEntity(0L, op.opId.value, op.boardId.value, CanvasOpJson.encodeOp(op), op.pageId.value)
                },
            )
        }
        decodedPayloads.clear()
        val reopenedMulti = checkNotNull(repo.getBoard(multiBoardId))
        assertEquals(4, decodedPayloads.size)
        assertEquals(BoardReducer.reduce(multiBoardId, initialOps + listOf(lateOpOnP2, lateOpOnP1)), reopenedMulti)

        pageReader.getPageOps(multiBoardId, p2)
        deleter(multiBoardId)
        assertEquals(null, store.consume(multiBoardId))
    }

    @Test
    fun `RoomPageOpReader matches getBoard on every fixture and decodes only requested page payloads`() = runTest {
        val decodedPayloads = mutableListOf<String>()
        val env = testEnv(testScheduler) { json ->
            decodedPayloads += json
            CanvasOpJson.decodeOp(json)
        }
        val allBoards = linkedMapOf<String, List<CanvasOp>>().apply {
            putAll(FixtureBoards.allNamed())
            putAll(GroupFixtureLogs.allValidNamed())
            putAll(BoardFixtureLogs.allMultiBoardNamed())
            putAll(PageFirstFixtureLogs.allNamed())
        }
        val pageReader = RoomPageOpReader(
            opDao = env.opDao,
            dispatchers = FakeDispatcherProvider(testScheduler),
            decodeOp = { json ->
                decodedPayloads += json
                CanvasOpJson.decodeOp(json)
            },
        )

        allBoards.forEach { (name, ops) ->
            val boardId = ops.first().boardId
            env.repo.appendAll(ops)
            val fullBoard = checkNotNull(env.repo.getBoard(boardId))
            val allPageIds = ops.mapNotNull { it.pageId }.distinct()
            allPageIds.forEach { pageId ->
                decodedPayloads.clear()
                val pageOps = pageReader.getPageOps(boardId, pageId)
                val expectedOpCount = ops.count { it.pageId == pageId }
                assertEquals(expectedOpCount, decodedPayloads.size, "Decoded payload count for $name/${pageId.value}")
                val normalized = pageOps.map { op ->
                    if (op is CanvasOp.CreatePage) op.copy(page = op.page.copy(index = 0)) else op
                }
                val isolatedPage = BoardReducer.reduce(boardId, normalized).pages.singleOrNull()
                assertEquals(fullBoard.pages.find { it.id == pageId }, isolatedPage, "Parity for $name/${pageId.value}")
            }
        }
    }

    @Test
    fun `OrphanDerivedDataCleaner scheduleCleanupOnce runs in injected scope and finishes`() = runTest {
        val opDao = FakeCanvasOpDao()
        val summaryDao = FakeBoardSummaryDao(opDao)
        val tx = FakeTransactionRunner(opDao, summaryDao)
        val settings = FakeSessionSettingsRepository()
        val dryDir = File(tempDir, "scoped_cleanup")
        val staleFile = File(dryDir, "rev_orphan.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(4))
        }
        val ownedScope = TestScope(testScheduler)
        val cleaner = OrphanDerivedDataCleaner(
            summaryDao = summaryDao,
            transactions = tx,
            dryPageCacheCleaner = fileDryPageCacheCleaner(dryDir),
            sessionSettingsRepository = settings,
            dispatchers = FakeDispatcherProvider(testScheduler),
            applicationScope = ownedScope,
        )

        cleaner.scheduleCleanupOnce()
        cleaner.scheduleCleanupOnce()
        assertTrue(staleFile.exists(), "Orphan cleanup must defer past cold start")
        ownedScope.advanceUntilIdle()

        assertFalse(staleFile.exists())
    }

    private fun testEnv(
        scheduler: TestCoroutineScheduler,
        dryDir: File = File(tempDir, "dry_pages"),
        decodeOp: (String) -> CanvasOp = CanvasOpJson::decodeOp,
    ): TestEnv {
        val opDao = FakeCanvasOpDao()
        val summaryDao = FakeBoardSummaryDao(opDao)
        val deleteDao = FakeBoardDeleteDao(opDao, summaryDao)
        val tx = FakeTransactionRunner(opDao, summaryDao, deleteDao)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repo = RoomBoardRepository(opDao, summaryDao, tx, dispatchers, decodeOp)
        val summaryReader = RoomBoardSummaryReader(opDao, summaryDao, tx, dispatchers, decodeOp)
        val settings = FakeSessionSettingsRepository()
        val cleaner = fileDryPageCacheCleaner(dryDir)
        val deleter = RoomBoardDeleter(deleteDao, tx, repo, cleaner, settings, dispatchers)
        val orphanCleaner = OrphanDerivedDataCleaner(summaryDao, tx, cleaner, settings, dispatchers)
        return TestEnv(opDao, summaryDao, deleteDao, tx, repo, summaryReader, settings, dryDir, deleter, orphanCleaner)
    }

    private fun createPage(
        ids: FakeIdGenerator,
        boardId: BoardId,
        pageId: PageId,
        index: Int,
        author: Author,
        createdAt: Instant,
    ) = CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, author, PageSpec(index, PageBackground.PLAIN), createdAt)

    private fun setTitle(ids: FakeIdGenerator, boardId: BoardId, author: Author, title: String, createdAt: Instant) =
        CanvasOp.SetBoardTitle(ids.nextOpId(), boardId, author, title, createdAt)

    private fun newStroke(ids: FakeIdGenerator) = Element.Stroke(
        id = ids.nextElementId(),
        bounds = Bounds(10.0, 10.0, 20.0, 20.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = listOf(StrokePoint(10.0, 10.0, 0.5, 0L), StrokePoint(30.0, 30.0, 0.5, 8L)),
    )

    private fun TestEnv.dryPageFile(path: String): File = File(dryPagesDir, path).apply {
        parentFile?.mkdirs()
        writeBytes(byteArrayOf(1))
    }

    private class TestEnv(
        val opDao: FakeCanvasOpDao,
        val summaryDao: FakeBoardSummaryDao,
        val deleteDao: FakeBoardDeleteDao,
        val tx: FakeTransactionRunner,
        val repo: RoomBoardRepository,
        val summaryReader: RoomBoardSummaryReader,
        val settings: FakeSessionSettingsRepository,
        val dryPagesDir: File,
        val deleter: RoomBoardDeleter,
        val orphanCleaner: OrphanDerivedDataCleaner,
    )

    private companion object {
        const val SEED_LIVE_SUMMARY = 901L
        const val SEED_PAGE_REVISION = 902L
    }
}
