package com.chalkmate.core.ink.api

import androidx.compose.ui.graphics.Color
import com.chalkmate.core.ink.internal.DRY_PAGE_CACHE_DIR_NAME
import com.chalkmate.core.ink.internal.DryPageFileCache
import com.chalkmate.core.ink.internal.computeRevisionImageKey
import com.chalkmate.core.ink.internal.dryPageImageKey
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.derivedFilesFolderName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DryPageThumbnailLookupTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color(0xFFFFFFFF),
        isDarkTheme = false,
        strokeColors = mapOf("ink.default" to Color(0xFF111827)),
    )

    @Test
    fun `missing cache, missing board folder, empty folder, and non-directory path return null`(@TempDir dir: Path) {
        val cacheDir = dir.toFile()
        val boardId = BoardId("b_missing")
        assertNull(findLatestDryPageThumbnail(cacheDir, boardId))

        val boardDir = File(File(cacheDir, DRY_PAGE_CACHE_DIR_NAME), boardId.derivedFilesFolderName())
        assertEquals(true, boardDir.mkdirs())
        assertNull(findLatestDryPageThumbnail(cacheDir, boardId))

        assertEquals(true, boardDir.delete())
        boardDir.writeText("not a directory")
        assertNull(findLatestDryPageThumbnail(cacheDir, boardId))
    }

    @Test
    fun `lookup ignores tmp, empty, non-png, and directory entries and picks newest png`(@TempDir dir: Path) {
        val cacheDir = dir.toFile()
        val boardId = BoardId("b_alpha")
        val boardDir = File(File(cacheDir, DRY_PAGE_CACHE_DIR_NAME), boardId.derivedFilesFolderName())
        assertEquals(true, boardDir.mkdirs())

        val older = File(boardDir, "rev_0001.png").apply {
            writeBytes(byteArrayOf(1, 2))
            setLastModified(1_000L)
        }
        val newer = File(boardDir, "rev_0002.png").apply {
            writeBytes(byteArrayOf(3, 4))
            setLastModified(5_000L)
        }
        File(boardDir, "rev_0003.tmp").apply {
            writeBytes(byteArrayOf(5, 6))
            setLastModified(9_000L)
        }
        File(boardDir, "rev_0004.png").apply {
            writeBytes(byteArrayOf())
            setLastModified(10_000L)
        }
        File(boardDir, "notes.txt").apply {
            writeText("ignore")
            setLastModified(11_000L)
        }
        File(boardDir, "nested.png").apply {
            mkdir()
            setLastModified(12_000L)
        }

        assertEquals(newer.absolutePath, findLatestDryPageThumbnail(cacheDir, boardId)?.absolutePath)
        older.setLastModified(20_000L)
        assertEquals(older.absolutePath, findLatestDryPageThumbnail(cacheDir, boardId)?.absolutePath)

        // Tie on mtime resolves deterministically by filename.
        newer.setLastModified(20_000L)
        assertEquals(newer.absolutePath, findLatestDryPageThumbnail(cacheDir, boardId)?.absolutePath)
    }

    @Test
    fun `lookup reuses DryPageDiskCache folder hashing and isolates boards`(@TempDir dir: Path) {
        val cacheDir = dir.toFile()
        val boardA = BoardId("b_boardA")
        val boardB = BoardId("b_boardB")
        val cache = DryPageFileCache(cacheDir)

        val keyA = computeRevisionImageKey(dryPageImageKey(boardA, PageId("p_1"), 1L, 640, 360, lightPalette))
        val keyB = computeRevisionImageKey(dryPageImageKey(boardB, PageId("p_1"), 1L, 640, 360, lightPalette))
        assertEquals(true, cache.save(keyA) { out -> out.write(byteArrayOf(1, 2, 3)).let { true } })
        assertEquals(true, cache.save(keyB) { out -> out.write(byteArrayOf(4, 5, 6)).let { true } })

        val hitA = findLatestDryPageThumbnail(cacheDir, boardA)
        assertEquals(File(cache.dir, "$keyA.png").absolutePath, hitA?.absolutePath)
        assertNull(findLatestDryPageThumbnail(cacheDir, BoardId("b_boardC")))
    }

    @Test
    fun `page lookup isolates pages on the same board and returns newest revision`(@TempDir dir: Path) {
        val cacheDir = dir.toFile()
        val board = BoardId("b_pages01")
        val page1 = PageId("p_one")
        val page2 = PageId("p_two")
        val page3 = PageId("p_missing")
        val cache = DryPageFileCache(cacheDir)

        val p1Old = computeRevisionImageKey(dryPageImageKey(board, page1, 1L, 640, 360, lightPalette))
        val p1New = computeRevisionImageKey(dryPageImageKey(board, page1, 2L, 640, 360, lightPalette))
        val p2Key = computeRevisionImageKey(dryPageImageKey(board, page2, 1L, 640, 360, lightPalette))
        assertEquals(true, cache.save(p1Old) { out -> out.write(byteArrayOf(1)).let { true } })
        File(cache.dir, "$p1Old.png").setLastModified(1_000L)
        assertEquals(true, cache.save(p1New) { out -> out.write(byteArrayOf(2)).let { true } })
        File(cache.dir, "$p1New.png").setLastModified(5_000L)
        assertEquals(true, cache.save(p2Key) { out -> out.write(byteArrayOf(3)).let { true } })
        File(cache.dir, "$p2Key.png").setLastModified(9_000L)

        assertEquals(
            File(cache.dir, "$p1New.png").absolutePath,
            findLatestDryPageThumbnailForPage(cacheDir, board, page1)?.absolutePath,
        )
        assertEquals(
            File(cache.dir, "$p2Key.png").absolutePath,
            findLatestDryPageThumbnailForPage(cacheDir, board, page2)?.absolutePath,
        )
        assertNull(findLatestDryPageThumbnailForPage(cacheDir, board, page3))
    }
}
