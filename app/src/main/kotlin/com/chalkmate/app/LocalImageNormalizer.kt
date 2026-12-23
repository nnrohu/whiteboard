package com.chalkmate.app

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

internal const val MAX_BOARD_IMAGE_WIDTH_PX: Int = 1_600
internal const val MAX_BOARD_IMAGE_HEIGHT_PX: Int = 900
internal const val MAX_BOARD_IMAGE_PNG_BYTES: Int = 16 * 1_024 * 1_024
private const val MAX_SOURCE_DIMENSION_PX: Int = 16_384
private const val PNG_QUALITY: Int = 100
private const val HALF_DIVISOR: Float = 2f
private const val DEGREES_90: Float = 90f
private const val DEGREES_180: Float = 180f
private const val DEGREES_270: Float = 270f

/** Normalized offline PNG payload stripped of EXIF/GPS metadata (`EL3`, `S1`). */
internal data class NormalizedBoardImage(val pngBytes: ByteArray, val widthPx: Int, val heightPx: Int) {
    override fun equals(other: Any?): Boolean = other is NormalizedBoardImage &&
        widthPx == other.widthPx &&
        heightPx == other.heightPx &&
        pngBytes.contentEquals(other.pngBytes)

    override fun hashCode(): Int {
        var result = pngBytes.contentHashCode()
        result = 31 * result + widthPx
        result = 31 * result + heightPx
        return result
    }
}

/** Pure EXIF transform specification (rotation degrees + horizontal flip) matching `ExifInterface` tags. */
internal data class ExifTransformSpec(val rotationDegrees: Float = 0f, val flipHorizontal: Boolean = false) {
    val swapsAxes: Boolean
        get() = rotationDegrees == DEGREES_90 || rotationDegrees == DEGREES_270
}

/**
 * Decodes a Photo Picker [uri] (`content://` only), applies EXIF orientation, scales down to fit
 * `<= 1600 x 900`, redraws onto a fresh `ARGB_8888` bitmap, and re-encodes as PNG so no EXIF/GPS
 * metadata survives (`EL3`, `S1`).
 */
@Suppress("TooGenericExceptionCaught")
internal suspend fun normalizePickedImage(
    context: Context,
    uri: Uri,
    ioDispatcher: CoroutineDispatcher,
): Result<NormalizedBoardImage> = withContext(ioDispatcher) {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
        return@withContext Result.failure(IllegalArgumentException("Only content:// image URIs are supported"))
    }
    try {
        val resolver = context.contentResolver
        val orientation = readExifOrientation { resolver.openInputStream(uri) }
        val bounds = decodeImageBounds { resolver.openInputStream(uri) }
            ?: return@withContext Result.failure(IOException("Unable to read image bounds"))
        val decoded = decodeSampledBitmap(bounds.first, bounds.second) { resolver.openInputStream(uri) }
            ?: return@withContext Result.failure(IOException("Unable to decode image bitmap"))
        Result.success(normalizeBitmapToPng(decoded, orientation))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

/**
 * Normalizes raw encoded image bytes (JPEG/PNG/WebP) into a metadata-free `ARGB_8888` PNG fitting
 * within `1600 x 900` with EXIF orientation applied.
 */
internal fun normalizeImageBytes(encodedBytes: ByteArray): Result<NormalizedBoardImage> = runCatching {
    val orientation = readExifOrientation { ByteArrayInputStream(encodedBytes) }
    val bounds = decodeImageBounds { ByteArrayInputStream(encodedBytes) }
        ?: throw IOException("Unable to read image bounds")
    val decoded = decodeSampledBitmap(bounds.first, bounds.second) { ByteArrayInputStream(encodedBytes) }
        ?: throw IOException("Unable to decode image bitmap")
    normalizeBitmapToPng(decoded, orientation)
}

internal fun computeExifTransformSpec(orientation: Int): ExifTransformSpec = when (orientation) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTransformSpec(flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_180 -> ExifTransformSpec(rotationDegrees = DEGREES_180)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTransformSpec(rotationDegrees = DEGREES_180, flipHorizontal = true)
    ExifInterface.ORIENTATION_TRANSPOSE -> ExifTransformSpec(rotationDegrees = DEGREES_90, flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_90 -> ExifTransformSpec(rotationDegrees = DEGREES_90)
    ExifInterface.ORIENTATION_TRANSVERSE -> ExifTransformSpec(rotationDegrees = DEGREES_270, flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_270 -> ExifTransformSpec(rotationDegrees = DEGREES_270)
    else -> ExifTransformSpec()
}

internal fun computeInSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    maxWidth: Int = MAX_BOARD_IMAGE_WIDTH_PX,
    maxHeight: Int = MAX_BOARD_IMAGE_HEIGHT_PX,
): Int {
    if (sourceWidth <= 0 || sourceHeight <= 0) return 1
    var sampleSize = 1
    while (sourceWidth / (sampleSize * 2) >= maxWidth || sourceHeight / (sampleSize * 2) >= maxHeight) {
        sampleSize *= 2
    }
    return sampleSize
}

internal fun computeNormalizedTargetSize(
    orientedWidth: Int,
    orientedHeight: Int,
    maxWidth: Int = MAX_BOARD_IMAGE_WIDTH_PX,
    maxHeight: Int = MAX_BOARD_IMAGE_HEIGHT_PX,
): Pair<Int, Int> {
    val safeW = orientedWidth.coerceAtLeast(1)
    val safeH = orientedHeight.coerceAtLeast(1)
    val scale = minOf(1.0, maxWidth.toDouble() / safeW, maxHeight.toDouble() / safeH)
    val targetW = max(1, (safeW * scale).roundToInt()).coerceAtMost(maxWidth)
    val targetH = max(1, (safeH * scale).roundToInt()).coerceAtMost(maxHeight)
    return targetW to targetH
}

private fun readExifOrientation(openStream: () -> InputStream?): Int = try {
    openStream()?.use { stream ->
        ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    } ?: ExifInterface.ORIENTATION_NORMAL
} catch (_: IOException) {
    ExifInterface.ORIENTATION_NORMAL
} catch (_: SecurityException) {
    ExifInterface.ORIENTATION_NORMAL
}

private fun decodeImageBounds(openStream: () -> InputStream?): Pair<Int, Int>? {
    val opened = openStream() ?: return null
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    opened.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
    val w = options.outWidth
    val h = options.outHeight
    val valid = w in 1..MAX_SOURCE_DIMENSION_PX && h in 1..MAX_SOURCE_DIMENSION_PX
    return if (valid) w to h else null
}

private fun decodeSampledBitmap(sourceWidth: Int, sourceHeight: Int, openStream: () -> InputStream?): Bitmap? {
    val options = BitmapFactory.Options().apply {
        inSampleSize = computeInSampleSize(sourceWidth, sourceHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return openStream()?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
}

private fun normalizeBitmapToPng(source: Bitmap, orientation: Int): NormalizedBoardImage {
    var output: Bitmap? = null
    try {
        val spec = computeExifTransformSpec(orientation)
        val orientedW = if (spec.swapsAxes) source.height else source.width
        val orientedH = if (spec.swapsAxes) source.width else source.height
        val (targetW, targetH) = computeNormalizedTargetSize(orientedW, orientedH)

        val freshBitmap = createBitmap(targetW, targetH)
        output = freshBitmap
        val matrix = buildNormalizationMatrix(source.width, source.height, spec, targetW, targetH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(freshBitmap).drawBitmap(source, matrix, paint)

        val stream = ByteArrayOutputStream()
        check(freshBitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)) {
            "Failed to compress normalized PNG"
        }
        val bytes = stream.toByteArray()
        require(bytes.size in 1..MAX_BOARD_IMAGE_PNG_BYTES) {
            "Normalized PNG size ${bytes.size} exceeds limit $MAX_BOARD_IMAGE_PNG_BYTES"
        }
        return NormalizedBoardImage(pngBytes = bytes, widthPx = targetW, heightPx = targetH)
    } finally {
        if (!source.isRecycled) source.recycle()
        output?.let { if (!it.isRecycled) it.recycle() }
    }
}

private fun buildNormalizationMatrix(
    sourceWidth: Int,
    sourceHeight: Int,
    spec: ExifTransformSpec,
    targetWidth: Int,
    targetHeight: Int,
): Matrix {
    val orientedW = if (spec.swapsAxes) sourceHeight.toFloat() else sourceWidth.toFloat()
    val orientedH = if (spec.swapsAxes) sourceWidth.toFloat() else sourceHeight.toFloat()
    return Matrix().apply {
        postTranslate(-sourceWidth / HALF_DIVISOR, -sourceHeight / HALF_DIVISOR)
        if (spec.flipHorizontal) postScale(-1f, 1f)
        if (spec.rotationDegrees != 0f) postRotate(spec.rotationDegrees)
        postScale(targetWidth.toFloat() / orientedW, targetHeight.toFloat() / orientedH)
        postTranslate(targetWidth / HALF_DIVISOR, targetHeight / HALF_DIVISOR)
    }
}
