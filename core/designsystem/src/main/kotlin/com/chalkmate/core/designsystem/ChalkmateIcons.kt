package com.chalkmate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

private const val VIEWPORT_SIZE: Float = 24f
private const val STYLUS_STROKE_WIDTH: Float = 2f

/** Shared 24x24 vector icons exposed by `core:designsystem` (`#83`). */
object ChalkmateIcons {
    /** Trash-can icon representing deleting a page. */
    val DeletePage: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChalkmateDeletePage",
            defaultWidth = ChalkmateDimensions.IconSize,
            defaultHeight = ChalkmateDimensions.IconSize,
            viewportWidth = VIEWPORT_SIZE,
            viewportHeight = VIEWPORT_SIZE,
        ).apply {
            addPath(
                pathData = addPathNodes(
                    "M6,19C6,20.1 6.9,21 8,21H16C17.1,21 18,20.1 18,19V7H6V19Z" +
                        "M19,4H15.5L14.5,3H9.5L8.5,4H5V6H19V4Z",
                ),
                fill = SolidColor(Color.Black),
            )
        }.build()
    }

    /** Stylus-nib icon representing stylus-only input mode. */
    val StylusOnly: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChalkmateStylusOnly",
            defaultWidth = ChalkmateDimensions.IconSize,
            defaultHeight = ChalkmateDimensions.IconSize,
            viewportWidth = VIEWPORT_SIZE,
            viewportHeight = VIEWPORT_SIZE,
        ).apply {
            listOf(
                "M12,3L17.5,11.5L15,16H9L6.5,11.5L12,3Z",
                "M12,3V10.5",
                "M8,19H16",
            ).forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = STYLUS_STROKE_WIDTH,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
}
