package com.chalkmate.feature.settings.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.feature.settings.R
import com.chalkmate.feature.settings.api.PreviewCacheStatus

private const val BYTES_PER_KB = 1_024L
private const val BYTES_PER_MB = 1_024L * 1_024L

@Composable
internal fun StorageSection(
    cacheBytes: Long,
    isClearing: Boolean,
    statusMessage: PreviewCacheStatus?,
    onClearCache: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = stringResource(R.string.settings_section_storage),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                        vertical = ChalkmateDimensions.SheetVerticalPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
            ) {
                PreviewCacheRow(cacheBytes = cacheBytes)
                OutlinedButton(
                    onClick = onClearCache,
                    enabled = cacheBytes > 0L && !isClearing,
                    modifier = Modifier.sizeIn(
                        minWidth = ChalkmateDimensions.TouchTargetMin,
                        minHeight = ChalkmateDimensions.TouchTargetMin,
                    ),
                ) {
                    Text(text = stringResource(R.string.settings_storage_clear_cache))
                }
                if (statusMessage != null) {
                    val isFailed = statusMessage == PreviewCacheStatus.FAILED
                    Text(
                        text = stringResource(
                            if (isFailed) {
                                R.string.settings_storage_cache_clear_failed
                            } else {
                                R.string.settings_storage_cache_cleared
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isFailed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCacheRow(cacheBytes: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.settings_storage_preview_cache_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_storage_preview_cache_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        Text(
            text = formatPreviewCacheSize(cacheBytes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun formatPreviewCacheSize(bytes: Long): String {
    val safeBytes = bytes.coerceAtLeast(0L)
    return when {
        safeBytes >= BYTES_PER_MB ->
            stringResource(R.string.settings_storage_size_mb, safeBytes.toDouble() / BYTES_PER_MB)

        safeBytes >= BYTES_PER_KB ->
            stringResource(R.string.settings_storage_size_kb, safeBytes.toDouble() / BYTES_PER_KB)

        else -> stringResource(R.string.settings_storage_size_bytes, safeBytes)
    }
}
