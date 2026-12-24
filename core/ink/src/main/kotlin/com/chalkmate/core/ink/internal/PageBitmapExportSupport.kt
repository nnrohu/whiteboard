package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkImageProvider
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.graphics.Paint as ComposePaint

internal const val EXPORT_PAGE_WIDTH_PX: Int = 1600
internal const val EXPORT_PAGE_HEIGHT_PX: Int = 900
internal const val EXPORT_TMP_SUFFIX: String = ".tmp"

/**
 * Shared single-page `1600 x 900` software rasterizer reused by PDF and PNG exporters so both
 * emit identical paper patterns and `CanvasStrokeRenderer` highlighter compositing (`PNG1`, `PDF1`).
 */
internal class PageExportRenderer(private val target: Bitmap) {
    private val androidCanvas: AndroidCanvas = AndroidCanvas(target)
    private val composeCanvas: Canvas = Canvas(target.asImageBitmap())
    private val renderer: CanvasStrokeRenderer = CanvasStrokeRenderer.create()
    private val strokeCache: DryStrokeCache = DryStrokeCache()
    private val saveLayerPaint: ComposePaint = ComposePaint()
    private val identityMatrix: Matrix = Matrix()

    fun render(
        page: Page,
        palette: InkSurfacePalette,
        background: PageBackground = page.background,
        imageProvider: InkImageProvider? = null,
    ) {
        drawPageBackground(
            canvas = androidCanvas,
            background = background,
            palette = palette,
            widthPx = target.width,
            heightPx = target.height,
        )
        if (hasInterleavedZOrder(page.elements)) {
            drawInterleavedRuns(
                composeCanvas = composeCanvas,
                runs = buildZOrderRuns(page.elements),
                palette = palette,
                canvasWidth = target.width.toFloat(),
                canvasHeight = target.height.toFloat(),
                pageToCanvasMatrix = identityMatrix,
                strokeCache = strokeCache,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
                imageProvider = imageProvider,
            )
            return
        }
        val strokes = page.elements.filterIsInstance<Element.Stroke>()
        if (strokes.isNotEmpty()) {
            drawStrokeRange(
                canvas = composeCanvas,
                palette = palette,
                strokes = strokes,
                fromIndex = 0,
                canvasWidth = target.width.toFloat(),
                canvasHeight = target.height.toFloat(),
                pageToCanvasMatrix = identityMatrix,
                strokeCache = strokeCache,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
            )
        }
        val nonStrokes = filterNonStrokeElements(page.elements)
        if (nonStrokes.isNotEmpty()) {
            drawNonStrokeElements(androidCanvas, nonStrokes, palette, identityMatrix, imageProvider)
        }
    }
}

internal fun ensureExportParentDir(outputFile: File, label: String): File {
    require(outputFile.name.isNotBlank()) { "$label output file name must not be blank" }
    require(!outputFile.isDirectory) { "$label output file must not be a directory: $outputFile" }
    val parent = outputFile.parentFile ?: throw IOException("Output file has no parent directory: $outputFile")
    if (!parent.exists() && !parent.mkdirs()) {
        throw IOException("Failed to create $label output directory: $parent")
    }
    return parent
}

internal fun writeExportFileAtomically(
    tmpFile: File,
    outputFile: File,
    label: String,
    writeContent: (FileOutputStream) -> Unit,
) {
    var committed = false
    try {
        FileOutputStream(tmpFile).use { stream ->
            writeContent(stream)
            stream.flush()
        }
        if (outputFile.exists() && !outputFile.delete()) {
            throw IOException("Failed to replace existing $label file: $outputFile")
        }
        if (!tmpFile.renameTo(outputFile)) {
            throw IOException("Failed to move temporary $label file to: $outputFile")
        }
        committed = true
    } finally {
        if (!committed) tmpFile.delete()
    }
}
