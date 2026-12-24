package com.chalkmate.feature.home.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.feature.home.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MIN_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class HomeScreenPowerToolsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `import backup, search clear, sort menu, and empty search meet 48dp and a11y checks`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(HomeScreenTestFixtures.populatedState().copy(searchQuery = "algebra"))
        var importClicks = 0
        var clearClicks = 0
        val selectedSorts = mutableListOf<BoardSortOrder>()

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(
                    uiState = state,
                    onImportBackupClick = { importClicks++ },
                    onClearSearch = { clearClicks++ },
                    onSortOrderSelected = { selectedSorts += it },
                )
            }
        }

        val res = composeTestRule.activity.resources
        val importButton = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.home_action_import_backup),
        )
        assertMinTouchTarget(importButton.getBoundsInRoot())
        importButton.performClick()
        assertEquals(1, importClicks)

        val clearButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.home_search_clear))
        assertMinTouchTarget(clearButton.getBoundsInRoot())
        clearButton.performClick()
        assertEquals(1, clearClicks)

        val sortDesc = res.getString(
            R.string.home_sort_button_description,
            res.getString(R.string.home_sort_recently_edited),
        )
        val sortButton = composeTestRule.onNodeWithContentDescription(sortDesc)
        assertMinTouchTarget(sortButton.getBoundsInRoot())
        sortButton.performClick()
        val mostPages = composeTestRule.onNodeWithText(res.getString(R.string.home_sort_most_pages))
        assertTrue((mostPages.getBoundsInRoot().bottom - mostPages.getBoundsInRoot().top).value >= MIN_TARGET_DP)
        mostPages.performClick()
        assertEquals(listOf(BoardSortOrder.MOST_PAGES), selectedSorts)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }

        state = HomeScreenTestFixtures.populatedState().copy(searchQuery = "missing")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.home_search_empty_title, "missing")).assertIsDisplayed()
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun assertMinTouchTarget(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.right - bounds.left).value >= MIN_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TARGET_DP)
    }
}
