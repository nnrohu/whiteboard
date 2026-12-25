package com.chalkmate.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.createBitmap
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.ink.api.findLatestDryPageThumbnailForPage
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.derivedFilesFolderName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppPageThumbnailProviderInstrumentedTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun downscalesCachedPagePngIsolatesPagesAndRefreshesOnChange() = runBlocking {
        val cacheDir = tempDir.newFolder("cache")
        val board = BoardId("b_pageThumb")
        val page1 = PageId("p_one")
        val page2 = PageId("p_two")
        val files = mutableMapOf<Pair<BoardId, PageId>, File>()
        val p1File = writeDryPagePng(cacheDir, board, "pg_one_rev_01.png", width = 1280, height = 720, Color.BLUE)
        files[board to page1] = p1File

        val provider = AppPageThumbnailProvider(
            cacheDir = cacheDir,
            dispatchers = testDispatchers,
            lookup = { _, b, p -> files[b to p] },
        )

        val bytes = assertNotNull(provider.getThumbnailPng(board, page1))
        val decoded = assertNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        assertTrue(decoded.width <= MAX_THUMBNAIL_WIDTH_PX)
        assertTrue(decoded.height <= MAX_THUMBNAIL_HEIGHT_PX)
        assertEquals(320, decoded.width)
        assertEquals(180, decoded.height)
        decoded.recycle()

        // Different page on the same board misses cleanly.
        assertNull(provider.getThumbnailPng(board, page2))

        // Updating file content/mtime invalidates the cache entry automatically.
        val replacement = writeDryPagePng(cacheDir, board, "pg_one_rev_02.png", width = 800, height = 600, Color.RED)
        replacement.setLastModified(p1File.lastModified() + 5_000L)
        files[board to page1] = replacement
        val refreshed = assertNotNull(provider.getThumbnailPng(board, page1))
        val refreshedBitmap = assertNotNull(BitmapFactory.decodeByteArray(refreshed, 0, refreshed.size))
        assertEquals(240, refreshedBitmap.width)
        assertEquals(180, refreshedBitmap.height)
        refreshedBitmap.recycle()

        // Missing real lookup also returns null cleanly.
        val realLookupProvider = AppPageThumbnailProvider(
            cacheDir = cacheDir,
            dispatchers = testDispatchers,
            lookup = ::findLatestDryPageThumbnailForPage,
        )
        assertNull(realLookupProvider.getThumbnailPng(BoardId("b_missing"), page1))
    }

    @Test
    fun cachesHitsEvictsUnderLruCapAndClearsOnTrimMemory() = runBlocking {
        val cacheDir = tempDir.newFolder("cache_lru")
        val board = BoardId("b_lruPage")
        val pageA = PageId("p_lruA")
        val pageB = PageId("p_lruB")
        val files = mapOf(
            (board to pageA) to writeDryPagePng(cacheDir, board, "pg_a.png", width = 64, height = 36, Color.BLUE),
            (board to pageB) to writeDryPagePng(cacheDir, board, "pg_b.png", width = 64, height = 36, Color.GREEN),
        )

        var encodeCount = 0
        val payload = ByteArray(64) { 1 }
        val provider = AppPageThumbnailProvider(
            cacheDir = cacheDir,
            dispatchers = testDispatchers,
            maxCacheBytes = 80,
            lookup = { _, b, p -> files[b to p] },
            encoder = {
                encodeCount++
                payload
            },
        )

        assertNotNull(provider.getThumbnailPng(board, pageA))
        assertNotNull(provider.getThumbnailPng(board, pageA))
        assertEquals(1, encodeCount, "Repeated read of unchanged page file must hit LRU cache")

        // Second 64-byte entry exceeds 80-byte cap and evicts pageA.
        assertNotNull(provider.getThumbnailPng(board, pageB))
        assertEquals(64, provider.cachedSizeBytes())
        assertNotNull(provider.getThumbnailPng(board, pageA))
        assertEquals(3, encodeCount, "Evicted pageA must re-encode when requested again")

        provider.clear()
        assertEquals(0, provider.cachedSizeBytes())
    }

    private fun writeDryPagePng(
        cacheDir: File,
        boardId: BoardId,
        fileName: String,
        width: Int,
        height: Int,
        color: Int,
    ): File {
        val boardDir = File(File(cacheDir, "dry_pages"), boardId.derivedFilesFolderName()).apply { mkdirs() }
        val target = File(boardDir, fileName)
        val bitmap = createBitmap(width, height)
        bitmap.eraseColor(color)
        FileOutputStream(target).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        }
        bitmap.recycle()
        return target
    }
}
