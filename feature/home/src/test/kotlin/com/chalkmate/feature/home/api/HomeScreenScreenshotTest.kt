package com.chalkmate.feature.home.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.testing.api.BetaPolishFixtures
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.internal.LocalThumbnailDecodeDispatcher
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
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HomeScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait list light`() =
        capture("home_compact_portrait_light", false, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait list dark`() =
        capture("home_compact_portrait_dark", true, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w673dp-h841dp-port-xhdpi")
    @Test
    fun `foldable medium width grid light`() =
        capture("home_foldable_medium_light", false, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w673dp-h841dp-port-xhdpi")
    @Test
    fun `foldable medium width grid dark`() =
        capture("home_foldable_medium_dark", true, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape grid light`() =
        capture("home_compact_height_light", false, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape grid dark`() =
        capture("home_compact_height_dark", true, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape grid light`() =
        capture("home_tablet_landscape_light", false, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape grid dark`() =
        capture("home_tablet_landscape_dark", true, HomeScreenTestFixtures.populatedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `empty state light`() = capture("home_empty_light", false, HomeScreenTestFixtures.emptyState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `empty state dark`() = capture("home_empty_dark", true, HomeScreenTestFixtures.emptyState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `rename dialog light`() = captureDialog(
        "home_rename_dialog_light",
        false,
        HomeScreenTestFixtures.renameDialogState(),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `rename dialog dark`() = captureDialog(
        "home_rename_dialog_dark",
        true,
        HomeScreenTestFixtures.renameDialogState(),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `delete dialog one page light`() =
        capture("home_delete_one_page_light", false, HomeScreenTestFixtures.deleteDialogState(pageCount = 1))

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `delete dialog one page dark`() =
        capture("home_delete_one_page_dark", true, HomeScreenTestFixtures.deleteDialogState(pageCount = 1))

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `delete dialog multiple pages light`() =
        capture("home_delete_multi_page_light", false, HomeScreenTestFixtures.deleteDialogState(pageCount = 3))

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `delete dialog multiple pages dark`() =
        capture("home_delete_multi_page_dark", true, HomeScreenTestFixtures.deleteDialogState(pageCount = 3))

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `search filtered light`() = capture(
        "home_search_filtered_light",
        false,
        HomeScreenTestFixtures.populatedState().copy(searchQuery = "equations"),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `search filtered dark`() = capture(
        "home_search_filtered_dark",
        true,
        HomeScreenTestFixtures.populatedState().copy(searchQuery = "equations"),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `empty search state light`() = capture(
        "home_empty_search_light",
        false,
        HomeScreenTestFixtures.populatedState().copy(searchQuery = "history"),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `empty search state dark`() = capture(
        "home_empty_search_dark",
        true,
        HomeScreenTestFixtures.populatedState().copy(searchQuery = "history"),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `thumbnail preview light`() = capture(
        "home_thumbnail_preview_light",
        false,
        HomeScreenTestFixtures.populatedState().copy(
            thumbnailsByBoardId = mapOf(
                HomeScreenTestFixtures.sampleItems.first().id to BetaPolishFixtures.sampleThumbnailPngBytes(),
            ),
        ),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `thumbnail preview dark`() = capture(
        "home_thumbnail_preview_dark",
        true,
        HomeScreenTestFixtures.populatedState().copy(
            thumbnailsByBoardId = mapOf(
                HomeScreenTestFixtures.sampleItems.first().id to BetaPolishFixtures.sampleThumbnailPngBytes(),
            ),
        ),
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `templates sheet light`() = captureModal(
        "home_templates_sheet_light",
        false,
        HomeScreenTestFixtures.populatedState().copy(templatesSheetVisible = true),
        R.string.home_templates_sheet_title,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `templates sheet dark`() = captureModal(
        "home_templates_sheet_dark",
        true,
        HomeScreenTestFixtures.populatedState().copy(templatesSheetVisible = true),
        R.string.home_templates_sheet_title,
    )

    private fun capture(name: String, darkTheme: Boolean, state: HomeUiState) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    HomeScreen(uiState = state)
                }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private fun captureDialog(name: String, darkTheme: Boolean, state: HomeUiState) = captureModal(
        name = name,
        darkTheme = darkTheme,
        state = state,
        expectedTitleRes = R.string.home_rename_dialog_title,
    )

    private fun captureModal(name: String, darkTheme: Boolean, state: HomeUiState, expectedTitleRes: Int) {
        var shownState by mutableStateOf(HomeScreenTestFixtures.populatedState())
        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    HomeScreen(uiState = shownState)
                }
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
            composeTestRule.mainClock.advanceTimeBy(MODAL_SETTLE_MS)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            composeTestRule.onNodeWithText(
                composeTestRule.activity.getString(expectedTitleRes),
            ).assertIsDisplayed()
            captureScreenRoboImage(
                file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
            )
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private companion object {
        const val DIALOG_FRAME_ADVANCES = 10
        const val MODAL_SETTLE_MS = 600L
    }
}
