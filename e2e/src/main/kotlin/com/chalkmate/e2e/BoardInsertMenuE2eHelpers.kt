package com.chalkmate.e2e

import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull

private const val INSERT_PROBE_MS = 400L
private const val INSERT_MENU_LABEL = "Insert"
private const val TEXT_TOOL_LABEL = "Text"

internal fun BoardE2eDriver.findActionScrollableOrNull(label: String): UiObject2? {
    val matcher: AccessibilityNodeInfo.() -> Boolean = {
        isClickable && isEnabled && (
            contentDescription?.toString() == label ||
                (0 until childCount).any { index -> getChild(index)?.contentDescription?.toString() == label }
            )
    }
    return scope.onElementOrNull(timeoutMs = INSERT_PROBE_MS, block = matcher)
        ?: findScrollableMatch { scope.onElementOrNull(timeoutMs = INSERT_PROBE_MS, block = matcher) }
}

/**
 * Opens an insert action (`Shapes`, `Text`, `Equation`, or `Insert image`), using the compact
 * `"Insert"` dropdown menu on widths `< 600 dp` and the flat toolbar icon on expanded tablets (`TB2`).
 */
internal fun BoardE2eDriver.clickInsertAction(label: String) {
    val direct = findActionScrollableOrNull(label)
    if (direct != null) {
        direct.click()
        return
    }
    findActionScrollable(INSERT_MENU_LABEL).click()
    val menuItem = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
    assertNotNull("Expected '$label' inside compact '$INSERT_MENU_LABEL' menu", menuItem)
    menuItem!!.click()
}

/**
 * Activates `Text` on both expanded tablets (inline radio button) and compact phones (`"Insert"` menu).
 */
internal fun BoardE2eDriver.selectTextToolAdaptive() {
    val insertBtn = findActionScrollableOrNull(INSERT_MENU_LABEL)
    if (insertBtn != null) {
        insertBtn.click()
        val menuItem = scope.device.wait(Until.findObject(By.text(TEXT_TOOL_LABEL)), UI_WAIT_MS)
        assertNotNull("Expected '$TEXT_TOOL_LABEL' inside compact '$INSERT_MENU_LABEL' menu", menuItem)
        menuItem!!.click()
    } else {
        selectTool(TEXT_TOOL_LABEL)
    }
}
