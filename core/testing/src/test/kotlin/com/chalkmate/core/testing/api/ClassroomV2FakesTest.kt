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
}
