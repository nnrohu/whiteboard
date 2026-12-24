package com.chalkmate.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.createBitmap
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.model.BoardId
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

class AppBoardThumbnailProviderInstrumentedTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun downscalesLargeDryPagePngToAtMost320x180AndRefreshesOnChange() = runBlocking {
        val cacheDir = tempDir.newFolder("cache")
        val boardId = BoardId("b_thumbScale")
        val pngFile = writeDryPagePng(cacheDir, boardId, "rev_01.png", width = 1280, height = 720, Color.BLUE)
        val provider = AppBoardThumbnailProvider(cacheDir, testDispatchers)

        val bytes = assertNotNull(provider.loadThumbnailPng(boardId))
        val decoded = assertNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        assertTrue(decoded.width <= MAX_THUMBNAIL_WIDTH_PX)
        assertTrue(decoded.height <= MAX_THUMBNAIL_HEIGHT_PX)
        assertEquals(320, decoded.width)
        assertEquals(180, decoded.height)
        decoded.recycle()

        // Updating file content/mtime invalidates the entry automatically.
        val replacement = writeDryPagePng(cacheDir, boardId, "rev_02.png", width = 800, height = 600, Color.RED)
        replacement.setLastModified(pngFile.lastModified() + 5_000L)
        val refreshed = assertNotNull(provider.loadThumbnailPng(boardId))
        val refreshedBitmap = assertNotNull(BitmapFactory.decodeByteArray(refreshed, 0, refreshed.size))
        assertEquals(240, refreshedBitmap.width)
        assertEquals(180, refreshedBitmap.height)
        refreshedBitmap.recycle()

        // Missing board returns null cleanly.
        assertNull(provider.loadThumbnailPng(BoardId("b_missing")))
    }

    @Test
    fun cachesHitsEvictsUnderLruCapAndClearsOnTrimMemory() = runBlocking {
        val cacheDir = tempDir.newFolder("cache_lru")
        val boardA = BoardId("b_lruA")
        val boardB = BoardId("b_lruB")
        writeDryPagePng(cacheDir, boardA, "rev_a.png", width = 64, height = 36, Color.BLUE)
        writeDryPagePng(cacheDir, boardB, "rev_b.png", width = 64, height = 36, Color.GREEN)

        var encodeCount = 0
        val payload = ByteArray(64) { 1 }
        val provider = AppBoardThumbnailProvider(
            cacheDir = cacheDir,
            dispatchers = testDispatchers,
            maxCacheBytes = 80,
            encoder = {
                encodeCount++
                payload
            },
        )

        assertNotNull(provider.loadThumbnailPng(boardA))
        assertNotNull(provider.loadThumbnailPng(boardA))
        assertEquals(1, encodeCount, "Repeated read of unchanged file must hit LRU cache")

        // Second 64-byte entry exceeds 80-byte cap and evicts boardA.
        assertNotNull(provider.loadThumbnailPng(boardB))
        assertEquals(64, provider.cachedSizeBytes())
        assertNotNull(provider.loadThumbnailPng(boardA))
        assertEquals(3, encodeCount, "Evicted boardA must re-encode when requested again")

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
