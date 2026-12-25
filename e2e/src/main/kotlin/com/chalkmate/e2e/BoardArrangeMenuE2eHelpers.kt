package com.chalkmate.e2e

import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull

private const val ARRANGE_MENU_LABEL = "Arrange"

/**
 * Triggers a z-order or rotation action (`Bring to front`, `Send to back`, `Rotate left 15 degrees`,
 * `Rotate right 15 degrees`, `Rotate 90 degrees`, or `Reset rotation`), tapping the flat inline icon
 * on expanded tablets (`>= 600 dp`) or opening the compact `"Arrange"` menu on phones (`< 600 dp`, `LS7`).
 */
internal fun BoardE2eDriver.clickArrangeAction(label: String) {
    val clickedDirect = try {
        val direct = findActionScrollableOrNull(label)
        if (direct != null) {
            direct.click()
            true
        } else {
            false
        }
    } catch (_: StaleObjectException) {
        val retry = findActionScrollableOrNull(label)
        if (retry != null) {
            retry.click()
            true
        } else {
            false
        }
    }
    if (clickedDirect) return
    findActionScrollable(ARRANGE_MENU_LABEL).click()
    val menuItem = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
    assertNotNull("Expected '$label' inside compact '$ARRANGE_MENU_LABEL' menu", menuItem)
    try {
        menuItem!!.click()
    } catch (_: StaleObjectException) {
        val retried = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
        assertNotNull("Expected '$label' inside compact '$ARRANGE_MENU_LABEL' menu on retry", retried)
        retried!!.click()
    }
}
