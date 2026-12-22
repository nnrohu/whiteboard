package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.drawPageBackground
import com.chalkmate.core.ink.internal.drawStrokeRange
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.graphics.Paint as ComposePaint

/** Output summary returned by [InkPdfExporter.exportBoardToPdf]. */
data class PdfExportResult(val pageCount: Int, val sizeBytes: Long)

/**
 * Renders every [Page] of a [Board] offline into a multi-page A4 landscape PDF via Android's
 * [PdfDocument] (`PDF1`, `PDF3`, `classroom-essentials` Q5).
 *
 * Each page is rasterized at native `1600 × 900` page-unit resolution using the exact same
 * `drawPageBackground` and `CanvasStrokeRenderer` highlighter compositing path as the live board,
 * then centered inside [MARGIN_PT] margins on light paper for reliable cross-API printing.
 */
object InkPdfExporter {
    const val A4_LANDSCAPE_WIDTH_PT: Int = 842
    const val A4_LANDSCAPE_HEIGHT_PT: Int = 595
    const val MARGIN_PT: Float = 24f

    private const val PAGE_BITMAP_WIDTH: Int = 1600
    private const val PAGE_BITMAP_HEIGHT: Int = 900
    private const val PAGE_BORDER_STROKE_PT: Float = 0.5f
    private const val PAGE_BORDER_COLOR_ARGB: Int = 0xFFCBD5E1.toInt()
    private const val TMP_SUFFIX: String = ".tmp"

    /**
     * Atomically writes a multi-page A4 landscape PDF for [board] to [outputFile].
     *
     * Must be invoked on a background dispatcher. Rejects empty boards and dark-theme palettes so
     * printed handouts always use light paper (Q5).
     */
    fun exportBoardToPdf(board: Board, outputFile: File, lightPalette: InkSurfacePalette): PdfExportResult {
        require(board.pages.isNotEmpty()) { "Board ${board.id.value} has no pages to export" }
        require(!lightPalette.isDarkTheme) { "PDF export requires a light-paper palette (Q5)" }
        val parent = ensureParentDir(outputFile)

        val targetRect = computePageRect()
        val filterPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PAGE_BORDER_COLOR_ARGB
            style = Paint.Style.STROKE
            strokeWidth = PAGE_BORDER_STROKE_PT
        }
        val renderer = CanvasStrokeRenderer.create()
        val strokeCache = DryStrokeCache()
        val saveLayerPaint = ComposePaint()
        val identityMatrix = Matrix()
        val pageBitmap = Bitmap.createBitmap(PAGE_BITMAP_WIDTH, PAGE_BITMAP_HEIGHT, Bitmap.Config.ARGB_8888)
        val pdfDocument = PdfDocument()
        val tmpFile = File(parent, "${outputFile.name}$TMP_SUFFIX")

        try {
            val bitmapAndroidCanvas = AndroidCanvas(pageBitmap)
            val bitmapComposeCanvas = Canvas(pageBitmap.asImageBitmap())
            board.pages.forEachIndexed { index, page ->
                renderPageIntoBitmap(
                    page = page,
                    palette = lightPalette,
                    androidCanvas = bitmapAndroidCanvas,
                    composeCanvas = bitmapComposeCanvas,
                    identityMatrix = identityMatrix,
                    strokeCache = strokeCache,
                    renderer = renderer,
                    saveLayerPaint = saveLayerPaint,
                )
                val info = PdfDocument.PageInfo.Builder(
                    A4_LANDSCAPE_WIDTH_PT,
                    A4_LANDSCAPE_HEIGHT_PT,
                    index + 1,
                ).create()
                val pdfPage = pdfDocument.startPage(info)
                pdfPage.canvas.drawColor(Color.WHITE)
                pdfPage.canvas.drawBitmap(pageBitmap, null, targetRect, filterPaint)
                pdfPage.canvas.drawRect(targetRect, borderPaint)
                pdfDocument.finishPage(pdfPage)
            }
            writeAtomically(pdfDocument, tmpFile, outputFile)
            return PdfExportResult(pageCount = board.pages.size, sizeBytes = outputFile.length())
        } catch (error: IOException) {
            tmpFile.delete()
            throw error
        } finally {
            pdfDocument.close()
            if (!pageBitmap.isRecycled) pageBitmap.recycle()
        }
    }

    private fun ensureParentDir(outputFile: File): File {
        val parent = outputFile.parentFile ?: throw IOException("Output file has no parent directory: $outputFile")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Failed to create PDF output directory: $parent")
        }
        return parent
    }

    @Suppress("LongParameterList")
    private fun renderPageIntoBitmap(
        page: Page,
        palette: InkSurfacePalette,
        androidCanvas: AndroidCanvas,
        composeCanvas: Canvas,
        identityMatrix: Matrix,
        strokeCache: DryStrokeCache,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: ComposePaint,
    ) {
        drawPageBackground(
            canvas = androidCanvas,
            background = page.background,
            palette = palette,
            widthPx = PAGE_BITMAP_WIDTH,
            heightPx = PAGE_BITMAP_HEIGHT,
        )
        val strokes = page.elements.filterIsInstance<Element.Stroke>()
        if (strokes.isNotEmpty()) {
            drawStrokeRange(
                canvas = composeCanvas,
                palette = palette,
                strokes = strokes,
                fromIndex = 0,
                canvasWidth = PAGE_BITMAP_WIDTH.toFloat(),
                canvasHeight = PAGE_BITMAP_HEIGHT.toFloat(),
                pageToCanvasMatrix = identityMatrix,
                strokeCache = strokeCache,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
            )
        }
    }

    private fun computePageRect(): RectF {
        val availableWidth = A4_LANDSCAPE_WIDTH_PT - 2f * MARGIN_PT
        val availableHeight = A4_LANDSCAPE_HEIGHT_PT - 2f * MARGIN_PT
        val aspect = Page.WIDTH / Page.HEIGHT
        val drawWidth: Float
        val drawHeight: Float
        if (availableWidth / availableHeight > aspect) {
            drawHeight = availableHeight
            drawWidth = (availableHeight * aspect).toFloat()
        } else {
            drawWidth = availableWidth
            drawHeight = (availableWidth / aspect).toFloat()
        }
        val left = MARGIN_PT + (availableWidth - drawWidth) / 2f
        val top = MARGIN_PT + (availableHeight - drawHeight) / 2f
        return RectF(left, top, left + drawWidth, top + drawHeight)
    }

    private fun writeAtomically(document: PdfDocument, tmpFile: File, outputFile: File) {
        FileOutputStream(tmpFile).use { stream ->
            document.writeTo(stream)
            stream.flush()
        }
        if (outputFile.exists() && !outputFile.delete()) {
            tmpFile.delete()
            throw IOException("Failed to replace existing PDF file: $outputFile")
        }
        if (!tmpFile.renameTo(outputFile)) {
            tmpFile.delete()
            throw IOException("Failed to move temporary PDF file to: $outputFile")
        }
    }
}
