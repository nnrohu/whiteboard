package com.chalkmate.feature.board.internal

import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import com.chalkmate.core.model.Page
import kotlin.math.roundToInt

internal data class SafeEdgeInsetsPx(val start: Int, val top: Int, val end: Int, val bottom: Int)

internal data class LayoutSpacingPx(val stagePadding: Int, val belowPageGap: Int)

internal data class StageRectPx(val start: Int, val top: Int, val width: Int, val height: Int)

internal data class MeasuredBoardFrame(
    val pageBarPlaceable: Placeable,
    val toolbarPlaceable: Placeable,
    val pagePlaceable: Placeable,
    val pageBarPosition: IntOffset,
    val toolbarPosition: IntOffset,
    val pagePosition: IntOffset,
)

internal fun fitPageSizePx(availableWidth: Int, availableHeight: Int): Pair<Int, Int> {
    val safeW = availableWidth.coerceAtLeast(0)
    val safeH = availableHeight.coerceAtLeast(0)
    if (safeW == 0 || safeH == 0) return 0 to 0
    val targetRatio = Page.WIDTH / Page.HEIGHT
    val widthFirstHeight = (safeW / targetRatio).roundToInt()
    return if (widthFirstHeight <= safeH) {
        safeW to widthFirstHeight
    } else {
        (safeH * targetRatio).roundToInt().coerceAtMost(safeW) to safeH
    }
}

internal fun stageBoundsFor(
    totalWidth: Int,
    totalHeight: Int,
    insets: SafeEdgeInsetsPx,
    bars: BarOccupancyPx,
    stagePadding: Int,
): StageRectPx {
    val start = maxOf(bars.startWidth, insets.start) + stagePadding
    val top = maxOf(bars.topHeight, insets.top) + stagePadding
    val endLimit = totalWidth - maxOf(bars.endWidth, insets.end) - stagePadding
    val bottomLimit = totalHeight - maxOf(bars.bottomHeight, insets.bottom) - stagePadding
    return StageRectPx(
        start = start,
        top = top,
        width = (endLimit - start).coerceAtLeast(0),
        height = (bottomLimit - top).coerceAtLeast(0),
    )
}

internal data class BarOccupancyPx(
    val startWidth: Int = 0,
    val topHeight: Int = 0,
    val endWidth: Int = 0,
    val bottomHeight: Int = 0,
)

@Suppress("LongParameterList")
internal fun measureAndPositionBoardFrame(
    config: BoardLayoutConfiguration,
    totalWidth: Int,
    totalHeight: Int,
    insets: SafeEdgeInsetsPx,
    spacing: LayoutSpacingPx,
    measurePageBar: (Constraints) -> Placeable,
    measureToolbar: (Constraints) -> Placeable,
    measurePage: (Constraints) -> Placeable,
): MeasuredBoardFrame = when (config.pageBarPlacement) {
    PageBarPlacement.TOP_BAR -> layoutWithTopBar(
        toolbarPlacement = config.toolbarPlacement,
        totalWidth = totalWidth,
        totalHeight = totalHeight,
        insets = insets,
        stagePadding = spacing.stagePadding,
        measurePageBar = measurePageBar,
        measureToolbar = measureToolbar,
        measurePage = measurePage,
    )

    PageBarPlacement.BELOW_PAGE -> layoutWithBelowPageBar(
        toolbarPlacement = config.toolbarPlacement,
        totalWidth = totalWidth,
        totalHeight = totalHeight,
        insets = insets,
        spacing = spacing,
        measurePageBar = measurePageBar,
        measureToolbar = measureToolbar,
        measurePage = measurePage,
    )

    PageBarPlacement.END_COLUMN -> layoutWithEndColumnBar(
        toolbarPlacement = config.toolbarPlacement,
        totalWidth = totalWidth,
        totalHeight = totalHeight,
        insets = insets,
        stagePadding = spacing.stagePadding,
        measurePageBar = measurePageBar,
        measureToolbar = measureToolbar,
        measurePage = measurePage,
    )
}

@Suppress("LongParameterList")
private fun layoutWithTopBar(
    toolbarPlacement: ToolbarPlacement,
    totalWidth: Int,
    totalHeight: Int,
    insets: SafeEdgeInsetsPx,
    stagePadding: Int,
    measurePageBar: (Constraints) -> Placeable,
    measureToolbar: (Constraints) -> Placeable,
    measurePage: (Constraints) -> Placeable,
): MeasuredBoardFrame {
    val looseFull = Constraints(maxWidth = totalWidth, maxHeight = totalHeight)
    val pageBar = measurePageBar(looseFull)
    val remainingH = (totalHeight - pageBar.height).coerceAtLeast(0)
    val toolbar = measureToolbar(Constraints(maxWidth = totalWidth, maxHeight = remainingH))

    val isStart = toolbarPlacement == ToolbarPlacement.START_COLUMN
    val occupancy = if (isStart) {
        BarOccupancyPx(startWidth = toolbar.width, topHeight = pageBar.height)
    } else {
        BarOccupancyPx(topHeight = pageBar.height, bottomHeight = toolbar.height)
    }
    val stage = stageBoundsFor(totalWidth, totalHeight, insets, occupancy, stagePadding)
    val (pageW, pageH) = fitPageSizePx(stage.width, stage.height)
    val page = measurePage(Constraints.fixed(pageW, pageH))

    val toolbarPos = if (isStart) {
        IntOffset(0, pageBar.height)
    } else {
        IntOffset(0, totalHeight - toolbar.height)
    }
    return MeasuredBoardFrame(
        pageBarPlaceable = pageBar,
        toolbarPlaceable = toolbar,
        pagePlaceable = page,
        pageBarPosition = IntOffset(0, 0),
        toolbarPosition = toolbarPos,
        pagePosition = centeredInStage(stage, pageW, pageH),
    )
}

@Suppress("LongParameterList")
private fun layoutWithBelowPageBar(
    toolbarPlacement: ToolbarPlacement,
    totalWidth: Int,
    totalHeight: Int,
    insets: SafeEdgeInsetsPx,
    spacing: LayoutSpacingPx,
    measurePageBar: (Constraints) -> Placeable,
    measureToolbar: (Constraints) -> Placeable,
    measurePage: (Constraints) -> Placeable,
): MeasuredBoardFrame {
    val toolbar = measureToolbar(Constraints(maxWidth = totalWidth, maxHeight = totalHeight))
    val isStart = toolbarPlacement == ToolbarPlacement.START_COLUMN
    val occupancy = if (isStart) {
        BarOccupancyPx(startWidth = toolbar.width)
    } else {
        BarOccupancyPx(bottomHeight = toolbar.height)
    }
    val stage = stageBoundsFor(totalWidth, totalHeight, insets, occupancy, spacing.stagePadding)
    val pageBar = measurePageBar(Constraints(maxWidth = stage.width, maxHeight = stage.height))
    val pageAvailH = (stage.height - spacing.belowPageGap - pageBar.height).coerceAtLeast(0)
    val (pageW, pageH) = fitPageSizePx(stage.width, pageAvailH)
    val page = measurePage(Constraints.fixed(pageW, pageH))

    val groupHeight = pageH + spacing.belowPageGap + pageBar.height
    val groupTop = stage.top + (stage.height - groupHeight).coerceAtLeast(0) / 2
    val pageX = stage.start + (stage.width - pageW).coerceAtLeast(0) / 2
    val barX = stage.start + (stage.width - pageBar.width).coerceAtLeast(0) / 2
    val toolbarPos = if (isStart) IntOffset(0, 0) else IntOffset(0, totalHeight - toolbar.height)

    return MeasuredBoardFrame(
        pageBarPlaceable = pageBar,
        toolbarPlaceable = toolbar,
        pagePlaceable = page,
        pageBarPosition = IntOffset(barX, groupTop + pageH + spacing.belowPageGap),
        toolbarPosition = toolbarPos,
        pagePosition = IntOffset(pageX, groupTop),
    )
}

@Suppress("LongParameterList")
private fun layoutWithEndColumnBar(
    toolbarPlacement: ToolbarPlacement,
    totalWidth: Int,
    totalHeight: Int,
    insets: SafeEdgeInsetsPx,
    stagePadding: Int,
    measurePageBar: (Constraints) -> Placeable,
    measureToolbar: (Constraints) -> Placeable,
    measurePage: (Constraints) -> Placeable,
): MeasuredBoardFrame {
    val toolbar = measureToolbar(Constraints(maxWidth = totalWidth, maxHeight = totalHeight))
    val isStart = toolbarPlacement == ToolbarPlacement.START_COLUMN
    val barAvailW = if (isStart) (totalWidth - toolbar.width).coerceAtLeast(0) else totalWidth
    val barAvailH = if (isStart) totalHeight else (totalHeight - toolbar.height).coerceAtLeast(0)
    val pageBar = measurePageBar(Constraints(maxWidth = barAvailW, maxHeight = barAvailH))

    val occupancy = if (isStart) {
        BarOccupancyPx(startWidth = toolbar.width, endWidth = pageBar.width)
    } else {
        BarOccupancyPx(endWidth = pageBar.width, bottomHeight = toolbar.height)
    }
    val stage = stageBoundsFor(totalWidth, totalHeight, insets, occupancy, stagePadding)
    val (pageW, pageH) = fitPageSizePx(stage.width, stage.height)
    val page = measurePage(Constraints.fixed(pageW, pageH))

    val toolbarPos = if (isStart) IntOffset(0, 0) else IntOffset(0, totalHeight - toolbar.height)
    return MeasuredBoardFrame(
        pageBarPlaceable = pageBar,
        toolbarPlaceable = toolbar,
        pagePlaceable = page,
        pageBarPosition = IntOffset(totalWidth - pageBar.width, 0),
        toolbarPosition = toolbarPos,
        pagePosition = centeredInStage(stage, pageW, pageH),
    )
}

private fun centeredInStage(stage: StageRectPx, itemWidth: Int, itemHeight: Int): IntOffset = IntOffset(
    x = stage.start + (stage.width - itemWidth).coerceAtLeast(0) / 2,
    y = stage.top + (stage.height - itemHeight).coerceAtLeast(0) / 2,
)
