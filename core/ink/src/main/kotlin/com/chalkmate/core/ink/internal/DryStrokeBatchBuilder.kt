package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import com.chalkmate.core.ink.api.InkStrokeMapper
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Element
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import android.graphics.Matrix as AndroidMatrix
import androidx.ink.brush.Brush as InkBrush
import androidx.ink.strokes.Stroke as InkStroke

internal const val PARALLEL_BUILD_THRESHOLD: Int = 64
internal const val MAX_BUILD_CHUNKS: Int = 8
private const val MIN_BUILD_WORKERS: Int = 2
private const val WORK_STEAL_CHUNK_SIZE: Int = 16
private const val CANCEL_CHECK_STRIDE: Int = 16

/**
 * Splits `[0, strokeCount)` into contiguous, ordered, non-empty chunks for parallel stroke mesh
 * construction. Returns a single range below [PARALLEL_BUILD_THRESHOLD] to avoid coroutine overhead.
 */
internal fun computeBuildChunkRanges(strokeCount: Int, availableProcessors: Int): List<IntRange> = when {
    strokeCount <= 0 -> emptyList()

    strokeCount < PARALLEL_BUILD_THRESHOLD -> listOf(0 until strokeCount)

    else -> {
        val chunkCount = availableProcessors.coerceIn(2, MAX_BUILD_CHUNKS).coerceAtMost(strokeCount)
        val baseSize = strokeCount / chunkCount
        val remainder = strokeCount % chunkCount
        val ranges = ArrayList<IntRange>(chunkCount)
        var start = 0
        for (chunk in 0 until chunkCount) {
            val size = baseSize + if (chunk < remainder) 1 else 0
            ranges += start until (start + size)
            start += size
        }
        ranges
    }
}

private class StrokeBuildChunk(val inkStrokes: List<InkStroke>, val newlyBuilt: List<BuiltDryStroke>)

@Suppress("LongParameterList")
internal suspend fun buildAndRasterizeStrokes(
    composeCanvas: Canvas,
    targetKey: DryPageCacheKey,
    strokes: List<Element.Stroke>,
    strokeCache: DryStrokeCache,
    newlyBuilt: MutableList<BuiltDryStroke>,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    cullOffscreen: Boolean = false,
) {
    val canvasWidth = targetKey.widthPx.toFloat()
    val canvasHeight = targetKey.heightPx.toFloat()
    if (strokes.size >= PARALLEL_BUILD_THRESHOLD) {
        val chunks = buildStrokeChunksParallel(strokes, targetKey.palette, strokeCache)
        chunks.forEach { newlyBuilt += it.newlyBuilt }
        strokeCache.seedAll(newlyBuilt)
        newlyBuilt.clear()
        rasterizeChunksSequential(
            composeCanvas = composeCanvas,
            strokes = strokes,
            chunks = chunks,
            isDarkTheme = targetKey.palette.isDarkTheme,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            pageToCanvasMatrix = pageToCanvasMatrix,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
            cullOffscreen = cullOffscreen,
        )
    } else {
        rasterizeSequential(
            composeCanvas = composeCanvas,
            targetKey = targetKey,
            strokes = strokes,
            strokeCache = strokeCache,
            newlyBuilt = newlyBuilt,
            pageToCanvasMatrix = pageToCanvasMatrix,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
            cullOffscreen = cullOffscreen,
        )
    }
}

private suspend fun buildStrokeChunksParallel(
    strokes: List<Element.Stroke>,
    palette: InkSurfacePalette,
    strokeCache: DryStrokeCache,
): List<StrokeBuildChunk> = coroutineScope {
    val chunkCount = (strokes.size + WORK_STEAL_CHUNK_SIZE - 1) / WORK_STEAL_CHUNK_SIZE
    val results = arrayOfNulls<StrokeBuildChunk>(chunkCount)
    val nextChunk = AtomicInteger(0)
    val workers = Runtime.getRuntime().availableProcessors()
        .coerceIn(MIN_BUILD_WORKERS, MAX_BUILD_CHUNKS)
        .coerceAtMost(chunkCount)
    List(workers) {
        async {
            val brushCache = HashMap<InkStrokeMapper.InkBrushCacheKey, InkBrush>()
            val reusableBatch = MutableStrokeInputBatch()
            while (true) {
                val chunkIdx = nextChunk.getAndIncrement()
                if (chunkIdx >= chunkCount) break
                val start = chunkIdx * WORK_STEAL_CHUNK_SIZE
                val end = minOf(start + WORK_STEAL_CHUNK_SIZE, strokes.size)
                results[chunkIdx] = buildStrokeChunk(
                    strokes,
                    start until end,
                    palette,
                    strokeCache,
                    brushCache,
                    reusableBatch,
                )
            }
        }
    }.awaitAll()
    results.map { checkNotNull(it) }
}

private suspend fun buildStrokeChunk(
    strokes: List<Element.Stroke>,
    range: IntRange,
    palette: InkSurfacePalette,
    strokeCache: DryStrokeCache,
    brushCache: MutableMap<InkStrokeMapper.InkBrushCacheKey, InkBrush>,
    reusableBatch: MutableStrokeInputBatch,
): StrokeBuildChunk {
    val inkStrokes = ArrayList<InkStroke>(range.last - range.first + 1)
    val newlyBuilt = ArrayList<BuiltDryStroke>()
    var count = 0
    for (i in range) {
        if (count % CANCEL_CHECK_STRIDE == 0) currentCoroutineContext().ensureActive()
        val stroke = strokes[i]
        val colorArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
        val (inkStroke, changed) = strokeCache.resolveForBatch(stroke, colorArgb, brushCache, reusableBatch)
        inkStrokes += inkStroke
        if (changed) newlyBuilt += BuiltDryStroke(stroke, colorArgb, inkStroke)
        count++
    }
    return StrokeBuildChunk(inkStrokes, newlyBuilt)
}

@Suppress("LongParameterList")
private suspend fun rasterizeChunksSequential(
    composeCanvas: Canvas,
    strokes: List<Element.Stroke>,
    chunks: List<StrokeBuildChunk>,
    isDarkTheme: Boolean,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    cullOffscreen: Boolean,
) {
    var strokeIndex = 0
    for (chunk in chunks) {
        for (inkStroke in chunk.inkStrokes) {
            if (strokeIndex % CANCEL_CHECK_STRIDE == 0) currentCoroutineContext().ensureActive()
            drawSingleDryStroke(
                canvas = composeCanvas,
                family = strokes[strokeIndex].brush.family,
                inkStroke = inkStroke,
                isDarkTheme = isDarkTheme,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                pageToCanvasMatrix = pageToCanvasMatrix,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
                cullOffscreen = cullOffscreen,
                bounds = strokes[strokeIndex].bounds,
                rotationDegrees = strokes[strokeIndex].rotation,
            )
            strokeIndex++
        }
    }
}

@Suppress("LongParameterList")
private suspend fun rasterizeSequential(
    composeCanvas: Canvas,
    targetKey: DryPageCacheKey,
    strokes: List<Element.Stroke>,
    strokeCache: DryStrokeCache,
    newlyBuilt: MutableList<BuiltDryStroke>,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    cullOffscreen: Boolean,
) {
    val canvasWidth = targetKey.widthPx.toFloat()
    val canvasHeight = targetKey.heightPx.toFloat()
    for (i in strokes.indices) {
        if (i % CANCEL_CHECK_STRIDE == 0) currentCoroutineContext().ensureActive()
        val stroke = strokes[i]
        val colorArgb = targetKey.palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
        val (inkStroke, changed) = strokeCache.resolveForBatch(stroke, colorArgb)
        if (changed) newlyBuilt += BuiltDryStroke(stroke, colorArgb, inkStroke)
        drawSingleDryStroke(
            canvas = composeCanvas,
            family = stroke.brush.family,
            inkStroke = inkStroke,
            isDarkTheme = targetKey.palette.isDarkTheme,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            pageToCanvasMatrix = pageToCanvasMatrix,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
            cullOffscreen = cullOffscreen,
            bounds = stroke.bounds,
            rotationDegrees = stroke.rotation,
        )
    }
}

/**
 * Copies [source] to an immutable snapshot and writes it to [cache] asynchronously so TTFD and
 * `ReportDrawnWhen` never wait on PNG compression or filesystem I/O. The snapshot is owned solely
 * by the background job and always recycled on completion or cancellation.
 */
internal fun launchPersistAsync(
    persistScope: CoroutineScope,
    cache: DryPageDiskCache,
    fingerprint: String,
    source: Bitmap,
) {
    val snapshot = try {
        source.copy(Bitmap.Config.ARGB_8888, false)
    } catch (_: OutOfMemoryError) {
        null
    } ?: return
    val started = AtomicBoolean(false)
    val job = persistScope.launch {
        started.set(true)
        try {
            cache.save(fingerprint, snapshot)
        } finally {
            if (!snapshot.isRecycled) snapshot.recycle()
        }
    }
    job.invokeOnCompletion { cause ->
        if (cause != null && !started.get() && !snapshot.isRecycled) snapshot.recycle()
    }
}
