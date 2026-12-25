package com.chalkmate.feature.present.api

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.ui.api.LocalThumbnailDecodeDispatcher
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

private const val THUMB_PNG_WIDTH = 160
private const val THUMB_PNG_HEIGHT = 90
private const val THUMB_STROKE_WIDTH = 6f

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class PresentScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `hud shown light`() = capture("present_hud_light", false, readyState())

    @Test
    fun `hud shown dark`() = capture("present_hud_dark", true, readyState())

    @Test
    fun `laser active light`() = capture("present_laser_light", false, readyState(isLaserEnabled = true))

    @Test
    fun `laser active dark`() = capture("present_laser_dark", true, readyState(isLaserEnabled = true))

    @Test
    fun `page list sheet light`() = capture("present_page_list_light", false, readyState(isPageListOpen = true))

    @Test
    fun `page list sheet dark`() = capture("present_page_list_dark", true, readyState(isPageListOpen = true))

    @Test
    fun `page list sheet with thumbnails light`() = capture(
        name = "present_page_thumbnails_light",
        darkTheme = false,
        state = readyState(isPageListOpen = true),
        pageThumbnails = sampleThumbnails(),
    )

    @Test
    fun `page list sheet with thumbnails dark`() = capture(
        name = "present_page_thumbnails_dark",
        darkTheme = true,
        state = readyState(isPageListOpen = true),
        pageThumbnails = sampleThumbnails(),
    )

    @Test
    fun `error state light`() = capture("present_error_corrupt_light", false, corruptState())

    @Test
    fun `error state dark`() = capture("present_error_corrupt_dark", true, corruptState())

    private fun capture(
        name: String,
        darkTheme: Boolean,
        state: PresentUiState,
        pageThumbnails: Map<PageId, ByteArray> = emptyMap(),
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    PresentScreen(
                        uiState = state,
                        onPreviousPage = {},
                        onNextPage = {},
                        onJumpToPage = {},
                        onToggleChrome = {},
                        onToggleLaser = {},
                        onOpenPageList = {},
                        onDismissPageList = {},
                        onRetryClick = {},
                        onExitClick = {},
                        pageSurface = { slot, slotMod ->
                            val colors = ChalkmateTheme.colors
                            Box(
                                modifier = slotMod
                                    .background(colors.board.page)
                                    .border(
                                        BorderStroke(ChalkmateDimensions.ToggleBorderStroke, colors.board.pageEdge),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = slot.page.title.orEmpty(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        pageThumbnails = pageThumbnails,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private fun sampleThumbnails(): Map<PageId, ByteArray> {
        val pages = sampleBoard().pages
        return mapOf(
            pages[0].id to samplePng(bgColor = Color.rgb(252, 252, 250), strokeColor = Color.rgb(26, 86, 219)),
            pages[1].id to samplePng(bgColor = Color.rgb(255, 249, 230), strokeColor = Color.rgb(180, 83, 9)),
        )
    }

    private fun samplePng(bgColor: Int, strokeColor: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(THUMB_PNG_WIDTH, THUMB_PNG_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)
        val paint = Paint().apply {
            color = strokeColor
            strokeWidth = THUMB_STROKE_WIDTH
            style = Paint.Style.STROKE
        }
        canvas.drawLine(18f, 30f, 120f, 24f, paint)
        canvas.drawLine(22f, 54f, 138f, 62f, paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private companion object {
        fun sampleBoard() = Board(
            id = BoardId("b_present01"),
            title = "Cell Biology",
            pages = listOf(
                Page(id = PageId("p_present01"), background = PageBackground.PLAIN, title = "Overview"),
                Page(id = PageId("p_present02"), background = PageBackground.RULED, title = "Mitosis"),
                Page(id = PageId("p_present03"), background = PageBackground.GRID),
            ),
        )

        fun readyState(isLaserEnabled: Boolean = false, isPageListOpen: Boolean = false): PresentUiState {
            val board = sampleBoard()
            return PresentUiState(
                isLoading = false,
                boardId = board.id,
                boardTitle = board.title,
                pages = board.pages,
                activePageIndex = 1,
                isLaserEnabled = isLaserEnabled,
                isPageListOpen = isPageListOpen,
            )
        }

        fun corruptState() = PresentUiState(
            isLoading = false,
            boardId = BoardId("b_present01"),
            errorKind = PresentErrorKind.CORRUPT_BOARD,
        )
    }
}
