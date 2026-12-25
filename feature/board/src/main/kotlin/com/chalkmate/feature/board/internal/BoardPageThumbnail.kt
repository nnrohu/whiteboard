package com.chalkmate.feature.board.internal

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.ui.api.CachedThumbnailPreview
import com.chalkmate.feature.board.R

/**
 * Compact 16:9 page preview thumbnail delegating off-main-thread decoding to `core:ui`'s
 * [CachedThumbnailPreview] (`PG1`, `PG2`, `S16-05`).
 */
@Composable
internal fun PageJumpThumbnailPreview(
    pngBytes: ByteArray?,
    background: PageBackground,
    modifier: Modifier = Modifier,
) {
    val pageRatio = (Page.WIDTH / Page.HEIGHT).toFloat()
    CachedThumbnailPreview(
        pngBytes = pngBytes,
        fallbackIcon = pageBackgroundIcon(background),
        modifier = modifier
            .width(dimensionResource(R.dimen.board_page_thumbnail_width))
            .aspectRatio(pageRatio),
        shape = RoundedCornerShape(dimensionResource(R.dimen.board_page_thumbnail_corner_radius)),
        containerColor = ChalkmateTheme.colors.board.page,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        borderWidth = dimensionResource(R.dimen.board_page_thumbnail_border_stroke),
        placeholderIconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        placeholderIconSize = dimensionResource(R.dimen.board_page_thumbnail_icon_size),
    )
}
