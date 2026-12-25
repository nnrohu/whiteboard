package com.chalkmate.feature.board.api

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.LocalPageThumbnailDecodeDispatcher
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
class BoardScreenPageThumbnailsScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `pages sheet with cached thumbnails and placeholder light`() = capture("board_page_thumbnails_light", false)

    @Test
    fun `pages sheet with cached thumbnails and placeholder dark`() = capture("board_page_thumbnails_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        val state = BoardScreenTestFixtures.multiBackgroundUiState(currentPageIndex = 1)
        val thumbnails = mapOf(
            state.pages[0].id to samplePng(bgColor = Color.rgb(252, 252, 250), strokeColor = Color.rgb(26, 86, 219)),
            state.pages[1].id to samplePng(bgColor = Color.rgb(255, 249, 230), strokeColor = Color.rgb(180, 83, 9)),
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalPageThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    BoardScreen(
                        uiState = state,
                        pageThumbnails = thumbnails,
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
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
}
