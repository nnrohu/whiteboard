package com.chalkmate.core.ui.api

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.chalkmate.core.designsystem.ChalkmateDimensions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Dispatcher used to decode cached thumbnail PNG bytes off the main thread (`PG2`, `S16-01`). */
val LocalThumbnailDecodeDispatcher = compositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

/**
 * Shared cached preview thumbnail decoded off the main thread from dry-page PNG bytes (`PG2`).
 *
 * Falls back cleanly to a calm surface showing [fallbackIcon] on cache miss or decode failure,
 * keeping Home cards, Board `"Pages"`, and Present `"Pages"` visually consistent with zero op-log
 * decoding. Callers supply sizing (such as `aspectRatio(16f / 9f)` or fixed `ThumbnailWidth` /
 * `ThumbnailHeight`) via [modifier].
 */
@Suppress("LongParameterList")
@Composable
fun CachedThumbnailPreview(
    pngBytes: ByteArray?,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ChalkmateDimensions.ThumbnailCornerRadius),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = ChalkmateDimensions.ToggleBorderStroke,
    placeholderIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    placeholderIconSize: Dp = ChalkmateDimensions.IconSize,
    contentDescription: String? = null,
) {
    val decodeDispatcher = LocalThumbnailDecodeDispatcher.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = pngBytes, key2 = decodeDispatcher) {
        value = if (pngBytes == null) {
            null
        } else {
            withContext(decodeDispatcher) { decodeThumbnailBitmap(pngBytes) }
        }
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        val decoded = bitmap
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = contentDescription,
                    tint = placeholderIconTint,
                    modifier = Modifier.size(placeholderIconSize),
                )
            }
        }
    }
}

private fun decodeThumbnailBitmap(pngBytes: ByteArray): ImageBitmap? = runCatching {
    BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)?.asImageBitmap()
}.getOrNull()
