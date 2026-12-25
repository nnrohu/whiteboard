package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ImportedPdfResult
import com.chalkmate.core.domain.api.MAX_IMPORT_PDF_PAGES
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassroomV2FakesTest {
    @Test
    fun `FakePdfPageImporter tracks calls, overrides results, holds, and resets`() = runTest {
        val fake = FakePdfPageImporter()
        val ok = fake.renderPdfPages("content://doc/a.pdf", MAX_IMPORT_PDF_PAGES).getOrThrow()
        assertEquals(1, ok.pagePngs.size)
        assertEquals(listOf("content://doc/a.pdf" to MAX_IMPORT_PDF_PAGES), fake.calls)

        val truncated = ImportedPdfResult(
            pagePngs = listOf(BetaPolishFixtures.sampleThumbnailPngBytes()),
            totalSourcePages = 25,
            truncated = true,
        )
        fake.succeedNextWith(truncated)
        assertEquals(truncated, fake.renderPdfPages("content://doc/b.pdf", 20).getOrThrow())

        fake.failNextWith(IOException("encrypted"))
        assertTrue(fake.renderPdfPages("content://doc/c.pdf", 20).isFailure)

        val gate = fake.hold()
        val pending = async { fake.renderPdfPages("content://doc/d.pdf", 20) }
        testScheduler.runCurrent()
        assertTrue(pending.isActive)
        gate.complete(Unit)
        fake.release()
        assertTrue(pending.await().isSuccess)

        fake.reset()
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun `FakeElementClipboard tracks copies and clears and resets cleanly`() {
        val clipboard = FakeElementClipboard()
        val shape = Element.Shape(
            id = ElementId("e_clip01"),
            bounds = Bounds(10.0, 20.0, 100.0, 60.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.blue"), strokeWidth = 4.0),
        )
        val boardId = BoardId("b_clip01")
        val pageId = PageId("p_clip01")

        assertNull(clipboard.get())
        clipboard.copy(boardId, pageId, listOf(shape))
        assertNotNull(clipboard.get())
        assertEquals(1, clipboard.copyCalls.size)
        assertEquals(listOf(shape), clipboard.snapshotFlow.value?.elements)

        clipboard.clear()
        assertNull(clipboard.get())
        assertEquals(1, clipboard.clearCount)

        clipboard.reset()
        assertTrue(clipboard.copyCalls.isEmpty())
        assertEquals(0, clipboard.clearCount)
    }

    @Test
    fun `FakePdfPageStreamImporter streams pages sequentially and injects partial failures`() = runTest {
        val fake = FakePdfPageStreamImporter(
            defaultPages = listOf(byteArrayOf(1), byteArrayOf(2), byteArrayOf(3)),
            defaultTotalSourcePages = 5,
            defaultTruncated = true,
        )
        val seen = mutableListOf<Int>()
        val summary = fake.renderPdfPagesStream("content://doc/s.pdf", 2) { index, _ ->
            seen += index
            Result.success(Unit)
        }.getOrThrow()
        assertEquals(listOf(0, 1), seen)
        assertEquals(2, summary.importedPageCount)
        assertEquals(5, summary.totalSourcePages)
        assertTrue(summary.truncated)

        fake.failAfterEmitting(pageCount = 1, error = IOException("boom"))
        val partialSeen = mutableListOf<Int>()
        val failed = fake.renderPdfPagesStream("content://doc/p.pdf", 3) { index, _ ->
            partialSeen += index
            Result.success(Unit)
        }
        assertTrue(failed.isFailure)
        assertEquals(listOf(0), partialSeen)
        fake.reset()
        assertTrue(fake.calls.isEmpty())
    }
}
