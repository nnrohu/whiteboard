package com.chalkmate.feature.board.internal

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.dimensionResource
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.board.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Dispatcher used to decode cached per-page thumbnail PNG bytes off the main thread (`PG1`). */
internal val LocalPageThumbnailDecodeDispatcher = compositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

/**
 * Compact 16:9 page preview thumbnail decoded off the main thread from cached dry-page PNG bytes
 * (`PG1`, `S15-05`). Falls back to a calm paper-background placeholder on cache miss or failure.
 */
@Composable
internal fun PageJumpThumbnailPreview(
    pngBytes: ByteArray?,
    background: PageBackground,
    modifier: Modifier = Modifier,
) {
    val decodeDispatcher = LocalPageThumbnailDecodeDispatcher.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = pngBytes, key2 = decodeDispatcher) {
        value = if (pngBytes == null) {
            null
        } else {
            withContext(decodeDispatcher) { decodePageThumbnailBitmap(pngBytes) }
        }
    }
    val shape = RoundedCornerShape(dimensionResource(R.dimen.board_page_thumbnail_corner_radius))
    val borderStroke = dimensionResource(R.dimen.board_page_thumbnail_border_stroke)
    val thumbWidth = dimensionResource(R.dimen.board_page_thumbnail_width)
    val iconSize = dimensionResource(R.dimen.board_page_thumbnail_icon_size)
    val pageRatio = (Page.WIDTH / Page.HEIGHT).toFloat()

    Surface(
        modifier = modifier
            .width(thumbWidth)
            .aspectRatio(pageRatio),
        shape = shape,
        color = ChalkmateTheme.colors.board.page,
        border = BorderStroke(borderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val decoded = bitmap
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = pageBackgroundIcon(background),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

private fun decodePageThumbnailBitmap(pngBytes: ByteArray): ImageBitmap? = runCatching {
    BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)?.asImageBitmap()
}.getOrNull()
