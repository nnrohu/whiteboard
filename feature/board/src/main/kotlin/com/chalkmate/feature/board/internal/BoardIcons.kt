package com.chalkmate.feature.board.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val VIEWPORT_SIZE = 24f
private val IconSize = 24.dp

internal object BoardIcons {
    val AllBoards: ImageVector by lazy {
        filledIcon(
            name = "BoardAllBoards",
            pathData = "M20,11H7.83L13.42,5.41L12,4L4,12L12,20L13.41,18.59L7.83,13H20V11Z",
        )
    }

    val Pen: ImageVector by lazy {
        filledIcon(
            name = "BoardPen",
            pathData = "M3,17.25V21H6.75L17.81,9.94L14.06,6.19L3,17.25Z" +
                "M20.71,7.04C21.1,6.65 21.1,6.02 20.71,5.63L18.37,3.29" +
                "C17.98,2.9 17.35,2.9 16.96,3.29L15.13,5.12L18.88,8.87L20.71,7.04Z",
        )
    }

    val Highlighter: ImageVector by lazy {
        filledIcon(
            name = "BoardHighlighter",
            pathData = "M15.14,3.29L20.71,8.86L10.71,18.86L5.14,13.29L15.14,3.29Z" +
                "M4.5,14.7L9.3,19.5L5.5,20.2L3.8,18.5L4.5,14.7Z" +
                "M3,21H21V23H3V21Z",
        )
    }

    val Eraser: ImageVector by lazy {
        strokedIcon(
            name = "BoardEraser",
            strokeWidth = 2f,
            paths = listOf(
                "M14,4L20,10L10,20H5.5L3.5,18V14.5L14,4Z",
                "M8.5,9.5L14.5,15.5",
                "M9.5,20H20",
            ),
        )
    }

    val Undo: ImageVector by lazy {
        filledIcon(
            name = "BoardUndo",
            pathData = "M12.5,8C9.85,8 7.45,9 5.6,10.6L2,7V16H11L7.38,12.38" +
                "C8.77,11.22 10.54,10.5 12.5,10.5C16.04,10.5 19.05,12.81 20.1,16" +
                "L22.47,15.22C21.08,11.03 17.15,8 12.5,8Z",
        )
    }

    val Redo: ImageVector by lazy {
        filledIcon(
            name = "BoardRedo",
            pathData = "M18.4,10.6C16.55,9 14.15,8 11.5,8C6.85,8 2.92,11.03 1.53,15.22" +
                "L3.9,16C4.95,12.81 7.96,10.5 11.5,10.5C13.46,10.5 15.23,11.22 16.62,12.38" +
                "L13,16H22V7L18.4,10.6Z",
        )
    }

    val PreviousPage: ImageVector by lazy {
        filledIcon(
            name = "BoardPreviousPage",
            pathData = "M15.41,7.41L14,6L8,12L14,18L15.41,16.59L10.83,12Z",
        )
    }

    val NextPage: ImageVector by lazy {
        filledIcon(
            name = "BoardNextPage",
            pathData = "M10,6L8.59,7.41L13.17,12L8.59,16.59L10,18L16,12Z",
        )
    }

    val AddPage: ImageVector by lazy {
        filledIcon(
            name = "BoardAddPage",
            pathData = "M19,13H13V19H11V13H5V11H11V5H13V11H19V13Z",
        )
    }

    val DeletePage: ImageVector by lazy {
        filledIcon(
            name = "BoardDeletePage",
            pathData = "M6,19C6,20.1 6.9,21 8,21H16C17.1,21 18,20.1 18,19V7H6V19Z" +
                "M19,4H15.5L14.5,3H9.5L8.5,4H5V6H19V4Z",
        )
    }

    val StylusOnly: ImageVector by lazy {
        strokedIcon(
            name = "BoardStylusOnly",
            strokeWidth = 2f,
            paths = listOf(
                "M12,3L17.5,11.5L15,16H9L6.5,11.5L12,3Z",
                "M12,3V10.5",
                "M8,19H16",
            ),
        )
    }

    val ZoomOut: ImageVector by lazy {
        strokedIcon(
            name = "BoardZoomOut",
            strokeWidth = 2f,
            paths = listOf(
                "M10.5,4A6.5,6.5 0 1,0 10.5,17A6.5,6.5 0 1,0 10.5,4Z",
                "M7.5,10.5H13.5",
                "M15.5,15.5L20,20",
            ),
        )
    }

    val ZoomIn: ImageVector by lazy {
        strokedIcon(
            name = "BoardZoomIn",
            strokeWidth = 2f,
            paths = listOf(
                "M10.5,4A6.5,6.5 0 1,0 10.5,17A6.5,6.5 0 1,0 10.5,4Z",
                "M7.5,10.5H13.5",
                "M10.5,7.5V13.5",
                "M15.5,15.5L20,20",
            ),
        )
    }

    val MoveUp: ImageVector by lazy {
        filledIcon(
            name = "BoardMoveUp",
            pathData = "M7.41,15.41L12,10.83L16.59,15.41L18,14L12,8L6,14Z",
        )
    }

    val MoveDown: ImageVector by lazy {
        filledIcon(
            name = "BoardMoveDown",
            pathData = "M7.41,8.59L12,13.17L16.59,8.59L18,10L12,16L6,10Z",
        )
    }

    val MoveLeft: ImageVector by lazy {
        filledIcon(
            name = "BoardMoveLeft",
            pathData = "M15.41,16.59L10.83,12L15.41,7.41L14,6L8,12L14,18Z",
        )
    }

    val MoveRight: ImageVector by lazy {
        filledIcon(
            name = "BoardMoveRight",
            pathData = "M8.59,16.59L13.17,12L8.59,7.41L10,6L16,12L10,18Z",
        )
    }

    private fun filledIcon(name: String, pathData: String): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = VIEWPORT_SIZE,
        viewportHeight = VIEWPORT_SIZE,
    ).apply {
        addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black),
        )
    }.build()

    private fun strokedIcon(name: String, strokeWidth: Float, paths: List<String>): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = VIEWPORT_SIZE,
        viewportHeight = VIEWPORT_SIZE,
    ).apply {
        paths.forEach { data ->
            addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}
