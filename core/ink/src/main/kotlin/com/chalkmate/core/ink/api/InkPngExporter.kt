package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import com.chalkmate.core.ink.internal.EXPORT_PAGE_HEIGHT_PX
import com.chalkmate.core.ink.internal.EXPORT_PAGE_WIDTH_PX
import com.chalkmate.core.ink.internal.EXPORT_TMP_SUFFIX
import com.chalkmate.core.ink.internal.PageExportRenderer
import com.chalkmate.core.ink.internal.ensureExportParentDir
import com.chalkmate.core.ink.internal.writeExportFileAtomically
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import java.io.File
import java.io.IOException

/** Output summary returned by [InkPngExporter.exportPageToPng]. */
data class PngExportResult(val widthPx: Int, val heightPx: Int, val sizeBytes: Long)

/**
 * Renders a single [Page] offline to a `1600 x 900` light-paper PNG image (`S6-06`, `PNG1`).
 *
 * Reuses [PageExportRenderer] so PNG output matches [InkPdfExporter] and the on-screen board
 * exactly, including `plain`, `ruled`, `grid`, and `dots` backgrounds and `BlendMode.Modulate`
 * highlighter compositing.
 */
object InkPngExporter {
    const val PAGE_WIDTH_PX: Int = EXPORT_PAGE_WIDTH_PX
    const val PAGE_HEIGHT_PX: Int = EXPORT_PAGE_HEIGHT_PX

    private const val PNG_QUALITY: Int = 100
    private const val FORMAT_LABEL: String = "PNG"

    /**
     * Atomically writes a `1600 x 900` light-paper PNG of [page] to [outputFile].
     *
     * Must be invoked on a background dispatcher. Writes to a sibling `.tmp` file before renaming
     * to [outputFile], cleans up `.tmp` on failure, and recycles the software bitmap in `finally`.
     */
    fun exportPageToPng(
        page: Page,
        outputFile: File,
        palette: InkSurfacePalette,
        background: PageBackground = page.background,
        imageProvider: InkImageProvider? = null,
    ): PngExportResult {
        require(!palette.isDarkTheme) { "PNG export requires a light-paper palette (PNG1)" }
        val parent = ensureExportParentDir(outputFile, FORMAT_LABEL)
        val tmpFile = File(parent, "${outputFile.name}$EXPORT_TMP_SUFFIX")
        val pageBitmap = Bitmap.createBitmap(PAGE_WIDTH_PX, PAGE_HEIGHT_PX, Bitmap.Config.ARGB_8888)

        try {
            PageExportRenderer(pageBitmap).render(
                page = page,
                palette = palette,
                background = background,
                imageProvider = imageProvider,
            )
            writeExportFileAtomically(tmpFile, outputFile, FORMAT_LABEL) { stream ->
                val encoded = pageBitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)
                if (!encoded) {
                    throw IOException("Failed to encode PNG image: $outputFile")
                }
            }
            return PngExportResult(
                widthPx = PAGE_WIDTH_PX,
                heightPx = PAGE_HEIGHT_PX,
                sizeBytes = outputFile.length(),
            )
        } finally {
            if (!pageBitmap.isRecycled) pageBitmap.recycle()
        }
    }
}
