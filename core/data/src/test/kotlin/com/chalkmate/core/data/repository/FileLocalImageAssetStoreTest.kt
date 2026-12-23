package com.chalkmate.core.data.repository

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class FileLocalImageAssetStoreTest {
    @TempDir
    lateinit var tempDir: Path

    private val validPng: ByteArray = byteArrayOf(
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
        0x0D,
    )

    @Test
    fun `putPng writes atomically, verifies PNG signature and max size, reads and lists valid assets`() = runTest {
        val dir = tempDir.resolve("assets").toFile()
        val store = FileLocalImageAssetStore(dir, FakeDispatcherProvider(testScheduler), maxAssetBytes = 64)
        val id = AssetId("a_validAsset1")

        assertTrue(store.putPng(id, validPng).isSuccess)
        assertContentEquals(validPng, store.getPngBytes(id))
        assertEquals(setOf(id), store.listAssetIds())
        assertTrue(File(dir, "${id.value}.png").isFile)
        assertFalse(File(dir, "${id.value}.png.tmp").exists())

        val badHeader = store.putPng(AssetId("a_badHeader1"), byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9))
        assertTrue(badHeader.isFailure)
        val tooLarge = store.putPng(AssetId("a_tooLarge1"), validPng + ByteArray(64))
        assertTrue(tooLarge.isFailure)
        assertNull(store.getPngBytes(AssetId("a_missing1")))

        // Overwrite works atomically and leaves no temp file.
        val updated = validPng + byteArrayOf(0x42)
        assertTrue(store.putPng(id, updated).isSuccess)
        assertContentEquals(updated, store.getPngBytes(id))
        assertFalse(File(dir, "${id.value}.png.tmp").exists())

        // Delete removes stored PNG cleanly.
        store.deleteAsset(id)
        assertNull(store.getPngBytes(id))
        assertTrue(store.listAssetIds().isEmpty())
    }

    @Test
    fun `deleteUnreferencedOlderThan keeps live and fresh files and removes stale orphans and tmp files`() = runTest {
        val dir = tempDir.resolve("assets_cleanup").toFile()
        val store = FileLocalImageAssetStore(dir, FakeDispatcherProvider(testScheduler))
        val keep = AssetId("a_keepLive1")
        val fresh = AssetId("a_freshInFlight1")
        val stale = AssetId("a_staleOrphan1")

        store.putPng(keep, validPng)
        store.putPng(fresh, validPng)
        store.putPng(stale, validPng)
        val staleTmp = File(dir, "a_orphanTmp.png.tmp").apply { writeBytes(validPng) }
        val now = System.currentTimeMillis()
        File(dir, "${stale.value}.png").setLastModified(now - 120_000L)
        staleTmp.setLastModified(now - 120_000L)

        val removed = store.deleteUnreferencedOlderThan(
            referencedAssetIds = setOf(keep),
            minAgeMs = 60_000L,
            nowMs = now,
        )
        assertEquals(2, removed)
        assertNotNull(store.getPngBytes(keep))
        assertNotNull(store.getPngBytes(fresh))
        assertNull(store.getPngBytes(stale))
        assertFalse(staleTmp.exists())
    }

    @Test
    fun `extractReferencedAssetIdsOrNull collects image ops including removed ones and fails safe on corrupt json`() {
        val assetId = AssetId("a_undoSafe1")
        val addOp = CanvasOp.AddElement(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9W"),
            boardId = BoardId("b_1"),
            pageId = PageId("p_1"),
            author = Author.Teacher(UserId("u_1")),
            element = Element.Image(
                id = ElementId("e_img1"),
                bounds = Bounds(10.0, 20.0, 100.0, 80.0),
                assetId = assetId,
                alt = "Diagram",
            ),
            createdAt = Instant.parse("2026-12-23T12:00:00Z"),
        )
        val removeOp = CanvasOp.RemoveElement(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9X"),
            boardId = BoardId("b_1"),
            pageId = PageId("p_1"),
            author = Author.Teacher(UserId("u_1")),
            elementId = ElementId("e_img1"),
            createdAt = Instant.parse("2026-12-23T12:01:00Z"),
        )

        val extracted = extractReferencedAssetIdsOrNull(
            listOf(CanvasOpJson.encodeOp(addOp), CanvasOpJson.encodeOp(removeOp)),
        )
        assertEquals(setOf(assetId), extracted)
        assertNull(extractReferencedAssetIdsOrNull(listOf("{not-valid-json")))
    }
}
