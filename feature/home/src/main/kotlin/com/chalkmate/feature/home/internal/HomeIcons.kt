package com.chalkmate.feature.home.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val VIEWPORT_SIZE = 24f
private val IconSize = 24.dp

/**
 * Vector icons for `feature:home` matching `feature:board` conventions until A1 provides shared
 * icon tokens (#83).
 */
internal object HomeIcons {
    val Add: ImageVector by lazy {
        filledIcon(
            name = "HomeAdd",
            pathData = "M19,13H13V19H11V13H5V11H11V5H13V11H19V13Z",
        )
    }

    val MoreOptions: ImageVector by lazy {
        filledIcon(
            name = "HomeMoreOptions",
            pathData = "M12,8C13.1,8 14,7.1 14,6C14,4.9 13.1,4 12,4C10.9,4 10,4.9 10,6" +
                "C10,7.1 10.9,8 12,8ZM12,10C10.9,10 10,10.9 10,12C10,13.1 10.9,14 12,14" +
                "C13.1,14 14,13.1 14,12C14,10.9 13.1,10 12,10ZM12,16C10.9,16 10,16.9 10,18" +
                "C10,19.1 10.9,20 12,20C13.1,20 14,19.1 14,18C14,16.9 13.1,16 12,16Z",
        )
    }

    val EmptyBoards: ImageVector by lazy {
        filledIcon(
            name = "HomeEmptyBoards",
            pathData = "M19,3H5C3.9,3 3,3.9 3,5V19C3,20.1 3.9,21 5,21H19C20.1,21 21,20.1 21,19V5" +
                "C21,3.9 20.1,3 19,3ZM19,19H5V5H19V19ZM7,12H17V14H7V12ZM7,8H17V10H7V8Z",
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
}
