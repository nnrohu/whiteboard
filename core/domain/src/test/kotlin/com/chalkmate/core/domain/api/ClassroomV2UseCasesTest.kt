package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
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
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ClassroomV2UseCasesTest {
    @Test
    fun `ImportPdfPagesUseCase appends grouped image pages and preserves truncation notice`() = runTest {
        val repo = InMemoryDomainRepo()
        val assets = InMemoryAssetStore()
        val ids = TestIdGen()
        val boardId = ids.nextBoardId()
        val firstPageId = ids.nextPageId()
        repo.append(createBasePage(ids, boardId, firstPageId))
        val importer = PdfPageImporter { _, maxPages ->
            assertEquals(MAX_IMPORT_PDF_PAGES, maxPages)
            Result.success(
                ImportedPdfResult(
                    pagePngs = listOf(byteArrayOf(1, 2), byteArrayOf(3, 4)),
                    totalSourcePages = 25,
                    truncated = true,
                ),
            )
        }
        val useCase = ImportPdfPagesUseCase(
            boardReader = repo,
            opLogWriter = repo,
            assetStore = assets,
            pdfPageImporter = importer,
            teacherIdProvider = teacherIds(ids.teacherId),
            idGenerator = ids,
            clock = FixedClock,
        )

        val summary = useCase(boardId, firstPageId, "content://docs/notes.pdf").getOrThrow()
        assertEquals(2, summary.importedPageCount)
        assertEquals(25, summary.totalSourcePages)
        assertTrue(summary.truncated)
        assertEquals(2, assets.stored.size)

        val board = assertNotNull(repo.getBoard(boardId))
        assertEquals(3, board.pages.size)
        val importedPage1 = board.pages[1]
        assertEquals(summary.firstImportedPageId, importedPage1.id)
        val img = importedPage1.elements.single() as Element.Image
        assertEquals(Bounds(0.0, 0.0, Page.WIDTH, Page.HEIGHT), img.bounds)
        assertEquals("Imported PDF page 1", img.alt)

        // ADR 0008 (G8): each imported page pairs create_page + add_element under one page-scoped groupId.
        val addedOps = repo.opsFor(boardId).drop(1)
        val byPage = addedOps.groupBy { it.pageId }
        assertEquals(2, byPage.size)
        byPage.values.forEach { pageOps ->
            assertEquals(2, pageOps.size)
            assertEquals(1, pageOps.mapNotNull { it.groupId }.toSet().size)
        }
        assertEquals(2, addedOps.mapNotNull { it.groupId }.toSet().size)
    }

    @Test
    fun `ImportPdfPagesUseCase rejects blank URI, cleans up assets on op-log failure, and handles errors`() = runTest {
        val repo = InMemoryDomainRepo()
        val assets = InMemoryAssetStore()
        val ids = TestIdGen()
        val boardId = ids.nextBoardId()
        val pageId = ids.nextPageId()
        repo.append(createBasePage(ids, boardId, pageId))

        val blankResult = ImportPdfPagesUseCase(
            repo,
            repo,
            assets,
            { _, _ -> error("should not run") },
            teacherIds(ids.teacherId),
            ids,
            FixedClock,
        )(boardId, pageId, "   ")
        assertTrue(blankResult.isFailure)

        repo.failNextAppend = IOException("write failed")
        val failedCommit = ImportPdfPagesUseCase(
            repo,
            repo,
            assets,
            { _, _ -> Result.success(ImportedPdfResult(listOf(byteArrayOf(1), byteArrayOf(2)), totalSourcePages = 2)) },
            teacherIds(ids.teacherId),
            ids,
            FixedClock,
        )(boardId, pageId, "content://docs/fail.pdf")
        assertTrue(failedCommit.isFailure)
        assertTrue(assets.stored.isEmpty(), "Expected rollback to delete all newly stored PDF PNG assets")
    }

    @Test
    fun `ImportPdfPagesUseCase streams pages sequentially and rolls back stored assets on mid-stream error`() =
        runTest {
            val repo = InMemoryDomainRepo()
            val assets = InMemoryAssetStore()
            val ids = TestIdGen()
            val boardId = ids.nextBoardId()
            val pageId = ids.nextPageId()
            repo.append(createBasePage(ids, boardId, pageId))

            val events = mutableListOf<String>()
            val failingStream = PdfPageStreamImporter { _, _, onPage ->
                events += "emit-0"
                onPage(0, byteArrayOf(10)).getOrThrow()
                events += "emit-1"
                onPage(1, byteArrayOf(20)).getOrThrow()
                Result.failure(IOException("render page 3 failed"))
            }
            val failResult = ImportPdfPagesUseCase(
                boardReader = repo,
                opLogWriter = repo,
                assetStore = assets,
                pdfPageStreamImporter = failingStream,
                teacherIdProvider = teacherIds(ids.teacherId),
                idGenerator = ids,
                clock = FixedClock,
            )(boardId, pageId, "content://docs/stream-fail.pdf")

            assertTrue(failResult.isFailure)
            assertEquals(listOf("emit-0", "emit-1"), events)
            assertTrue(assets.stored.isEmpty(), "Mid-stream failure must delete already stored PNG assets")
            assertEquals(1, repo.opsFor(boardId).size)
        }

    @Test
    fun `PasteElementsUseCase offsets on same page, preserves coords cross-page, and shares AssetId`() = runTest {
        val repo = InMemoryDomainRepo()
        val ids = TestIdGen()
        val boardId = ids.nextBoardId()
        val page1 = ids.nextPageId()
        val page2 = ids.nextPageId()
        repo.appendAll(
            listOf(
                createBasePage(ids, boardId, page1, index = 0),
                createBasePage(ids, boardId, page2, index = 1),
            ),
        )
        val shape = Element.Shape(
            id = ids.nextElementId(),
            bounds = Bounds(100.0, 100.0, 200.0, 120.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.blue"), strokeWidth = 4.0),
        )
        val sharedAsset = AssetId("a_01J9ZQ4X7M2K8B3N5P6R7S8T9V")
        val image = Element.Image(
            id = ids.nextElementId(),
            bounds = Bounds(1500.0, 820.0, 100.0, 80.0),
            assetId = sharedAsset,
            alt = "Diagram",
        )
        val clipboard = InMemoryElementClipboard()
        val paste = PasteElementsUseCase(repo, repo, clipboard, teacherIds(ids.teacherId), ids, FixedClock)

        // Empty clipboard does nothing.
        assertTrue(paste(boardId, page1).isEmpty())

        // Same-page paste shifts within clamped [0,1600]x[0,900] bounds.
        clipboard.copy(boardId, page1, listOf(shape, image))
        val samePageOps = paste(boardId, page1)
        assertEquals(2, samePageOps.size)
        assertNotNull(samePageOps.first().groupId)
        assertEquals(samePageOps[0].groupId, samePageOps[1].groupId)
        val pastedImage = samePageOps[1].element as Element.Image
        assertNotEquals(image.id, pastedImage.id)
        assertEquals(sharedAsset, pastedImage.assetId)
        assertTrue(pastedImage.bounds.x + pastedImage.bounds.w <= Page.WIDTH)
        assertTrue(pastedImage.bounds.y + pastedImage.bounds.h <= Page.HEIGHT)

        // Cross-page paste keeps exact original coordinates.
        val crossPageOps = paste(boardId, page2)
        assertEquals(shape.bounds, crossPageOps[0].element.bounds)
        assertEquals(image.bounds, crossPageOps[1].element.bounds)

        clipboard.clear()
        assertNull(clipboard.get())
    }

    private fun createBasePage(ids: TestIdGen, boardId: BoardId, pageId: PageId, index: Int = 0) = CanvasOp.CreatePage(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = Author.System(SystemReason.TEMPLATE),
        page = PageSpec(index = index, background = PageBackground.PLAIN),
        createdAt = FixedClock.now(),
    )

    private object FixedClock : Clock {
        override fun now(): Instant = Instant.parse("2026-12-24T10:00:00Z")
    }

    private fun teacherIds(id: UserId): TeacherIdProvider = object : TeacherIdProvider {
        override suspend fun getOrCreateTeacherId(): UserId = id
    }

    private class TestIdGen : IdGenerator {
        private val ulid = UlidGenerator(FixedClock, Random(42))
        val teacherId: UserId = ulid.nextUserId()
        override fun nextOpId(): OpId = ulid.nextOpId()
        override fun nextGroupId(): GroupId = ulid.nextGroupId()
        override fun nextBoardId(): BoardId = ulid.nextBoardId()
        override fun nextPageId(): PageId = ulid.nextPageId()
        override fun nextElementId(): ElementId = ulid.nextElementId()
        override fun nextUserId(): UserId = ulid.nextUserId()
        override fun nextRunId(): RunId = ulid.nextRunId()
    }

    private class InMemoryAssetStore : LocalImageAssetStore {
        val stored = mutableMapOf<AssetId, ByteArray>()
        override suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit> {
            stored[assetId] = pngBytes.copyOf()
            return Result.success(Unit)
        }
        override suspend fun getPngBytes(assetId: AssetId): ByteArray? = stored[assetId]?.copyOf()
        override suspend fun deleteAsset(assetId: AssetId) {
            stored.remove(assetId)
        }
        override suspend fun listAssetIds(): Set<AssetId> = stored.keys.toSet()
        override suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int {
            val stale = stored.keys - referencedAssetIds
            stale.forEach(stored::remove)
            return stale.size
        }
    }

    private class InMemoryDomainRepo :
        BoardReader,
        OpLogWriter {
        private val state = MutableStateFlow<Map<BoardId, List<CanvasOp>>>(emptyMap())
        var failNextAppend: Throwable? = null
        fun opsFor(boardId: BoardId): List<CanvasOp> = state.value[boardId].orEmpty()
        override fun observeBoardIds(): Flow<List<BoardId>> = state.map { it.keys.toList() }
        override fun observeBoard(boardId: BoardId): Flow<com.chalkmate.core.model.Board?> =
            state.map { logs -> logs[boardId]?.let { UndoRedoHistory.rebuild(boardId, it).board } }
        override suspend fun getBoard(boardId: BoardId): com.chalkmate.core.model.Board? =
            state.value[boardId]?.let { UndoRedoHistory.rebuild(boardId, it).board }
        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))
        override suspend fun appendAll(ops: List<CanvasOp>) {
            failNextAppend?.let { err ->
                failNextAppend = null
                throw err
            }
            val next = state.value.toMutableMap()
            ops.groupBy { it.boardId }.forEach { (id, list) -> next[id] = next[id].orEmpty() + list }
            state.value = next
        }
    }
}
