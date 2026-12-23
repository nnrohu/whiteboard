package com.chalkmate.core.data.repository

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class RoomBoardDeleteAssetsTest {
    @TempDir
    lateinit var tempDir: Path

    private val pngBytes: ByteArray = byteArrayOf(
        0x89.toByte(),
        0x50,
        0x4E,
        0x47,
        0x0D,
        0x0A,
        0x1A,
        0x0A,
        0x00,
        0x00,
        0x00,
        0x01,
    )

    @Test
    fun `deleting a board removes only its unreferenced assets and keeps undoable live-board assets`() = runTest {
        val opDao = FakeCanvasOpDao()
        val summaryDao = FakeBoardSummaryDao(opDao)
        val deleteDao = FakeBoardDeleteDao(opDao, summaryDao)
        val tx = FakeTransactionRunner(opDao, summaryDao, deleteDao)
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val repo = RoomBoardRepository(opDao, summaryDao, tx, dispatchers)
        val dryDir = File(tempDir.toFile(), "dry_pages")
        val assetStore = FileLocalImageAssetStore(File(tempDir.toFile(), "assets"), dispatchers)
        val settings = FakeSessionSettingsRepository()
        val deleter = RoomBoardDeleter(
            deleteDao,
            tx,
            repo,
            fileDryPageCacheCleaner(dryDir),
            settings,
            dispatchers,
            assetStore,
        )
        val b1 = BoardId("b_del1")
        val onlyB1 = AssetId("a_onlyBoard1")
        val shared = AssetId("a_sharedAsset")
        val undoLive = AssetId("a_undoLive2")
        val orphan = AssetId("a_orphanAsset")
        listOf(onlyB1, shared, undoLive, orphan).forEach { assetStore.putPng(it, pngBytes) }
        seedBoards(repo, b1, BoardId("b_live2"), onlyB1, shared, undoLive)

        deleter(b1)
        assertNull(assetStore.getPngBytes(onlyB1))
        assertNotNull(assetStore.getPngBytes(shared))
        assertNotNull(assetStore.getPngBytes(undoLive))
        assertNotNull(assetStore.getPngBytes(orphan))

        OrphanDerivedDataCleaner(
            summaryDao = summaryDao,
            transactions = tx,
            dryPageCacheCleaner = fileDryPageCacheCleaner(dryDir),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            deleteDao = deleteDao,
            assetStore = assetStore,
            orphanAssetMinAgeMs = 0L,
        ).cleanupOrphans()
        assertNotNull(assetStore.getPngBytes(shared))
        assertNotNull(assetStore.getPngBytes(undoLive))
        assertNull(assetStore.getPngBytes(orphan))
    }

    @Suppress("LongParameterList")
    private suspend fun seedBoards(
        repo: RoomBoardRepository,
        b1: BoardId,
        b2: BoardId,
        onlyB1Asset: AssetId,
        sharedAsset: AssetId,
        removedUndoAsset: AssetId,
    ) {
        val p1 = PageId("p_1")
        val p2 = PageId("p_2")
        val teacher = Author.Teacher(UserId("u_1"))
        val t0 = Instant.parse("2026-12-23T12:00:00Z")
        repo.appendAll(
            listOf(
                CanvasOp.CreatePage(opId("01"), b1, p1, teacher, PageSpec(0, PageBackground.PLAIN), t0),
                imageOp(opId("02"), b1, p1, teacher, ElementId("e_1"), onlyB1Asset, t0),
                imageOp(opId("03"), b1, p1, teacher, ElementId("e_2"), sharedAsset, t0),
            ),
        )
        repo.appendAll(
            listOf(
                CanvasOp.CreatePage(opId("04"), b2, p2, teacher, PageSpec(0, PageBackground.PLAIN), t0),
                imageOp(opId("05"), b2, p2, teacher, ElementId("e_3"), sharedAsset, t0),
                imageOp(opId("06"), b2, p2, teacher, ElementId("e_4"), removedUndoAsset, t0),
                CanvasOp.RemoveElement(opId("07"), b2, p2, teacher, ElementId("e_4"), t0),
            ),
        )
    }

    private fun opId(suffix: String): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T$suffix")

    @Suppress("LongParameterList")
    private fun imageOp(
        opId: OpId,
        boardId: BoardId,
        pageId: PageId,
        author: Author,
        elementId: ElementId,
        assetId: AssetId,
        createdAt: Instant,
    ) = CanvasOp.AddElement(
        opId = opId,
        boardId = boardId,
        pageId = pageId,
        author = author,
        element = Element.Image(
            id = elementId,
            bounds = Bounds(10.0, 20.0, 120.0, 90.0),
            assetId = assetId,
            alt = "Slide diagram",
        ),
        createdAt = createdAt,
    )
}
