package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.settings.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h960dp-port-xhdpi")
class SettingsScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `accessibility checks pass in light and dark themes with expected roles and targets`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val state = SettingsUiState(
            isLoaded = true,
            themeMode = ThemeMode.LIGHT,
            defaultPageBackground = PageBackground.RULED,
            stylusOnly = true,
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

        val res = composeTestRule.activity.resources
        assertMinTouchTarget(
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.settings_action_back)),
        )

        val radioLabels = listOf(
            R.string.settings_theme_system to false,
            R.string.settings_theme_light to true,
            R.string.settings_theme_dark to false,
            R.string.settings_background_plain to false,
            R.string.settings_background_ruled to true,
            R.string.settings_background_grid to false,
            R.string.settings_background_dots to false,
        )
        radioLabels.forEach { (labelRes, selected) ->
            val node = composeTestRule.onNode(hasText(res.getString(labelRes)))
            node.performScrollTo()
            node.assert(hasRole(Role.RadioButton))
            if (selected) node.assertIsSelected() else node.assertIsNotSelected()
            assertMinTouchTarget(node)
        }

        val stylusNode = composeTestRule.onNode(hasText(res.getString(R.string.settings_stylus_only_title)))
        stylusNode.performScrollTo()
        stylusNode.assert(hasRole(Role.Switch))
        stylusNode.assertIsOn()
        assertMinTouchTarget(stylusNode)

        composeTestRule.onNodeWithText(res.getString(R.string.settings_privacy_offline_note))
            .performScrollTo()
            .assertIsDisplayed()

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `clicking rows toggles switch and invokes callbacks`() {
        var backClicks = 0
        var selectedTheme: ThemeMode? = null
        var selectedBackground: PageBackground? = null
        var stylusChanged: Boolean? = null

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = SettingsUiState(
                        isLoaded = true,
                        themeMode = ThemeMode.SYSTEM,
                        defaultPageBackground = PageBackground.PLAIN,
                        stylusOnly = false,
                    ),
                    onThemeModeSelected = { selectedTheme = it },
                    onDefaultBackgroundSelected = { selectedBackground = it },
                    onStylusOnlyChanged = { stylusChanged = it },
                    onBackClick = { backClicks++ },
                )
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.settings_action_back)).performClick()
        assertEquals(1, backClicks)

        composeTestRule.onNodeWithText(res.getString(R.string.settings_theme_dark))
            .performScrollTo()
            .performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeTestRule.onNodeWithText(res.getString(R.string.settings_background_dots))
            .performScrollTo()
            .performClick()
        assertEquals(PageBackground.DOTS, selectedBackground)

        val stylusNode = composeTestRule.onNodeWithText(res.getString(R.string.settings_stylus_only_title))
        stylusNode.performScrollTo()
        stylusNode.assertIsOff()
        stylusNode.performClick()
        assertEquals(true, stylusChanged)
    }

    @Test
    fun `text meets 4_5 to 1 and icons meet 3 to 1 contrast in light and dark themes`() {
        var darkTheme by mutableStateOf(false)
        var capturedScheme: ColorScheme? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            val scheme = requireNotNull(capturedScheme)
            val theme = if (dark) "dark" else "light"
            assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 4.5, "onSurface/surface ($theme)")
            assertTrue(
                contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 4.5,
                "onSurfaceVariant/surface ($theme)",
            )
            assertTrue(
                contrastRatio(scheme.onSurfaceVariant, scheme.background) >= 4.5,
                "onSurfaceVariant/background ($theme)",
            )
            assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 3.0, "icon onSurface/surface ($theme)")
            assertTrue(
                contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 3.0,
                "icon onSurfaceVariant/surface ($theme)",
            )
        }
    }

    private fun assertMinTouchTarget(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }

    private fun hasRole(expected: Role): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, expected)

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }
}
