package com.chalkmate.app.pdf

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.chalkmate.app.MAX_BOARD_IMAGE_HEIGHT_PX
import com.chalkmate.app.MAX_BOARD_IMAGE_PNG_BYTES
import com.chalkmate.app.MAX_BOARD_IMAGE_WIDTH_PX
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ImportedPdfResult
import com.chalkmate.core.domain.api.MAX_IMPORT_PDF_PAGES
import com.chalkmate.core.domain.api.PdfPageImporter
import com.chalkmate.core.domain.api.PdfPageStreamImporter
import com.chalkmate.core.domain.api.PdfPageStreamSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

private const val PDF_PNG_QUALITY: Int = 100

/**
 * Offline [PdfPageStreamImporter] and [PdfPageImporter] backed by Android's built-in [PdfRenderer]
 * (`PI1`, `PI2`, `S1`, `S10-06`, `S13-06`).
 *
 * Accepts only external `content://` URIs with a non-blank authority distinct from Chalkmate's own
 * `FileProvider` authority, opens a read-only `ParcelFileDescriptor`, caps imports at
 * [MAX_IMPORT_PDF_PAGES], streams one rendered white `ARGB_8888` PNG (`<= 1600 x 900`) at a time
 * so previous pages are released before rendering the next, and closes every native resource
 * strictly in `use`/`finally`. Zero network or storage permissions required.
 */
internal class AppPdfPageImporter(private val context: Context, private val dispatchers: DispatcherProvider) :
    PdfPageStreamImporter,
    PdfPageImporter {
    private val selfAuthority: String = fileProviderAuthority(context.packageName)

    @Suppress("TooGenericExceptionCaught")
    override suspend fun renderPdfPagesStream(
        uri: String,
        maxPages: Int,
        onPage: suspend (pageIndex: Int, pngBytes: ByteArray) -> Result<Unit>,
    ): Result<PdfPageStreamSummary> = withContext(dispatchers.io) {
        try {
            val parsed = uri.trim().toUri()
            require(isAllowedExternalPdfUri(parsed.scheme, parsed.authority, selfAuthority)) {
                "Only external content:// PDF URIs with a non-blank authority are supported"
            }
            val pageCap = maxPages.coerceIn(1, MAX_IMPORT_PDF_PAGES)
            val pfd = context.contentResolver.openFileDescriptor(parsed, "r")
                ?: throw IOException("Unable to open selected PDF document")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    streamRenderedPages(renderer, pageCap, onPage)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun renderPdfPages(uri: String, maxPages: Int): Result<ImportedPdfResult> {
        val renderedPngs = ArrayList<ByteArray>()
        val summaryResult = renderPdfPagesStream(uri, maxPages) { _, pngBytes ->
            renderedPngs += pngBytes
            Result.success(Unit)
        }
        val summary = summaryResult.getOrNull()
        return if (summary != null) {
            Result.success(
                ImportedPdfResult(
                    pagePngs = renderedPngs,
                    totalSourcePages = summary.totalSourcePages,
                    truncated = summary.truncated,
                ),
            )
        } else {
            Result.failure(requireNotNull(summaryResult.exceptionOrNull()))
        }
    }

    private suspend fun streamRenderedPages(
        renderer: PdfRenderer,
        pageCap: Int,
        onPage: suspend (pageIndex: Int, pngBytes: ByteArray) -> Result<Unit>,
    ): Result<PdfPageStreamSummary> {
        val totalPages = renderer.pageCount
        require(totalPages >= 1) { "Selected PDF has no pages" }
        val renderCount = minOf(totalPages, pageCap)
        var failure: Throwable? = null
        for (index in 0 until renderCount) {
            val pngBytes = renderSinglePagePng(renderer, index)
            val pageError = onPage(index, pngBytes).exceptionOrNull()
            if (pageError != null) {
                failure = pageError
                break
            }
        }
        return if (failure != null) {
            Result.failure(failure)
        } else {
            Result.success(
                PdfPageStreamSummary(
                    importedPageCount = renderCount,
                    totalSourcePages = totalPages,
                    truncated = totalPages > renderCount,
                ),
            )
        }
    }
}

/**
 * Allows only external `content://` URIs carrying a non-blank provider authority different from
 * Chalkmate's own [selfAuthority] (`PI2`, PR `#226` A9 review note).
 */
internal fun isAllowedExternalPdfUri(scheme: String?, authority: String?, selfAuthority: String): Boolean =
    scheme == ContentResolver.SCHEME_CONTENT &&
        !authority.isNullOrBlank() &&
        !authority.equals(selfAuthority, ignoreCase = true)

/**
 * Computes an aspect-preserving target bitmap size fitting within `[maxWidth] x [maxHeight]`,
 * scaling small point-sized PDF slides up cleanly while never exceeding the page pixel cap.
 */
internal fun computePdfRenderSize(
    pageWidthPt: Int,
    pageHeightPt: Int,
    maxWidth: Int = MAX_BOARD_IMAGE_WIDTH_PX,
    maxHeight: Int = MAX_BOARD_IMAGE_HEIGHT_PX,
): Pair<Int, Int> {
    val safeW = pageWidthPt.coerceAtLeast(1)
    val safeH = pageHeightPt.coerceAtLeast(1)
    val scale = minOf(maxWidth.toDouble() / safeW, maxHeight.toDouble() / safeH)
    val targetW = max(1, (safeW * scale).roundToInt()).coerceAtMost(maxWidth)
    val targetH = max(1, (safeH * scale).roundToInt()).coerceAtMost(maxHeight)
    return targetW to targetH
}

private fun renderSinglePagePng(renderer: PdfRenderer, pageIndex: Int): ByteArray =
    renderer.openPage(pageIndex).use { page ->
        val (targetW, targetH) = computePdfRenderSize(page.width, page.height)
        val bitmap = createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val stream = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.PNG, PDF_PNG_QUALITY, stream)) {
                "Failed to encode PDF page ${pageIndex + 1} as PNG"
            }
            val bytes = stream.toByteArray()
            require(bytes.size in 1..MAX_BOARD_IMAGE_PNG_BYTES) {
                "Rendered PDF page ${pageIndex + 1} exceeds size limit $MAX_BOARD_IMAGE_PNG_BYTES"
            }
            bytes
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
