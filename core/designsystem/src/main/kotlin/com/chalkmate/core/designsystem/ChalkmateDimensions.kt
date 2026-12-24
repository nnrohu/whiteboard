package com.chalkmate.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared layout, chrome, and feedback dimension tokens for Chalkmate screens (`#83`).
 *
 * Screen-specific constants (such as swatch diameters or window breakpoints) remain inside their
 * owning feature module.
 */
object ChalkmateDimensions {
    val TouchTargetMin: Dp = 48.dp
    val IconSize: Dp = 24.dp

    val BarPadding: Dp = 8.dp
    val BarItemSpacing: Dp = 4.dp
    val BarCornerRadius: Dp = 14.dp
    val PopupCornerRadius: Dp = 14.dp
    val ToggleBorderStroke: Dp = 1.dp

    val AnnouncementMargin: Dp = 12.dp
    val AnnouncementHorizontalPadding: Dp = 16.dp
    val AnnouncementVerticalPadding: Dp = 10.dp
    val AnnouncementElevation: Dp = 4.dp

    val ErrorCardPadding: Dp = 24.dp
    val ErrorCardSpacing: Dp = 8.dp
    val ErrorCardMaxWidth: Dp = 400.dp
    val ErrorOuterMargin: Dp = 16.dp

    val SheetHorizontalPadding: Dp = 20.dp
    val SheetVerticalPadding: Dp = 16.dp
    val ListItemHorizontalPadding: Dp = 16.dp
    val ListItemVerticalPadding: Dp = 12.dp
    val SectionSpacing: Dp = 24.dp

    val LassoDashLength: Dp = 8.dp
    val LassoDashGap: Dp = 6.dp
    val SelectionStrokeWidth: Dp = 2.dp
    val LaserCoreWidth: Dp = 4.dp
    val LaserGlowWidth: Dp = 14.dp
    val PresentHudCornerRadius: Dp = 999.dp
    val PresentHudPadding: Dp = 8.dp

    val ResizeHandleVisualSize: Dp = 12.dp
    val ResizeHandleStrokeWidth: Dp = 2.dp
    val ResizeHandleTouchTarget: Dp = 48.dp
    val ImagePlaceholderBorderWidth: Dp = 1.5.dp

    val ThumbnailWidth: Dp = 96.dp
    val ThumbnailHeight: Dp = 54.dp
    val ThumbnailCornerRadius: Dp = 8.dp
}
