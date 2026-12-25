package com.chalkmate.core.ui.api

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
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

private const val THUMB_RATIO = 16f / 9f
private const val PNG_WIDTH = 160
private const val PNG_HEIGHT = 90
private const val STROKE_PX = 6f

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h240dp-xhdpi")
class CachedThumbnailPreviewTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `renders decoded png and calm fallback light`() = capture("core_ui_thumbnail_preview_light", darkTheme = false)

    @Test
    fun `renders decoded png and calm fallback dark`() = capture("core_ui_thumbnail_preview_dark", darkTheme = true)

    @Test
    fun `falls back gracefully on corrupt bytes and passes accessibility checks`() {
        composeTestRule.enableAccessibilityChecks()
        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = false) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(ChalkmateDimensions.SheetVerticalPadding),
                        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.AnnouncementMargin),
                    ) {
                        CachedThumbnailPreview(
                            pngBytes = byteArrayOf(1, 2, 3),
                            fallbackIcon = ChalkmateIcons.BackgroundGrid,
                            contentDescription = "Corrupt preview fallback",
                            modifier = Modifier
                                .width(ChalkmateDimensions.ThumbnailWidth)
                                .aspectRatio(THUMB_RATIO),
                        )
                        CachedThumbnailPreview(
                            pngBytes = samplePng(),
                            fallbackIcon = ChalkmateIcons.BackgroundPlain,
                            contentDescription = "Valid decoded preview",
                            modifier = Modifier
                                .width(ChalkmateDimensions.ThumbnailWidth)
                                .aspectRatio(THUMB_RATIO),
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Corrupt preview fallback").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Valid decoded preview").assertIsDisplayed()
        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
    }

    private fun capture(name: String, darkTheme: Boolean) {
        val png = samplePng()
        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(ChalkmateDimensions.SheetVerticalPadding),
                        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.AnnouncementMargin),
                    ) {
                        CachedThumbnailPreview(
                            pngBytes = png,
                            fallbackIcon = ChalkmateIcons.BackgroundPlain,
                            modifier = Modifier
                                .width(ChalkmateDimensions.ThumbnailWidth)
                                .aspectRatio(THUMB_RATIO),
                        )
                        CachedThumbnailPreview(
                            pngBytes = null,
                            fallbackIcon = ChalkmateIcons.BackgroundGrid,
                            modifier = Modifier
                                .width(ChalkmateDimensions.ThumbnailWidth)
                                .aspectRatio(THUMB_RATIO),
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun samplePng(): ByteArray {
        val bitmap = Bitmap.createBitmap(PNG_WIDTH, PNG_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(252, 252, 250))
        val paint = Paint().apply {
            color = Color.rgb(26, 86, 219)
            strokeWidth = STROKE_PX
            style = Paint.Style.STROKE
        }
        canvas.drawLine(20f, 30f, 130f, 22f, paint)
        canvas.drawLine(24f, 60f, 140f, 66f, paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}
