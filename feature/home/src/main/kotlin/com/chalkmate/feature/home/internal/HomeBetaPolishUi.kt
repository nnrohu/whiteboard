package com.chalkmate.feature.home.internal

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.feature.home.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Dispatcher used to decode cached board thumbnail PNG bytes off the main thread (`HT1`). */
internal val LocalThumbnailDecodeDispatcher = compositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

/**
 * Compact 16:9 board preview thumbnail decoded off the main thread from cached dry-page PNG
 * bytes (`HT1`). Falls back to a calm paper placeholder on cache miss or decode failure.
 */
@Composable
internal fun BoardThumbnailPreview(pngBytes: ByteArray?, modifier: Modifier = Modifier, fillWidth: Boolean = false) {
    val decodeDispatcher = LocalThumbnailDecodeDispatcher.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = pngBytes, key2 = decodeDispatcher) {
        value = if (pngBytes == null) {
            null
        } else {
            withContext(decodeDispatcher) { decodeThumbnailBitmap(pngBytes) }
        }
    }
    val borderStroke = dimensionResource(R.dimen.home_card_border_stroke)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val shape = RoundedCornerShape(ChalkmateDimensions.ThumbnailCornerRadius)
    val sizeModifier = if (fillWidth) {
        modifier
            .fillMaxWidth()
            .aspectRatio(ChalkmateDimensions.ThumbnailWidth / ChalkmateDimensions.ThumbnailHeight)
    } else {
        modifier.size(
            width = ChalkmateDimensions.ThumbnailWidth,
            height = ChalkmateDimensions.ThumbnailHeight,
        )
    }

    Surface(
        modifier = sizeModifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ChalkmateIcons.BackgroundPlain,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

private fun decodeThumbnailBitmap(pngBytes: ByteArray): ImageBitmap? = runCatching {
    BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)?.asImageBitmap()
}.getOrNull()

@Composable
internal fun HomeTemplatesIconButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Templates,
            contentDescription = stringResource(R.string.home_action_templates),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeTemplatesSheet(
    isCreatingBoard: Boolean,
    onTemplateSelected: (BoardTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        HomeTemplatesSheetContent(
            isCreatingBoard = isCreatingBoard,
            onTemplateSelected = onTemplateSelected,
        )
    }
}

@Composable
internal fun HomeTemplatesSheetContent(
    isCreatingBoard: Boolean,
    onTemplateSelected: (BoardTemplate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = ChalkmateDimensions.SheetHorizontalPadding
    val verticalPadding = ChalkmateDimensions.SheetVerticalPadding
    val metaSpacing = dimensionResource(R.dimen.home_meta_spacing)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, bottom = verticalPadding),
        verticalArrangement = Arrangement.spacedBy(metaSpacing),
    ) {
        Text(
            text = stringResource(R.string.home_templates_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = metaSpacing),
        )
        BoardTemplate.entries.forEach { template ->
            TemplateOptionRow(
                title = stringResource(templateTitleRes(template)),
                subtitle = stringResource(templateSubtitleRes(template)),
                icon = templateIcon(template),
                enabled = !isCreatingBoard,
                onClick = { onTemplateSelected(template) },
            )
        }
    }
}

@Composable
private fun TemplateOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val spacing = dimensionResource(R.dimen.home_item_spacing)
    val verticalPadding = dimensionResource(R.dimen.home_top_bar_action_spacing)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = targetMin)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(iconSize),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun templateTitleRes(template: BoardTemplate): Int = when (template) {
    BoardTemplate.BLANK -> R.string.home_template_blank_title
    BoardTemplate.RULED_LESSON -> R.string.home_template_ruled_title
    BoardTemplate.GRID_MATH -> R.string.home_template_grid_title
    BoardTemplate.DOT_NOTES -> R.string.home_template_dots_title
}

private fun templateSubtitleRes(template: BoardTemplate): Int = when (template) {
    BoardTemplate.BLANK -> R.string.home_template_blank_subtitle
    BoardTemplate.RULED_LESSON -> R.string.home_template_ruled_subtitle
    BoardTemplate.GRID_MATH -> R.string.home_template_grid_subtitle
    BoardTemplate.DOT_NOTES -> R.string.home_template_dots_subtitle
}

private fun templateIcon(template: BoardTemplate): ImageVector = when (template) {
    BoardTemplate.BLANK -> ChalkmateIcons.BackgroundPlain
    BoardTemplate.RULED_LESSON -> ChalkmateIcons.BackgroundRuled
    BoardTemplate.GRID_MATH -> ChalkmateIcons.BackgroundGrid
    BoardTemplate.DOT_NOTES -> ChalkmateIcons.BackgroundDots
}
