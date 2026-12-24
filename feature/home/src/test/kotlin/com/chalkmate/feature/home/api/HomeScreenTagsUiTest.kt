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
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
import com.chalkmate.feature.home.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class HomeScreenTagsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `tag filter strip, card overflow chip, and manage tags dialog pass 48dp and light dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var selectedFilter: String? = "init"
        var openedManageFor: BoardId? = null
        var addedDraft = false
        var saved = false
        var state by mutableStateOf(sampleTaggedState())
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(
                    uiState = state,
                    onTagFilterSelected = { selectedFilter = it },
                    onOpenManageTags = { openedManageFor = it },
                    onAddDraftTagInDialog = { addedDraft = true },
                    onSaveManageTags = { saved = true },
                )
            }
        }

        composeTestRule.onNodeWithText("+2").assertIsDisplayed()
        val allChip = composeTestRule.onNodeWithText(res.getString(R.string.home_tag_filter_all)).assertIsDisplayed()
        assertMinTarget(allChip.getBoundsInRoot())
        allChip.performClick()
        assertEquals(null, selectedFilter)

        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        composeTestRule.onAllNodesWithContentDescription(res.getString(R.string.home_action_more_options))[0]
            .performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.home_action_manage_tags)).performClick()
        assertEquals(BoardId("b_tag1"), openedManageFor)

        try {
            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.runOnUiThread {
                state = state.copy(manageTagsDialog = sampleManageTagsDialog())
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            }
            settleDialogFrames()
            val addBtn =
                composeTestRule.onNodeWithContentDescription(res.getString(R.string.home_manage_tags_add_action))
            assertMinTarget(addBtn.getBoundsInRoot())
            addBtn.performClick()
            assertTrue(addedDraft)
            val saveBtn = composeTestRule.onNodeWithText(res.getString(R.string.home_action_save))
            assertMinTarget(saveBtn.getBoundsInRoot())
            saveBtn.performClick()
            assertTrue(saved)

            listOf(false, true).forEach { dark ->
                composeTestRule.runOnUiThread {
                    darkTheme = dark
                    androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                }
                settleDialogFrames()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun settleDialogFrames() {
        repeat(DIALOG_FRAME_ADVANCES) {
            composeTestRule.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        composeTestRule.mainClock.advanceTimeBy(DIALOG_SETTLE_MS)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private companion object {
        const val DIALOG_FRAME_ADVANCES = 10
        const val DIALOG_SETTLE_MS = 600L
    }

    private fun sampleTaggedState() = HomeUiState(
        items = listOf(
            HomeBoardItem(
                id = BoardId("b_tag1"),
                title = "Fractions",
                pageCount = 3,
                editedToday = true,
                editedWhen = "10:00",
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
        ),
        isLoaded = true,
        availableTags = listOf("Grade 8", "Math", "Revision", "Science", "Term 1"),
    )

    private fun sampleManageTagsDialog() = ManageTagsDialogState(
        boardId = BoardId("b_tag1"),
        boardTitle = "Fractions",
        selectedTags = linkedSetOf("Math", "Grade 8"),
        availableTags = listOf("Grade 8", "Math", "Science"),
        draftTag = "Quiz",
    )

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }
}
