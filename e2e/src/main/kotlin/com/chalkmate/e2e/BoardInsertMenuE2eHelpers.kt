package com.chalkmate.e2e

import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull

private const val INSERT_PROBE_MS = 200L
private const val INSERT_FAST_PROBE_MS = 150L
private const val INSERT_MENU_LABEL = "Insert"
private const val TEXT_TOOL_LABEL = "Text"

internal fun BoardE2eDriver.findActionVisibleOrNull(label: String): UiObject2? =
    scope.onElementOrNull(timeoutMs = INSERT_FAST_PROBE_MS, block = actionMatcher(label))

internal fun BoardE2eDriver.findActionScrollableOrNull(label: String): UiObject2? {
    val matcher = actionMatcher(label)
    return scope.onElementOrNull(timeoutMs = INSERT_PROBE_MS, block = matcher)
        ?: findScrollableMatch { scope.onElementOrNull(timeoutMs = INSERT_PROBE_MS, block = matcher) }
}

private fun actionMatcher(label: String): AccessibilityNodeInfo.() -> Boolean = {
    isClickable && isEnabled && (
        contentDescription?.toString() == label ||
            (0 until childCount).any { index -> getChild(index)?.contentDescription?.toString() == label }
        )
}

internal fun BoardE2eDriver.clickMenuOrDirectAction(menuLabel: String, actionLabel: String) {
    // Fast non-scrolling probe avoids ~45s wasted container scrolls on compact phones (`S17-00`).
    val menuVisible = findActionVisibleOrNull(menuLabel)
    if (menuVisible != null) {
        clickMenuItem(menuVisible, menuLabel, actionLabel)
        return
    }
    val directVisible = findActionVisibleOrNull(actionLabel)
    if (directVisible != null) {
        clickWithStaleRetry(directVisible) {
            scope.device.waitForIdle()
            scope.device.findObject(By.desc(actionLabel).enabled(true)) ?: findActionVisibleOrNull(actionLabel)
        }
        return
    }
    val menuScrolled = findActionScrollableOrNull(menuLabel)
    if (menuScrolled != null) {
        clickMenuItem(menuScrolled, menuLabel, actionLabel)
    } else {
        clickWithStaleRetry(findActionScrollable(actionLabel)) { findActionScrollable(actionLabel) }
    }
}

private fun BoardE2eDriver.clickMenuItem(menuButton: UiObject2, menuLabel: String, actionLabel: String) {
    clickWithStaleRetry(menuButton) { findActionScrollable(menuLabel) }
    val item = scope.device.wait(Until.findObject(By.text(actionLabel)), UI_WAIT_MS)
    assertNotNull("Expected '$actionLabel' inside compact '$menuLabel' menu", item)
    clickWithStaleRetry(item!!) { scope.device.wait(Until.findObject(By.text(actionLabel)), UI_WAIT_MS) }
}

private const val STALE_CLICK_RETRIES = 3

private fun BoardE2eDriver.clickWithStaleRetry(target: UiObject2, refind: () -> UiObject2?) {
    var current: UiObject2? = target
    var lastError: StaleObjectException? = null
    repeat(STALE_CLICK_RETRIES) {
        val node = current ?: refind()
        assertNotNull("Target became stale and could not be re-found", node)
        try {
            node!!.click()
            return
        } catch (exc: StaleObjectException) {
            lastError = exc
            scope.device.waitForIdle()
            current = null
        }
    }
    throw lastError ?: AssertionError("Target stayed stale after $STALE_CLICK_RETRIES attempts")
}

/**
 * Opens an insert action (`Shapes`, `Text`, `Equation`, or `Insert image`), using the compact
 * `"Insert"` dropdown menu on widths `< 600 dp` and the flat toolbar icon on expanded tablets (`TB2`).
 */
internal fun BoardE2eDriver.clickInsertAction(label: String) = clickMenuOrDirectAction(INSERT_MENU_LABEL, label)

/**
 * Activates `Text` on both expanded tablets (inline radio button) and compact phones (`"Insert"` menu).
 */
internal fun BoardE2eDriver.selectTextToolAdaptive() {
    val insertBtn = findActionVisibleOrNull(INSERT_MENU_LABEL) ?: findActionScrollableOrNull(INSERT_MENU_LABEL)
    if (insertBtn != null) {
        clickMenuItem(insertBtn, INSERT_MENU_LABEL, TEXT_TOOL_LABEL)
    } else {
        selectTool(TEXT_TOOL_LABEL)
    }
}
