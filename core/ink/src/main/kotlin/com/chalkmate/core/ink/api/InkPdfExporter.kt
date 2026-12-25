package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chalkmate.core.ink.internal.EXPORT_PAGE_HEIGHT_PX
import com.chalkmate.core.ink.internal.EXPORT_PAGE_WIDTH_PX
import com.chalkmate.core.ink.internal.EXPORT_TMP_SUFFIX
import com.chalkmate.core.ink.internal.PageExportRenderer
import com.chalkmate.core.ink.internal.ensureExportParentDir
import com.chalkmate.core.ink.internal.resolveStrokeArgb
import com.chalkmate.core.ink.internal.writeExportFileAtomically
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import java.io.File

/** Output summary returned by [InkPdfExporter.exportBoardToPdf]. */
data class PdfExportResult(val pageCount: Int, val sizeBytes: Long)

/** Page subset and header/footer layout flags for [InkPdfExporter.exportBoardToPdf] (`PDF4`, `S14-04`). */
data class PdfPageLayoutOptions(
    val pageIds: List<PageId>? = null,
    val includeTitleHeader: Boolean = false,
    val includePageNumbers: Boolean = false,
)

/**
 * Renders every selected [Page] of a [Board] offline into a multi-page A4 landscape PDF via
 * Android's [PdfDocument] (`PDF1`, `PDF3`, `PDF4`, `classroom-essentials` Q5).
 */
object InkPdfExporter {
    const val A4_LANDSCAPE_WIDTH_PT: Int = 842
    const val A4_LANDSCAPE_HEIGHT_PT: Int = 595
    const val MARGIN_PT: Float = 24f

    private const val HEADER_RESERVE_PT: Float = 20f
    private const val FOOTER_RESERVE_PT: Float = 18f
    private const val HEADER_TEXT_SIZE_PT: Float = 11f
    private const val FOOTER_TEXT_SIZE_PT: Float = 9.5f
    private const val HEADER_BASELINE_OFFSET_PT: Float = 6f
    private const val FOOTER_BASELINE_OFFSET_PT: Float = 12f
    private const val PAGE_META_ALPHA: Int = 185
    private const val MAX_HEADER_CHARS: Int = 80
    private const val PAGE_BORDER_STROKE_PT: Float = 0.5f
    private const val PAGE_BORDER_COLOR_ARGB: Int = 0xFFCBD5E1.toInt()
    private const val FORMAT_LABEL: String = "PDF"
    private val INK_DEFAULT_TOKEN = ColorToken("ink.default")

    /**
     * Atomically writes a multi-page A4 landscape PDF for [board] to [outputFile] using [options].
     *
     * Must be invoked on a background dispatcher. Rejects empty boards, empty filtered page sets,
     * and dark-theme palettes so printed handouts always use light paper (Q5).
     */
    fun exportBoardToPdf(
        board: Board,
        outputFile: File,
        lightPalette: InkSurfacePalette,
        imageProvider: InkImageProvider? = null,
        options: PdfPageLayoutOptions = PdfPageLayoutOptions(),
    ): PdfExportResult {
        val pages = resolveExportPages(board, options)
        require(pages.isNotEmpty()) { "Board ${board.id.value} has no pages to export" }
        require(!lightPalette.isDarkTheme) { "PDF export requires a light-paper palette (Q5)" }
        val parent = ensureExportParentDir(outputFile, FORMAT_LABEL)

        val headerTitle = if (options.includeTitleHeader) {
            board.title?.trim()?.takeIf(String::isNotEmpty)?.take(MAX_HEADER_CHARS)
        } else {
            null
        }
        val targetRect = computePdfPageRect(
            hasHeader = headerTitle != null,
            hasFooter = options.includePageNumbers,
        )
        val filterPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PAGE_BORDER_COLOR_ARGB
            style = Paint.Style.STROKE
            strokeWidth = PAGE_BORDER_STROKE_PT
        }
        val metaColor = lightPalette.resolveStrokeArgb(INK_DEFAULT_TOKEN, BrushFamily.PEN)
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(PAGE_META_ALPHA, Color.red(metaColor), Color.green(metaColor), Color.blue(metaColor))
            typeface = Typeface.SANS_SERIF
        }
        val pageBitmap = Bitmap.createBitmap(EXPORT_PAGE_WIDTH_PX, EXPORT_PAGE_HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val pageRenderer = PageExportRenderer(pageBitmap)
        val pdfDocument = PdfDocument()
        val tmpFile = File(parent, "${outputFile.name}$EXPORT_TMP_SUFFIX")

        try {
            pages.forEachIndexed { index, page ->
                pageRenderer.render(page = page, palette = lightPalette, imageProvider = imageProvider)
                val info = PdfDocument.PageInfo.Builder(
                    A4_LANDSCAPE_WIDTH_PT,
                    A4_LANDSCAPE_HEIGHT_PT,
                    index + 1,
                ).create()
                val pdfPage = pdfDocument.startPage(info)
                pdfPage.canvas.drawColor(Color.WHITE)
                pdfPage.canvas.drawBitmap(pageBitmap, null, targetRect, filterPaint)
                pdfPage.canvas.drawRect(targetRect, borderPaint)
                drawPdfPageMeta(
                    canvas = pdfPage.canvas,
                    targetRect = targetRect,
                    headerTitle = headerTitle,
                    pageNumberText = if (options.includePageNumbers) "${index + 1} / ${pages.size}" else null,
                    metaPaint = metaPaint,
                )
                pdfDocument.finishPage(pdfPage)
            }
            writeExportFileAtomically(tmpFile, outputFile, FORMAT_LABEL) { stream ->
                pdfDocument.writeTo(stream)
            }
            return PdfExportResult(pageCount = pages.size, sizeBytes = outputFile.length())
        } finally {
            pdfDocument.close()
            if (!pageBitmap.isRecycled) pageBitmap.recycle()
        }
    }

    private fun drawPdfPageMeta(
        canvas: android.graphics.Canvas,
        targetRect: RectF,
        headerTitle: String?,
        pageNumberText: String?,
        metaPaint: Paint,
    ) {
        if (headerTitle != null) {
            metaPaint.textSize = HEADER_TEXT_SIZE_PT
            metaPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(headerTitle, targetRect.left, targetRect.top - HEADER_BASELINE_OFFSET_PT, metaPaint)
        }
        if (pageNumberText != null) {
            metaPaint.textSize = FOOTER_TEXT_SIZE_PT
            metaPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(pageNumberText, targetRect.right, targetRect.bottom + FOOTER_BASELINE_OFFSET_PT, metaPaint)
        }
    }

    internal fun resolveExportPages(board: Board, options: PdfPageLayoutOptions): List<Page> {
        val allowedIds = options.pageIds?.toSet() ?: return board.pages
        return board.pages.filter { it.id in allowedIds }
    }

    internal fun computePdfPageRect(hasHeader: Boolean, hasFooter: Boolean): RectF {
        val topReserve = if (hasHeader) HEADER_RESERVE_PT else 0f
        val bottomReserve = if (hasFooter) FOOTER_RESERVE_PT else 0f
        val topBound = MARGIN_PT + topReserve
        val availableWidth = A4_LANDSCAPE_WIDTH_PT - 2f * MARGIN_PT
        val availableHeight = A4_LANDSCAPE_HEIGHT_PT - 2f * MARGIN_PT - topReserve - bottomReserve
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
        val top = topBound + (availableHeight - drawHeight) / 2f
        return RectF(left, top, left + drawWidth, top + drawHeight)
    }
}
