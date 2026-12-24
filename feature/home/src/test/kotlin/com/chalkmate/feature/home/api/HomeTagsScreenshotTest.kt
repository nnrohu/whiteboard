package com.chalkmate.feature.home.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
import com.chalkmate.feature.home.R
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HomeTagsScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `home tags filter phone light`() = capture("home_tags_filter_light", false, filteredState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `home tags filter phone dark`() = capture("home_tags_filter_dark", true, filteredState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `home manage tags dialog light`() = captureDialog("home_tags_dialog_light", false, dialogState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `home manage tags dialog dark`() = captureDialog("home_tags_dialog_dark", true, dialogState())

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `home tags tablet light`() = capture("home_tags_tablet_light", false, filteredState(activeFilter = null))

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `home tags tablet dark`() = capture("home_tags_tablet_dark", true, filteredState(activeFilter = null))

    private fun filteredState(activeFilter: String? = "Math"): HomeUiState {
        val items = listOf(
            HomeBoardItem(
                id = BoardId("b_tag1"),
                title = "Fractions",
                pageCount = 4,
                editedToday = true,
                editedWhen = "10:15",
                tags = listOf("Math", "Grade 8", "Revision", "Term 1"),
            ),
            HomeBoardItem(
                id = BoardId("b_tag2"),
                title = "Optics",
                pageCount = 2,
                editedToday = false,
                editedWhen = "20 Dec",
                tags = listOf("Science"),
            ),
        )
        return HomeUiState(
            items = items,
            isLoaded = true,
            availableTags = listOf("Grade 8", "Math", "Revision", "Science", "Term 1"),
            activeTagFilter = activeFilter,
        )
    }

    private fun dialogState(): HomeUiState = filteredState(activeFilter = null).copy(
        manageTagsDialog = ManageTagsDialogState(
            boardId = BoardId("b_tag1"),
            boardTitle = "Fractions",
            selectedTags = linkedSetOf("Math", "Grade 8"),
            availableTags = listOf("Grade 8", "Math", "Revision", "Science", "Term 1"),
            draftTag = "Quiz",
        ),
    )

    private fun capture(name: String, darkTheme: Boolean, state: HomeUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(uiState = state)
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureDialog(name: String, darkTheme: Boolean, state: HomeUiState) {
        var shownState by mutableStateOf(filteredState(activeFilter = null))
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(uiState = shownState)
            }
        }
        composeTestRule.waitForIdle()
        try {
            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.runOnUiThread {
                shownState = state
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            }
            repeat(DIALOG_FRAME_ADVANCES) {
                composeTestRule.mainClock.advanceTimeByFrame()
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            composeTestRule.mainClock.advanceTimeBy(DIALOG_SETTLE_MS)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            composeTestRule.onNodeWithText(
                composeTestRule.activity.getString(R.string.home_manage_tags_title),
            ).assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private companion object {
        const val DIALOG_FRAME_ADVANCES = 10
        const val DIALOG_SETTLE_MS = 600L
    }
}
