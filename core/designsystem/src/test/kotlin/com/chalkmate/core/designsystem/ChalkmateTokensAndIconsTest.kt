package com.chalkmate.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChalkmateTokensAndIconsTest {
    @Test
    fun `dimension tokens preserve accessible touch target and positive sizes`() {
        assertEquals(48.dp, ChalkmateDimensions.TouchTargetMin)
        assertEquals(24.dp, ChalkmateDimensions.IconSize)
        assertEquals(8.dp, ChalkmateDimensions.BarPadding)
        assertEquals(4.dp, ChalkmateDimensions.BarItemSpacing)
        assertEquals(14.dp, ChalkmateDimensions.BarCornerRadius)
        assertEquals(14.dp, ChalkmateDimensions.PopupCornerRadius)
        assertEquals(1.dp, ChalkmateDimensions.ToggleBorderStroke)
        assertTrue(ChalkmateDimensions.ErrorCardMaxWidth > ChalkmateDimensions.ErrorCardPadding)
        assertTrue(ChalkmateDimensions.AnnouncementHorizontalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementVerticalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementMargin > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementElevation > 0.dp)
        assertTrue(ChalkmateDimensions.ErrorCardSpacing > 0.dp)
        assertTrue(ChalkmateDimensions.ErrorOuterMargin > 0.dp)
        assertTrue(ChalkmateDimensions.SheetHorizontalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.SheetVerticalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.ListItemHorizontalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.ListItemVerticalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.SectionSpacing > 0.dp)
        assertTrue(ChalkmateDimensions.LassoDashLength > 0.dp)
        assertTrue(ChalkmateDimensions.LassoDashGap > 0.dp)
        assertTrue(ChalkmateDimensions.SelectionStrokeWidth > 0.dp)
        assertTrue(ChalkmateDimensions.LaserCoreWidth > 0.dp)
        assertTrue(ChalkmateDimensions.LaserGlowWidth > ChalkmateDimensions.LaserCoreWidth)
        assertTrue(ChalkmateDimensions.PresentHudCornerRadius > 0.dp)
        assertTrue(ChalkmateDimensions.PresentHudPadding > 0.dp)
        assertTrue(ChalkmateDimensions.ResizeHandleVisualSize > 0.dp)
        assertTrue(ChalkmateDimensions.ResizeHandleStrokeWidth > 0.dp)
        assertEquals(48.dp, ChalkmateDimensions.ResizeHandleTouchTarget)
        assertTrue(ChalkmateDimensions.ImagePlaceholderBorderWidth > 0.dp)
        assertEquals(96.dp, ChalkmateDimensions.ThumbnailWidth)
        assertEquals(54.dp, ChalkmateDimensions.ThumbnailHeight)
        assertEquals(8.dp, ChalkmateDimensions.ThumbnailCornerRadius)
    }

    @Test
    fun `shared icons use 24dp intrinsic size and 24x24 viewport`() {
        val icons = allSharedIcons()
        assertEquals(icons.size, icons.map { it.name }.toSet().size)
        icons.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertEquals(24f, icon.viewportWidth)
            assertEquals(24f, icon.viewportHeight)
        }
    }

    private fun allSharedIcons() = navigationAndDrawingIcons() + shapeAndClassroomIcons()

    private fun navigationAndDrawingIcons() = listOf(
        ChalkmateIcons.DeletePage,
        ChalkmateIcons.StylusOnly,
        ChalkmateIcons.Add,
        ChalkmateIcons.MoreOptions,
        ChalkmateIcons.EmptyBoards,
        ChalkmateIcons.AllBoards,
        ChalkmateIcons.Pen,
        ChalkmateIcons.Highlighter,
        ChalkmateIcons.Eraser,
        ChalkmateIcons.Undo,
        ChalkmateIcons.Redo,
        ChalkmateIcons.PreviousPage,
        ChalkmateIcons.NextPage,
        ChalkmateIcons.ZoomOut,
        ChalkmateIcons.ZoomIn,
        ChalkmateIcons.MoveUp,
        ChalkmateIcons.MoveDown,
        ChalkmateIcons.MoveLeft,
        ChalkmateIcons.MoveRight,
        ChalkmateIcons.Settings,
        ChalkmateIcons.Share,
        ChalkmateIcons.PageList,
        ChalkmateIcons.BackgroundPlain,
        ChalkmateIcons.BackgroundRuled,
        ChalkmateIcons.BackgroundGrid,
        ChalkmateIcons.BackgroundDots,
        ChalkmateIcons.Present,
        ChalkmateIcons.Lasso,
        ChalkmateIcons.Duplicate,
        ChalkmateIcons.EditTitle,
        ChalkmateIcons.LaserPointer,
        ChalkmateIcons.ExportImage,
        ChalkmateIcons.Close,
    )

    private fun shapeAndClassroomIcons() = listOf(
        ChalkmateIcons.Shapes,
        ChalkmateIcons.ShapeLine,
        ChalkmateIcons.ShapeArrow,
        ChalkmateIcons.ShapeRectangle,
        ChalkmateIcons.ShapeEllipse,
        ChalkmateIcons.ShapeTriangle,
        ChalkmateIcons.TextTool,
        ChalkmateIcons.InsertImage,
        ChalkmateIcons.Edit,
        ChalkmateIcons.DuplicatePage,
        ChalkmateIcons.ClearPage,
        ChalkmateIcons.BringToFront,
        ChalkmateIcons.SendToBack,
        ChalkmateIcons.Search,
        ChalkmateIcons.Sort,
        ChalkmateIcons.Import,
        ChalkmateIcons.Backup,
        ChalkmateIcons.Templates,
        ChalkmateIcons.ImportPdf,
        ChalkmateIcons.Copy,
        ChalkmateIcons.Paste,
        ChalkmateIcons.Timer,
        ChalkmateIcons.ShapeSnap,
        ChalkmateIcons.PresentTools,
        ChalkmateIcons.Spotlight,
        ChalkmateIcons.Curtain,
        ChalkmateIcons.QuickMarkup,
        ChalkmateIcons.Tag,
        ChalkmateIcons.HandwritingToText,
        ChalkmateIcons.ModelDownload,
        ChalkmateIcons.Equation,
        ChalkmateIcons.Insert,
        ChalkmateIcons.RotateLeft,
        ChalkmateIcons.RotateRight,
        ChalkmateIcons.RotateReset,
        ChalkmateIcons.Arrange,
    )

    @Test
    fun `stroke width preset tokens match approved Sprint 8 values`() {
        assertEquals(listOf(2.5, 4.5, 9.0), ChalkmateStrokeTokens.penWidths)
        assertEquals(listOf(16.0, 28.0, 44.0), ChalkmateStrokeTokens.highlighterWidths)
        assertEquals(2.5, ChalkmateStrokeTokens.PEN_WIDTH_FINE)
        assertEquals(4.5, ChalkmateStrokeTokens.PEN_WIDTH_MEDIUM)
        assertEquals(9.0, ChalkmateStrokeTokens.PEN_WIDTH_BOLD)
        assertEquals(16.0, ChalkmateStrokeTokens.HIGHLIGHTER_WIDTH_NARROW)
        assertEquals(28.0, ChalkmateStrokeTokens.HIGHLIGHTER_WIDTH_MEDIUM)
        assertEquals(44.0, ChalkmateStrokeTokens.HIGHLIGHTER_WIDTH_WIDE)
    }
}
