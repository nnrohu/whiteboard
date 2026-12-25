package com.chalkmate.e2e

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.textAsString
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

internal const val ACTION_PAGE_BACKGROUND = "Page background"
internal const val ACTION_SHARE_PDF = "Share PDF"
internal const val ACTION_SETTINGS = "Settings"
internal const val ACTION_BACK = "Back"
internal const val ACTION_EXPORT_SHARE = "Export & share PDF"
internal const val SETTINGS_TITLE = "Settings"
internal const val PAGES_SHEET_TITLE = "Pages"
internal const val PAPER_SUMMARY = "A4 landscape · light paper"
internal const val CHOOSER_TITLE = "Share notes PDF"
internal const val ANDROID_CHOOSER_PKG = "android"
internal const val BG_PLAIN = "Plain"
internal const val BG_RULED = "Ruled"
internal const val BG_GRID = "Grid"
internal const val THEME_DARK = "Dark"
internal const val UI_WAIT_MS = 5_000L
internal const val SHARE_WAIT_MS = 10_000L
private const val PROBE_MS = 400L
private const val MAX_SCROLL_ATTEMPTS = 6
private const val SCROLL_RATIO = 0.8f
private const val SCROLL_SWIPE_STEPS = 12
private const val SWIPE_INSET_FRACTION = 0.15f

internal fun BoardE2eDriver.selectPageBackground(label: String) {
    findActionScrollable(ACTION_PAGE_BACKGROUND).click()
    val option = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
    assertNotNull("Expected '$label' in background picker", option)
    option.click()
}

internal fun BoardE2eDriver.assertBackgroundState(expected: String) {
    val button = findActionScrollable(ACTION_PAGE_BACKGROUND)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val deadline = System.currentTimeMillis() + UI_WAIT_MS
        var matched = readBackgroundStateDescription() == expected
        while (!matched && System.currentTimeMillis() < deadline) {
            scope.device.waitForIdle()
            matched = readBackgroundStateDescription() == expected
        }
        assertTrue(
            "Expected '$ACTION_PAGE_BACKGROUND' stateDescription='$expected', " +
                "got '${readBackgroundStateDescription()}'",
            matched,
        )
    } else {
        // API 24-29 lack AccessibilityNodeInfo.stateDescription; verify via the picker's checked radio row.
        button.click()
        val selected = scope.device.wait(
            Until.findObject(By.checked(true).hasDescendant(By.text(expected))),
            UI_WAIT_MS,
        ) ?: scope.device.wait(
            Until.findObject(By.text(expected)),
            UI_WAIT_MS,
        )?.takeIf { it.isChecked || it.isSelected || it.parent?.isChecked == true }
        assertNotNull("Expected '$expected' checked in background picker (API ${Build.VERSION.SDK_INT})", selected)
        scope.device.pressBack()
    }
}

internal fun BoardE2eDriver.readBackgroundStateDescription(): String? {
    val node = scope.uiAutomation.rootInActiveWindow?.let { findNodeByContentDescription(it, ACTION_PAGE_BACKGROUND) }
    return if (node != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        node.stateDescription?.toString()
    } else {
        null
    }
}

private fun findNodeByContentDescription(node: AccessibilityNodeInfo?, target: String): AccessibilityNodeInfo? {
    var result: AccessibilityNodeInfo? = null
    if (node != null) {
        if (node.contentDescription?.toString() == target && node.isClickable) {
            result = node
        } else {
            for (index in 0 until node.childCount) {
                result = findNodeByContentDescription(node.getChild(index), target)
                if (result != null) break
            }
        }
    }
    return result
}

internal fun BoardE2eDriver.clickPageCounter(pageNumber: Int, pageCount: Int) {
    val counterText = "Page $pageNumber of $pageCount"
    val node = scope.onElementOrNull(timeoutMs = PROBE_MS) { textAsString() == counterText }
        ?: findScrollableMatch { scope.onElementOrNull(timeoutMs = PROBE_MS) { textAsString() == counterText } }
    assertNotNull("Expected clickable '$counterText'", node)
    node!!.click()
}

internal fun BoardE2eDriver.selectSettingsOption(label: String) {
    val node = scrollDownToText(label)
    assertNotNull("Expected Settings option '$label'", node)
    node!!.click()
    assertSettingsOptionSelected(label)
}

internal fun BoardE2eDriver.assertSettingsOptionSelected(label: String) {
    val node = scrollDownToText(label)
    assertNotNull("Expected Settings option '$label'", node)
    val selected = scope.device.wait(
        Until.findObject(By.checked(true).hasDescendant(By.text(label))),
        UI_WAIT_MS,
    ) != null || node!!.isChecked || node.isSelected || node.parent?.isChecked == true
    assertTrue("Expected Settings option '$label' to be selected", selected)
}

internal fun BoardE2eDriver.scrollDownToText(label: String): UiObject2? {
    var found = scope.device.findObject(By.text(label))
    if (found == null) {
        val containers = scope.device.findObjects(By.scrollable(true))
        for (container in containers) {
            val b = try {
                container.visibleBounds
            } catch (_: StaleObjectException) {
                null
            }
            if (b != null) {
                found = scrollAndProbe(container, b, Direction.DOWN) { scope.device.findObject(By.text(label)) }
                    ?: scrollAndProbe(container, b, Direction.UP) { scope.device.findObject(By.text(label)) }
            }
            if (found != null) break
        }
    }
    return found ?: scope.device.wait(Until.findObject(By.text(label)), PROBE_MS)
}

internal fun BoardE2eDriver.findActionScrollable(label: String): UiObject2 =
    requireNotNull(findActionScrollableOrNull(label)) { "Expected enabled action '$label'" }

internal fun BoardE2eDriver.findScrollableMatch(find: () -> UiObject2?): UiObject2? {
    var match: UiObject2? = null
    val containers = scope.device.findObjects(By.scrollable(true))
    for (container in containers) {
        val b = try {
            container.visibleBounds
        } catch (_: StaleObjectException) {
            null
        }
        if (b != null) {
            val dirs = if (b.height() > b.width()) {
                listOf(Direction.DOWN, Direction.UP)
            } else {
                listOf(Direction.RIGHT, Direction.LEFT)
            }
            match = dirs.firstNotNullOfOrNull { dir -> scrollAndProbe(container, b, dir, find) }
        }
        if (match != null) break
    }
    return match ?: find()
}

private fun BoardE2eDriver.scrollAndProbe(
    container: UiObject2,
    b: android.graphics.Rect,
    direction: Direction,
    find: () -> UiObject2?,
): UiObject2? {
    var match = find()
    var attempts = 0
    while (match == null && attempts < MAX_SCROLL_ATTEMPTS) {
        val scrolled = try {
            container.scroll(direction, SCROLL_RATIO)
        } catch (_: StaleObjectException) {
            false
        }
        if (!scrolled) {
            // UiObject2.scroll can return false on Compose horizontalScroll on some devices even when content remains.
            val dx = (b.width() * SWIPE_INSET_FRACTION).toInt()
            val dy = (b.height() * SWIPE_INSET_FRACTION).toInt()
            when (direction) {
                Direction.RIGHT ->
                    scope.device.swipe(b.right - dx, b.centerY(), b.left + dx, b.centerY(), SCROLL_SWIPE_STEPS)

                Direction.LEFT ->
                    scope.device.swipe(b.left + dx, b.centerY(), b.right - dx, b.centerY(), SCROLL_SWIPE_STEPS)

                Direction.DOWN ->
                    scope.device.swipe(b.centerX(), b.bottom - dy, b.centerX(), b.top + dy, SCROLL_SWIPE_STEPS)

                Direction.UP ->
                    scope.device.swipe(b.centerX(), b.top + dy, b.centerX(), b.bottom - dy, SCROLL_SWIPE_STEPS)
            }
        }
        scope.device.waitForIdle()
        match = find()
        attempts++
    }
    return match
}
