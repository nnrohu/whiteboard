package com.chalkmate.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.app.pdf.AppPdfPageImporter
import com.chalkmate.app.pdf.EXPORTS_DIR_NAME
import com.chalkmate.app.pdf.fileProviderAuthority
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.MAX_IMPORT_PDF_PAGES
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AppPdfPageImporterInstrumentedTest {
    private lateinit var context: Context
    private lateinit var exportsDir: File
    private lateinit var importer: AppPdfPageImporter

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME).apply { mkdirs() }
        importer = AppPdfPageImporter(context, TestPdfDispatchers)
    }

    @After
    fun tearDown() {
        exportsDir.deleteRecursively()
    }

    @Test
    fun rendersValidTwoPagePdfOntoWhitePngWithinPageCap(): Unit = runBlocking {
        val pdfFile = writeSyntheticPdf(name = "two_pages.pdf", pageCount = 2, widthPt = 640, heightPt = 360)
        val uri = FileProvider.getUriForFile(context, testExternalAuthority(), pdfFile)

        val imported = importer.renderPdfPages(uri.toString(), MAX_IMPORT_PDF_PAGES).getOrThrow()

        assertEquals(2, imported.pagePngs.size)
        assertEquals(2, imported.totalSourcePages)
        assertFalse(imported.truncated)
        imported.pagePngs.forEach { pngBytes ->
            val bitmap = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
            assertNotNull(bitmap)
            assertEquals(MAX_BOARD_IMAGE_WIDTH_PX, bitmap.width)
            assertEquals(MAX_BOARD_IMAGE_HEIGHT_PX, bitmap.height)
            // Corner stays opaque white (no transparent backdrop leaking).
            assertEquals(Color.WHITE, bitmap.getPixel(0, 0))
            bitmap.recycle()
        }
    }

    @Test
    fun streamsPagesSequentiallyAndAbortsOnConsumerError(): Unit = runBlocking {
        val pdfFile = writeSyntheticPdf(name = "stream_three.pdf", pageCount = 3, widthPt = 640, heightPt = 360)
        val uri = FileProvider.getUriForFile(context, testExternalAuthority(), pdfFile)
        val indices = mutableListOf<Int>()
        val summary = importer.renderPdfPagesStream(uri.toString(), MAX_IMPORT_PDF_PAGES) { index, pngBytes ->
            indices += index
            assertTrue(pngBytes.isNotEmpty())
            Result.success(Unit)
        }.getOrThrow()
        assertEquals(listOf(0, 1, 2), indices)
        assertEquals(3, summary.importedPageCount)
        assertFalse(summary.truncated)

        val aborted = mutableListOf<Int>()
        val failed = importer.renderPdfPagesStream(uri.toString(), MAX_IMPORT_PDF_PAGES) { index, _ ->
            aborted += index
            if (index == 1) Result.failure(IOException("disk full")) else Result.success(Unit)
        }
        assertTrue(failed.isFailure)
        assertEquals(listOf(0, 1), aborted)
    }

    @Test
    fun capsImportAtTwentyPagesAndMarksTruncated(): Unit = runBlocking {
        val pdfFile = writeSyntheticPdf(name = "twenty_two_pages.pdf", pageCount = 22, widthPt = 320, heightPt = 180)
        val uri = FileProvider.getUriForFile(context, testExternalAuthority(), pdfFile)

        val imported = importer.renderPdfPages(uri.toString(), MAX_IMPORT_PDF_PAGES).getOrThrow()

        assertEquals(MAX_IMPORT_PDF_PAGES, imported.pagePngs.size)
        assertEquals(22, imported.totalSourcePages)
        assertTrue(imported.truncated)
    }

    @Test
    fun rejectsOwnFileProviderAuthorityCorruptPdfAndNonContentUris(): Unit = runBlocking {
        val corruptFile = File(exportsDir, "corrupt.pdf").apply {
            writeBytes("not a valid pdf file".toByteArray())
        }
        val selfUri = FileProvider.getUriForFile(context, fileProviderAuthority(context.packageName), corruptFile)
        val selfResult = importer.renderPdfPages(selfUri.toString(), MAX_IMPORT_PDF_PAGES)
        assertTrue(selfResult.isFailure)
        assertIs<IllegalArgumentException>(selfResult.exceptionOrNull())

        val externalCorruptUri = FileProvider.getUriForFile(context, testExternalAuthority(), corruptFile)
        val corruptResult = importer.renderPdfPages(externalCorruptUri.toString(), MAX_IMPORT_PDF_PAGES)
        assertTrue(corruptResult.isFailure)

        val fileUriResult = importer.renderPdfPages(Uri.fromFile(corruptFile).toString(), MAX_IMPORT_PDF_PAGES)
        assertTrue(fileUriResult.isFailure)
        assertIs<IllegalArgumentException>(fileUriResult.exceptionOrNull())

        val blankResult = importer.renderPdfPages("   ", MAX_IMPORT_PDF_PAGES)
        assertTrue(blankResult.isFailure)
        assertIs<IllegalArgumentException>(blankResult.exceptionOrNull())
    }

    private fun testExternalAuthority(): String = "${context.packageName}.testpdfprovider"

    private fun writeSyntheticPdf(name: String, pageCount: Int, widthPt: Int, heightPt: Int): File {
        val output = File(exportsDir, name)
        val document = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLUE
            style = Paint.Style.FILL
        }
        try {
            repeat(pageCount) { index ->
                val info = PdfDocument.PageInfo.Builder(widthPt, heightPt, index + 1).create()
                val page = document.startPage(info)
                page.canvas.drawRect(
                    widthPt * 0.25f,
                    heightPt * 0.25f,
                    widthPt * 0.75f,
                    heightPt * 0.75f,
                    paint,
                )
                document.finishPage(page)
            }
            output.outputStream().use { stream -> document.writeTo(stream) }
        } finally {
            document.close()
        }
        return output
    }

    private object TestPdfDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        override val io: CoroutineDispatcher = Dispatchers.IO
        override val default: CoroutineDispatcher = Dispatchers.Default
    }
}
