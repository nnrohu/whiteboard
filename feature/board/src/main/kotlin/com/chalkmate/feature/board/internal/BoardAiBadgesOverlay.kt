package com.chalkmate.feature.board.internal

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.ui.api.AiAttributionBadge
import com.chalkmate.feature.board.api.BoardUiState
import kotlin.math.roundToInt

/**
 * Pure read-only overlay placing [AiAttributionBadge] near the top-right corner of every live
 * AI-authored element visible in the current viewport (`ADR 0018`, `S18-06`).
 *
 * Uses zero pointer modifiers so pen, highlighter, eraser, and lasso gestures pass straight through.
 */
@Composable
internal fun BoardAiBadgesOverlay(uiState: BoardUiState, modifier: Modifier = Modifier) {
    val aiElements = uiState.currentPageAiElements
    if (aiElements.isEmpty()) return
    val density = LocalDensity.current
    val marginPx = with(density) { ChalkmateDimensions.BarItemSpacing.roundToPx() }
    val estimatedBadgeWidthPx = with(density) { ChalkmateDimensions.TouchTargetMin.roundToPx() }
    val estimatedBadgeHeightPx = with(density) { ChalkmateDimensions.IconSize.roundToPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toDouble()
        val heightPx = constraints.maxHeight.toDouble()
        if (widthPx <= 0.0 || heightPx <= 0.0) return@BoxWithConstraints

        val maxOffsetX = (constraints.maxWidth - estimatedBadgeWidthPx - marginPx).coerceAtLeast(0)
        val maxOffsetY = (constraints.maxHeight - estimatedBadgeHeightPx - marginPx).coerceAtLeast(0)

        aiElements.forEach { element ->
            val topRight = uiState.viewport.pageToScreen(
                pageX = element.bounds.x + element.bounds.w,
                pageY = element.bounds.y,
                windowWidth = widthPx,
                windowHeight = heightPx,
            )
            val isVisible = topRight.x in 0.0..widthPx && topRight.y in 0.0..heightPx
            if (isVisible) {
                val offsetX = (topRight.x.roundToInt() - estimatedBadgeWidthPx).coerceIn(marginPx, maxOffsetX)
                val offsetY = topRight.y.roundToInt().coerceIn(marginPx, maxOffsetY)
                AiAttributionBadge(
                    modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                )
            }
        }
    }
}
