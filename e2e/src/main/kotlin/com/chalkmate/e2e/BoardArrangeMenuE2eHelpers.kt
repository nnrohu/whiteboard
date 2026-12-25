package com.chalkmate.e2e

private const val ARRANGE_MENU_LABEL = "Arrange"

/**
 * Triggers a z-order or rotation action (`Bring to front`, `Send to back`, `Rotate left 15 degrees`,
 * `Rotate right 15 degrees`, `Rotate 90 degrees`, or `Reset rotation`), tapping the flat inline icon
 * on expanded tablets (`>= 600 dp`) or opening the compact `"Arrange"` menu on phones (`< 600 dp`, `LS7`).
 */
internal fun BoardE2eDriver.clickArrangeAction(label: String) = clickMenuOrDirectAction(ARRANGE_MENU_LABEL, label)
