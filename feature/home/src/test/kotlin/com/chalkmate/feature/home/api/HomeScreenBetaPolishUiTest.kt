package com.chalkmate.feature.home.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.testing.api.BetaPolishFixtures
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.internal.LocalThumbnailDecodeDispatcher
import kotlinx.coroutines.Dispatchers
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
class HomeScreenBetaPolishUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `duplicate menu, custom action, and thumbnails pass 48dp and a11y checks`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val firstId = HomeScreenTestFixtures.sampleItems.first().id
        val state = HomeScreenTestFixtures.populatedState().copy(
            thumbnailsByBoardId = mapOf(firstId to BetaPolishFixtures.sampleThumbnailPngBytes()),
        )
        val duplicatedIds = mutableListOf<BoardId>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    HomeScreen(uiState = state, onDuplicateBoardClick = { duplicatedIds += it })
                }
            }
        }

        val res = composeTestRule.activity.resources
        val moreButtons = composeTestRule.onAllNodesWithContentDescription(
            res.getString(R.string.home_action_more_options),
        )
        moreButtons[0].performClick()
        val duplicateItem = composeTestRule.onNodeWithText(res.getString(R.string.home_action_duplicate))
        assertTrue(
            (duplicateItem.getBoundsInRoot().bottom - duplicateItem.getBoundsInRoot().top).value >= MIN_TARGET_DP,
        )
        duplicateItem.performClick()
        assertEquals(listOf(firstId), duplicatedIds)

        val firstTitle = HomeScreenTestFixtures.sampleItems.first().title
        val customActions = composeTestRule.onNodeWithText(firstTitle, useUnmergedTree = false)
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertTrue(customActions.first { it.label == res.getString(R.string.home_action_duplicate) }.action())
        assertEquals(listOf(firstId, firstId), duplicatedIds)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `templates trigger, sheet options, and empty state trigger pass 48dp and a11y checks`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(HomeScreenTestFixtures.populatedState())
        var openTemplatesClicks = 0
        val selectedTemplates = mutableListOf<BoardTemplate>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalThumbnailDecodeDispatcher provides Dispatchers.Unconfined) {
                ChalkmateTheme(darkTheme = darkTheme) {
                    HomeScreen(
                        uiState = state,
                        onOpenTemplatesClick = { openTemplatesClicks++ },
                        onTemplateSelected = { selectedTemplates += it },
                    )
                }
            }
        }

        val res = composeTestRule.activity.resources
        val templatesBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.home_action_templates))
        assertMinTouchTarget(templatesBtn.getBoundsInRoot())
        templatesBtn.performClick()
        assertEquals(1, openTemplatesClicks)

        state = state.copy(templatesSheetVisible = true)
        composeTestRule.waitForIdle()
        val ruledNode = composeTestRule.onNodeWithText(res.getString(R.string.home_template_ruled_title))
        ruledNode.assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.home_template_blank_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.home_template_grid_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.home_template_dots_title)).assertIsDisplayed()
        ruledNode.performClick()
        assertEquals(listOf(BoardTemplate.RULED_LESSON), selectedTemplates)

        state = HomeScreenTestFixtures.emptyState()
        composeTestRule.waitForIdle()
        val emptyTemplates = composeTestRule.onNodeWithText(res.getString(R.string.home_action_templates))
        assertMinTouchTarget(emptyTemplates.getBoundsInRoot())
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
