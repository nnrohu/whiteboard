package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkPdfExporterTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf(
            "ink.default" to Color(0xFF111827),
            "highlight.yellow" to Color(0xFFFEF08A),
        ),
        patternLineColor = Color(0xFFD5DCE6),
        patternDotColor = Color(0xFFBAC4D4),
    )

    @Test
    fun exportsMultiPageA4LandscapePdfWithLightPaperPatternsAndStrokes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputFile = File(context.cacheDir, "pdf_exporter_test/export.pdf")
        outputFile.parentFile?.deleteRecursively()

        val board = Board(
            id = BoardId("b_pdf1"),
            pages = listOf(
                Page(id = PageId("p_plain"), background = PageBackground.PLAIN),
                Page(
                    id = PageId("p_ruled"),
                    background = PageBackground.RULED,
                    elements = listOf(sampleStroke("e_pen", BrushFamily.PEN, "ink.default", 4.0)),
                ),
                Page(
                    id = PageId("p_grid"),
                    background = PageBackground.GRID,
                    elements = listOf(sampleStroke("e_hl", BrushFamily.HIGHLIGHTER, "highlight.yellow", 24.0)),
                ),
            ),
        )

        val result = InkPdfExporter.exportBoardToPdf(board, outputFile, lightPalette)
        assertEquals(3, result.pageCount)
        assertTrue(outputFile.isFile)
        assertEquals(outputFile.length(), result.sizeBytes)
        assertTrue(result.sizeBytes > 0L)

        ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                assertEquals(3, renderer.pageCount)
                for (index in 0 until renderer.pageCount) {
                    renderer.openPage(index).use { pdfPage ->
                        assertEquals(InkPdfExporter.A4_LANDSCAPE_WIDTH_PT, pdfPage.width)
                        assertEquals(InkPdfExporter.A4_LANDSCAPE_HEIGHT_PT, pdfPage.height)
                        val rendered = Bitmap.createBitmap(pdfPage.width, pdfPage.height, Bitmap.Config.ARGB_8888)
                        rendered.eraseColor(AndroidColor.WHITE)
                        pdfPage.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (index > 0) {
                            assertTrue(
                                "Expected non-white pixels on page $index",
                                countNonWhitePixels(rendered) > 100,
                            )
                        }
                        rendered.recycle()
                    }
                }
            }
        }
        outputFile.parentFile?.deleteRecursively()
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyBoard() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputFile = File(context.cacheDir, "pdf_exporter_test/empty.pdf")
        InkPdfExporter.exportBoardToPdf(Board(BoardId("b_empty")), outputFile, lightPalette)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDarkPalette() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputFile = File(context.cacheDir, "pdf_exporter_test/dark.pdf")
        val board = Board(BoardId("b_dark"), listOf(Page(PageId("p_1"))))
        InkPdfExporter.exportBoardToPdf(board, outputFile, lightPalette.copy(isDarkTheme = true))
    }

    private fun sampleStroke(id: String, family: BrushFamily, colorToken: String, size: Double) = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(x = 120.0, y = 200.0, w = 500.0, h = 100.0),
        brush = Brush(family = family, size = size, color = ColorToken(colorToken)),
        points = (0..20).map { step ->
            StrokePoint(x = 120.0 + step * 25.0, y = 200.0 + step * 5.0, p = 0.6, t = step * 8L)
        },
    )

    private fun countNonWhitePixels(bitmap: Bitmap): Int {
        var count = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (bitmap.getPixel(x, y) != AndroidColor.WHITE) count++
            }
        }
        return count
    }
}
