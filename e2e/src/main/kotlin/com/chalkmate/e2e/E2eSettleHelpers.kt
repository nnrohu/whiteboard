package com.chalkmate.e2e

import android.graphics.Rect
import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2

private const val SETTLE_POLL_MS = 200L
private const val MAX_SETTLE_POLLS = 8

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
