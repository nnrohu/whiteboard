package com.chalkmate.e2e

import android.graphics.Rect
import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

private const val SETTLE_POLL_MS = 200L
private const val MAX_SETTLE_POLLS = 8
private const val VERTICAL_SCROLL_RATIO = 0.8f
private const val VERTICAL_MAX_SCROLL_ATTEMPTS = 6
private const val VERTICAL_PROBE_MS = 400L

/**
 * Finds text containing [substring] inside a vertically scrollable screen regardless of viewport
 * aspect ratio (tablets in landscape have `width > height` even for `verticalScroll` containers).
 */
internal fun BoardE2eDriver.scrollDownToTextContaining(substring: String): UiObject2? {
    val selector = By.textContains(substring)
    var found = scope.device.wait(Until.findObject(selector), UI_WAIT_MS)
    if (found == null) {
        for (container in scope.device.findObjects(By.scrollable(true))) {
            found = scrollVerticallyUntilFound(container, Direction.DOWN) { scope.device.findObject(selector) }
                ?: scrollVerticallyUntilFound(container, Direction.UP) { scope.device.findObject(selector) }
            if (found != null) break
        }
    }
    return found ?: scope.device.wait(Until.findObject(selector), VERTICAL_PROBE_MS)
}

private fun BoardE2eDriver.scrollVerticallyUntilFound(
    container: UiObject2,
    direction: Direction,
    find: () -> UiObject2?,
): UiObject2? {
    var match = find()
    var attempts = 0
    while (match == null && attempts < VERTICAL_MAX_SCROLL_ATTEMPTS) {
        val scrolled = try {
            container.scroll(direction, VERTICAL_SCROLL_RATIO)
        } catch (_: StaleObjectException) {
            false
        }
        if (!scrolled) break
        scope.device.waitForIdle()
        match = find()
        attempts++
    }
    return match
}

/**
 * Scrolls to [label], waits for its bounds to stop shifting (so Compose `verticalScroll` fling
 * momentum cannot swallow the tap on older API levels), and clicks the clickable button node.
 */
internal fun BoardE2eDriver.clickTextWhenSettled(label: String): UiObject2 {
    requireNotNull(scrollDownToText(label)) { "Expected '$label'" }
    var previousBounds: Rect? = null
    var target: UiObject2? = null
    var settled = false
    var attempt = 0
    while (!settled && attempt < MAX_SETTLE_POLLS) {
        val current = scope.device.findObject(By.text(label))
        val bounds = current?.let { node ->
            try {
                node.visibleBounds
            } catch (_: StaleObjectException) {
                null
            }
        }
        if (bounds != null && bounds == previousBounds) {
            target = current
            settled = true
        } else {
            previousBounds = bounds
            SystemClock.sleep(SETTLE_POLL_MS)
        }
        attempt++
    }
    val finalNode = target ?: requireNotNull(scrollDownToText(label)) { "Expected '$label' after scroll settled" }
    val clickable = try {
        finalNode.parent?.takeIf { it.isClickable } ?: finalNode
    } catch (_: StaleObjectException) {
        requireNotNull(scope.device.findObject(By.text(label))) { "Expected '$label' to remain visible" }
    }
    clickable.click()
    return clickable
}
