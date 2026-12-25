package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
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
class SettingsStorageUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `clear cache button respects size, meets 48dp, announces politely, and shows version`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var clearClicks = 0
        var state by mutableStateOf(SettingsUiState(isLoaded = true, previewCacheBytes = 131_072L))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    uiState = state,
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                    onClearPreviewCache = {
                        clearClicks++
                        state = state.copy(previewCacheBytes = 0L, previewCacheStatus = PreviewCacheStatus.CLEARED)
                    },
                    appVersionLabel = "0.8.0 (7)",
                )
            }
        }

        val sizeKb = res.getString(R.string.settings_storage_size_kb, 128.0)
        composeTestRule.onNodeWithText(sizeKb).performScrollTo().assertIsDisplayed()

        val clearBtn = composeTestRule.onNodeWithText(res.getString(R.string.settings_storage_clear_cache))
            .performScrollTo()
            .assertIsEnabled()
        val bounds = clearBtn.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        clearBtn.performClick()
        assertEquals(1, clearClicks)

        composeTestRule.onNodeWithText(res.getString(R.string.settings_storage_size_bytes, 0L))
            .performScrollTo()
            .assertIsDisplayed()
        clearBtn.assertIsNotEnabled()

        composeTestRule.onNodeWithText(res.getString(R.string.settings_storage_cache_cleared))
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        composeTestRule.onNodeWithText(res.getString(R.string.settings_version_label, "0.8.0 (7)"))
            .performScrollTo()
            .assertIsDisplayed()

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `formats MB cache sizes cleanly and hides version label when blank`() {
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = SettingsUiState(isLoaded = true, previewCacheBytes = 2_621_440L),
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                    appVersionLabel = "",
                )
            }
        }
        composeTestRule.onNodeWithText(res.getString(R.string.settings_storage_size_mb, 2.5))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.settings_version_label, "")).assertDoesNotExist()
    }
}
