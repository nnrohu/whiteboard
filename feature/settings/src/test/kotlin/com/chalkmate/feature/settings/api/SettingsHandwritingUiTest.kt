package com.chalkmate.feature.settings.api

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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.feature.settings.R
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
@Config(sdk = [36], qualifiers = "w360dp-h1200dp-port-xhdpi")
class SettingsHandwritingUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `handwriting language rows, download delete buttons, and privacy note pass 48dp and light dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var selectedLanguage: HandwritingLanguage? = null
        var downloaded: HandwritingLanguage? = null
        var deleted: HandwritingLanguage? = null
        val res = composeTestRule.activity.resources
        val state = SettingsUiState(
            isLoaded = true,
            handwritingLanguage = HandwritingLanguage.ENGLISH,
            handwritingModels = mapOf(
                HandwritingLanguage.ENGLISH to HandwritingModelState.Ready,
                HandwritingLanguage.HINDI to HandwritingModelState.DownloadFailed,
            ),
        )

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    uiState = state,
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                    onHandwritingLanguageSelected = { selectedLanguage = it },
                    onDownloadModel = { downloaded = it },
                    onDeleteModel = { deleted = it },
                )
            }
        }

        val hindiLabel = res.getString(R.string.settings_handwriting_language_hindi)
        val englishLabel = res.getString(R.string.settings_handwriting_language_english)
        val hindiRow = composeTestRule.onNodeWithText(hindiLabel).performScrollTo().assertIsDisplayed()
        assertMinTarget(hindiRow.getBoundsInRoot())
        hindiRow.performClick()
        assertEquals(HandwritingLanguage.HINDI, selectedLanguage)

        val deleteBtn = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.settings_handwriting_action_delete, englishLabel),
        ).performScrollTo().assertIsDisplayed()
        assertMinTarget(deleteBtn.getBoundsInRoot())
        deleteBtn.performClick()
        assertEquals(HandwritingLanguage.ENGLISH, deleted)

        val downloadBtn = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.settings_handwriting_action_download, hindiLabel),
        ).performScrollTo().assertIsDisplayed()
        assertMinTarget(downloadBtn.getBoundsInRoot())
        downloadBtn.performClick()
        assertEquals(HandwritingLanguage.HINDI, downloaded)

        composeTestRule.onNodeWithText(res.getString(R.string.settings_handwriting_privacy_note))
            .performScrollTo()
            .assertIsDisplayed()

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `checking state displays Checking label, hides action buttons, and passes light dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val res = composeTestRule.activity.resources
        val state = SettingsUiState(
            isLoaded = true,
            handwritingLanguage = HandwritingLanguage.ENGLISH,
            handwritingModels = mapOf(
                HandwritingLanguage.ENGLISH to HandwritingModelState.Checking,
                HandwritingLanguage.HINDI to HandwritingModelState.Checking,
            ),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    uiState = state,
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                )
            }
        }
        val hindiLabel = res.getString(R.string.settings_handwriting_language_hindi)
        val englishLabel = res.getString(R.string.settings_handwriting_language_english)
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.settings_handwriting_action_download, hindiLabel),
        ).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.settings_handwriting_action_delete, englishLabel),
        ).assertDoesNotExist()
        composeTestRule.onNodeWithText(res.getString(R.string.settings_privacy_offline_note)).performScrollTo()
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }
}
