package com.chalkmate.core.ui.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.Autopilot
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.ui.R

/**
 * Subtle read-only badge marking a board element authored by Autopilot (`Author.Ai`, ADR 0018).
 */
@Composable
fun AiAttributionBadge(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.ui_ai_attribution_description)
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
        shape = RoundedCornerShape(ChalkmateDimensions.PresentHudCornerRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(
            width = ChalkmateDimensions.ToggleBorderStroke,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = ChalkmateDimensions.BarPadding,
                vertical = ChalkmateDimensions.BarItemSpacing,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Icon(
                imageVector = ChalkmateIcons.Autopilot,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(ChalkmateDimensions.ResizeHandleVisualSize),
            )
            Text(
                text = stringResource(R.string.ui_ai_attribution_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
