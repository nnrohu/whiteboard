package com.chalkmate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

private const val VIEWPORT_SIZE: Float = 24f
private const val STROKE_WIDTH_DEFAULT: Float = 2f

/** Shared 24x24 vector icons exposed by `core:designsystem` (`#83`, `S5-03`, `S6-03`, `S7-02`). */
object ChalkmateIcons {
    val DeletePage: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateDeletePage",
            pathData = "M6,19C6,20.1 6.9,21 8,21H16C17.1,21 18,20.1 18,19V7H6V19Z" +
                "M19,4H15.5L14.5,3H9.5L8.5,4H5V6H19V4Z",
        )
    }

    val StylusOnly: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateStylusOnly",
            paths = listOf(
                "M12,3L17.5,11.5L15,16H9L6.5,11.5L12,3Z",
                "M12,3V10.5",
                "M8,19H16",
            ),
        )
    }

    val Add: ImageVector by lazy {
        filledIcon(name = "ChalkmateAdd", pathData = "M19,13H13V19H11V13H5V11H11V5H13V11H19V13Z")
    }

    val MoreOptions: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateMoreOptions",
            pathData = "M12,8C13.1,8 14,7.1 14,6C14,4.9 13.1,4 12,4C10.9,4 10,4.9 10,6" +
                "C10,7.1 10.9,8 12,8ZM12,10C10.9,10 10,10.9 10,12C10,13.1 10.9,14 12,14" +
                "C13.1,14 14,13.1 14,12C14,10.9 13.1,10 12,10ZM12,16C10.9,16 10,16.9 10,18" +
                "C10,19.1 10.9,20 12,20C13.1,20 14,19.1 14,18C14,16.9 13.1,16 12,16Z",
        )
    }

    val EmptyBoards: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateEmptyBoards",
            pathData = "M19,3H5C3.9,3 3,3.9 3,5V19C3,20.1 3.9,21 5,21H19C20.1,21 21,20.1 21,19V5" +
                "C21,3.9 20.1,3 19,3ZM19,19H5V5H19V19ZM7,12H17V14H7V12ZM7,8H17V10H7V8Z",
        )
    }

    val AllBoards: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateAllBoards",
            pathData = "M20,11H7.83L13.42,5.41L12,4L4,12L12,20L13.41,18.59L7.83,13H20V11Z",
        )
    }

    val Pen: ImageVector by lazy {
        filledIcon(
            name = "ChalkmatePen",
            pathData = "M3,17.25V21H6.75L17.81,9.94L14.06,6.19L3,17.25Z" +
                "M20.71,7.04C21.1,6.65 21.1,6.02 20.71,5.63L18.37,3.29" +
                "C17.98,2.9 17.35,2.9 16.96,3.29L15.13,5.12L18.88,8.87L20.71,7.04Z",
        )
    }

    val Highlighter: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateHighlighter",
            pathData = "M15.14,3.29L20.71,8.86L10.71,18.86L5.14,13.29L15.14,3.29Z" +
                "M4.5,14.7L9.3,19.5L5.5,20.2L3.8,18.5L4.5,14.7Z" +
                "M3,21H21V23H3V21Z",
        )
    }

    val Eraser: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateEraser",
            paths = listOf(
                "M14,4L20,10L10,20H5.5L3.5,18V14.5L14,4Z",
                "M8.5,9.5L14.5,15.5",
                "M9.5,20H20",
            ),
        )
    }

    val Undo: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateUndo",
            pathData = "M12.5,8C9.85,8 7.45,9 5.6,10.6L2,7V16H11L7.38,12.38" +
                "C8.77,11.22 10.54,10.5 12.5,10.5C16.04,10.5 19.05,12.81 20.1,16" +
                "L22.47,15.22C21.08,11.03 17.15,8 12.5,8Z",
        )
    }

    val Redo: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateRedo",
            pathData = "M18.4,10.6C16.55,9 14.15,8 11.5,8C6.85,8 2.92,11.03 1.53,15.22" +
                "L3.9,16C4.95,12.81 7.96,10.5 11.5,10.5C13.46,10.5 15.23,11.22 16.62,12.38" +
                "L13,16H22V7L18.4,10.6Z",
        )
    }

    val PreviousPage: ImageVector by lazy {
        filledIcon(name = "ChalkmatePreviousPage", pathData = "M15.41,7.41L14,6L8,12L14,18L15.41,16.59L10.83,12Z")
    }

    val NextPage: ImageVector by lazy {
        filledIcon(name = "ChalkmateNextPage", pathData = "M10,6L8.59,7.41L13.17,12L8.59,16.59L10,18L16,12Z")
    }

    val ZoomOut: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateZoomOut",
            paths = listOf(
                "M10.5,4A6.5,6.5 0 1,0 10.5,17A6.5,6.5 0 1,0 10.5,4Z",
                "M7.5,10.5H13.5",
                "M15.5,15.5L20,20",
            ),
        )
    }

    val ZoomIn: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateZoomIn",
            paths = listOf(
                "M10.5,4A6.5,6.5 0 1,0 10.5,17A6.5,6.5 0 1,0 10.5,4Z",
                "M7.5,10.5H13.5",
                "M10.5,7.5V13.5",
                "M15.5,15.5L20,20",
            ),
        )
    }

    val MoveUp: ImageVector by lazy {
        filledIcon(name = "ChalkmateMoveUp", pathData = "M7.41,15.41L12,10.83L16.59,15.41L18,14L12,8L6,14Z")
    }

    val MoveDown: ImageVector by lazy {
        filledIcon(name = "ChalkmateMoveDown", pathData = "M7.41,8.59L12,13.17L16.59,8.59L18,10L12,16L6,10Z")
    }

    val MoveLeft: ImageVector by lazy {
        filledIcon(name = "ChalkmateMoveLeft", pathData = "M15.41,16.59L10.83,12L15.41,7.41L14,6L8,12L14,18Z")
    }

    val MoveRight: ImageVector by lazy {
        filledIcon(name = "ChalkmateMoveRight", pathData = "M8.59,16.59L13.17,12L8.59,7.41L10,6L16,12L10,18Z")
    }

    val Settings: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateSettings",
            pathData = "M19.14,12.94C19.18,12.64 19.2,12.33 19.2,12C19.2,11.68 19.18,11.36 19.13,11.06" +
                "L21.16,9.48C21.34,9.34 21.39,9.07 21.28,8.87L19.36,5.55C19.24,5.33 18.99,5.26 18.77,5.33" +
                "L16.38,6.29C15.88,5.91 15.35,5.59 14.76,5.35L14.4,2.81C14.36,2.57 14.16,2.4 13.92,2.4" +
                "H10.08C9.84,2.4 9.65,2.57 9.61,2.81L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33" +
                "C5.02,5.25 4.77,5.33 4.65,5.55L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48L4.89,11.06" +
                "C4.84,11.36 4.8,11.69 4.8,12C4.8,12.31 4.82,12.64 4.87,12.94L2.84,14.52" +
                "C2.66,14.66 2.61,14.93 2.72,15.13L4.64,18.45C4.76,18.67 5.01,18.74 5.23,18.67" +
                "L7.62,17.71C8.12,18.09 8.65,18.41 9.24,18.65L9.6,21.19C9.65,21.43 9.84,21.6 10.08,21.6" +
                "H13.92C14.16,21.6 14.36,21.43 14.39,21.19L14.75,18.65C15.34,18.41 15.88,18.09 16.37,17.71" +
                "L18.76,18.67C18.98,18.75 19.23,18.67 19.35,18.45L21.27,15.13C21.39,14.91 21.34,14.66 21.15,14.52" +
                "L19.14,12.94ZM12,15.6C10.02,15.6 8.4,13.98 8.4,12C8.4,10.02 10.02,8.4 12,8.4" +
                "C13.98,8.4 15.6,10.02 15.6,12C15.6,13.98 13.98,15.6 12,15.6Z",
        )
    }

    val Share: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShare",
            paths = listOf(
                "M12,3V15",
                "M7,8L12,3L17,8",
                "M5,14V19C5,20.1 5.9,21 7,21H17C18.1,21 19,20.1 19,19V14",
            ),
        )
    }

    val PageList: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmatePageList",
            paths = listOf(
                "M4,6H20",
                "M4,12H20",
                "M4,18H20",
            ),
        )
    }

    val BackgroundPlain: ImageVector by lazy {
        strokedIcon(name = "ChalkmateBackgroundPlain", paths = listOf("M4,4H20V20H4Z"))
    }

    val BackgroundRuled: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateBackgroundRuled",
            paths = listOf(
                "M4,4H20V20H4Z",
                "M4,9H20",
                "M4,14H20",
            ),
        )
    }

    val BackgroundGrid: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateBackgroundGrid",
            paths = listOf(
                "M4,4H20V20H4Z",
                "M4,9.3H20",
                "M4,14.7H20",
                "M9.3,4V20",
                "M14.7,4V20",
            ),
        )
    }

    val BackgroundDots: ImageVector by lazy {
        filledIcon(
            name = "ChalkmateBackgroundDots",
            pathData = "M6.5,7.5A1,1 0 1,0 6.5,5.5A1,1 0 1,0 6.5,7.5Z" +
                "M12,7.5A1,1 0 1,0 12,5.5A1,1 0 1,0 12,7.5Z" +
                "M17.5,7.5A1,1 0 1,0 17.5,5.5A1,1 0 1,0 17.5,7.5Z" +
                "M6.5,13A1,1 0 1,0 6.5,11A1,1 0 1,0 6.5,13Z" +
                "M12,13A1,1 0 1,0 12,11A1,1 0 1,0 12,13Z" +
                "M17.5,13A1,1 0 1,0 17.5,11A1,1 0 1,0 17.5,13Z" +
                "M6.5,18.5A1,1 0 1,0 6.5,16.5A1,1 0 1,0 6.5,18.5Z" +
                "M12,18.5A1,1 0 1,0 12,16.5A1,1 0 1,0 12,18.5Z" +
                "M17.5,18.5A1,1 0 1,0 17.5,16.5A1,1 0 1,0 17.5,18.5Z",
        )
    }

    val Present: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmatePresent",
            paths = listOf(
                "M3,5H21V17H3Z",
                "M10,8.5L15.5,11L10,13.5Z",
                "M12,17V20",
                "M8,20H16",
            ),
        )
    }

    val Lasso: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateLasso",
            paths = listOf(
                "M8.5,5.5Q12,4.5 15.5,5.5",
                "M18.2,7.5Q20,10.5 18.8,13.8",
                "M16.2,16.2Q13.2,17.8 9.8,17.2",
                "M5.8,7.5Q4,10.5 5.2,13.8",
                "M7.5,16.2L5.8,19.5",
            ),
        )
    }

    val Duplicate: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateDuplicate",
            paths = listOf(
                "M9,9H19V19H9Z",
                "M15,9V5H5V15H9",
            ),
        )
    }

    val EditTitle: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateEditTitle",
            paths = listOf(
                "M5,12.5L13.5,4L17,7.5L8.5,16H5V12.5Z",
                "M11.5,6L15,9.5",
                "M4,20H20",
            ),
        )
    }

    val LaserPointer: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateLaserPointer",
            paths = listOf(
                "M19,19L12.5,12.5",
                "M9,7.5A1.5,1.5 0 1,0 9,10.5A1.5,1.5 0 1,0 9,7.5Z",
                "M9,3.5V5",
                "M3.5,9H5",
                "M5.1,5.1L6.2,6.2",
                "M12.9,5.1L11.8,6.2",
                "M5.1,12.9L6.2,11.8",
            ),
        )
    }

    val ExportImage: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateExportImage",
            paths = listOf(
                "M4,5H20V19H4Z",
                "M4,16L9,11L13.5,15.5L16,13L20,17",
                "M14.5,7.5A1,1 0 1,0 14.5,9.5A1,1 0 1,0 14.5,7.5Z",
            ),
        )
    }

    val Close: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateClose",
            paths = listOf(
                "M6,6L18,18",
                "M18,6L6,18",
            ),
        )
    }

    val Shapes: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapes",
            paths = listOf(
                "M12,3L17.5,11H6.5L12,3Z",
                "M4,14H10.5V20.5H4Z",
                "M17,14A3.25,3.25 0 1,0 17,20.5A3.25,3.25 0 1,0 17,14Z",
            ),
        )
    }

    val ShapeLine: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeLine",
            paths = listOf("M5,19L19,5"),
        )
    }

    val ShapeArrow: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeArrow",
            paths = listOf(
                "M5,19L19,5",
                "M12,5H19V12",
            ),
        )
    }

    val ShapeRectangle: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeRectangle",
            paths = listOf("M4,6H20V18H4Z"),
        )
    }

    val ShapeEllipse: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeEllipse",
            paths = listOf("M12,6A8,6 0 1,0 12,18A8,6 0 1,0 12,6Z"),
        )
    }

    val ShapeTriangle: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeTriangle",
            paths = listOf("M12,4L20,19H4L12,4Z"),
        )
    }

    val TextTool: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateTextTool",
            paths = listOf(
                "M5,6H19",
                "M12,6V19",
                "M9,19H15",
            ),
        )
    }

    val InsertImage: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateInsertImage",
            paths = listOf(
                "M19,12V19H4V6H12",
                "M4,16L8.5,11.5L12.5,15.5L15.5,13L19,16.5",
                "M18,4V10",
                "M15,7H21",
            ),
        )
    }

    val Edit: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateEdit",
            paths = listOf(
                "M4,20H8L18.5,9.5L14.5,5.5L4,16V20Z",
                "M12.5,7.5L16.5,11.5",
            ),
        )
    }

    val DuplicatePage: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateDuplicatePage",
            paths = listOf(
                "M9,7H19V20H9Z",
                "M15,7V4H5V17H9",
                "M14,11V16",
                "M11.5,13.5H16.5",
            ),
        )
    }

    val ClearPage: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateClearPage",
            paths = listOf(
                "M5,4H19V20H5Z",
                "M9,9L15,15",
                "M15,9L9,15",
            ),
        )
    }

    val BringToFront: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateBringToFront",
            paths = listOf(
                "M4,4H20",
                "M12,20V8",
                "M7,13L12,8L17,13",
            ),
        )
    }

    val SendToBack: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateSendToBack",
            paths = listOf(
                "M4,20H20",
                "M12,4V16",
                "M7,11L12,16L17,11",
            ),
        )
    }

    val Search: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateSearch",
            paths = listOf(
                "M11,4A7,7 0 1,0 11,18A7,7 0 1,0 11,4Z",
                "M16.2,16.2L20.5,20.5",
            ),
        )
    }

    val Sort: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateSort",
            paths = listOf(
                "M4,7H20",
                "M4,12H15",
                "M4,17H10",
            ),
        )
    }

    val Import: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateImport",
            paths = listOf(
                "M12,15V3",
                "M7,10L12,15L17,10",
                "M5,15V19C5,20.1 5.9,21 7,21H17C18.1,21 19,20.1 19,19V15",
            ),
        )
    }

    val Backup: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateBackup",
            paths = listOf(
                "M4,4H20V8H4Z",
                "M5.5,8V19C5.5,19.6 5.9,20 6.5,20H17.5C18.1,20 18.5,19.6 18.5,19V8",
                "M10,12.5H14",
            ),
        )
    }

    val Templates: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateTemplates",
            paths = listOf(
                "M4,4H20V20H4Z",
                "M4,10H20",
                "M10,10V20",
            ),
        )
    }

    val ImportPdf: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateImportPdf",
            paths = listOf(
                "M6,3H14L19,8V21H6Z",
                "M14,3V8H19",
                "M12.5,11V17",
                "M9.5,14.5L12.5,17.5L15.5,14.5",
            ),
        )
    }

    val Copy: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateCopy",
            paths = listOf(
                "M9,8H19V21H9Z",
                "M5,16V3H15V6",
            ),
        )
    }

    val Paste: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmatePaste",
            paths = listOf(
                "M9,3H15V6H9Z",
                "M9,4.5H6V21H18V4.5H15",
                "M9,12H15",
                "M9,16H13",
            ),
        )
    }

    val Timer: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateTimer",
            paths = listOf(
                "M9,2H15",
                "M12,2V5",
                "M12,5A8,8 0 1,0 12,21A8,8 0 1,0 12,5Z",
                "M12,13L15,9.5",
                "M18.5,5.5L20,4",
            ),
        )
    }

    val ShapeSnap: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateShapeSnap",
            paths = listOf(
                "M4,15L9,6L14,15Z",
                "M16.5,5V11",
                "M13.5,8H19.5",
                "M13,16A3.5,3.5 0 1,0 20,16A3.5,3.5 0 1,0 13,16Z",
            ),
        )
    }

    val PresentTools: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmatePresentTools",
            paths = listOf(
                "M4,7H20",
                "M4,12H20",
                "M4,17H20",
                "M8,5V9",
                "M16,10V14",
                "M11,15V19",
            ),
        )
    }

    val Spotlight: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateSpotlight",
            paths = listOf(
                "M3,5H21V19H3Z",
                "M12,8.5A3.5,3.5 0 1,0 12,15.5A3.5,3.5 0 1,0 12,8.5Z",
            ),
        )
    }

    val Curtain: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateCurtain",
            paths = listOf(
                "M4,4H20V20H4Z",
                "M4,12H20",
                "M9,15.5L12,18.5L15,15.5",
            ),
        )
    }

    val QuickMarkup: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateQuickMarkup",
            paths = listOf(
                "M4,18C7,14 9,18 12,13C14,9 16,11 20,7",
                "M4,20H20",
            ),
        )
    }

    val Tag: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateTag",
            paths = listOf(
                "M3,12V4H11L20,13L12,21L3,12Z",
                "M7.5,8.5A0.8,0.8 0 1,0 7.5,6.9A0.8,0.8 0 1,0 7.5,8.5Z",
            ),
        )
    }

    val HandwritingToText: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateHandwritingToText",
            paths = listOf(
                "M3,17C5.5,12 7,17 9.5,13",
                "M11,11L13.5,8.5L11,6",
                "M14,7H21",
                "M17.5,7V18",
                "M15.5,18H19.5",
            ),
        )
    }

    val ModelDownload: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateModelDownload",
            paths = listOf(
                "M7,16H6A4,4 0 0,1 6,8A5,5 0 0,1 16,7.5A3.5,3.5 0 0,1 18,14.5",
                "M12,11V20",
                "M9,17L12,20L15,17",
            ),
        )
    }

    val Equation: ImageVector by lazy {
        strokedIcon(
            name = "ChalkmateEquation",
            paths = listOf(
                "M18,6V4H6L13,12L6,20H18V18",
            ),
        )
    }

    private fun filledIcon(name: String, pathData: String): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = ChalkmateDimensions.IconSize,
        defaultHeight = ChalkmateDimensions.IconSize,
        viewportWidth = VIEWPORT_SIZE,
        viewportHeight = VIEWPORT_SIZE,
    ).apply {
        addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black))
    }.build()

    private fun strokedIcon(name: String, paths: List<String>, strokeWidth: Float = STROKE_WIDTH_DEFAULT): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = ChalkmateDimensions.IconSize,
            defaultHeight = ChalkmateDimensions.IconSize,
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
