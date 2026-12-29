# S23-09: Manual TalkBack, Geometry Box Live Readouts, Math Solver v2 & `v0.15.0` walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini generation spends tiny quota on the Lightsail gateway; Play Console upload requires the publisher account owner; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.15.0` (`versionCode = 14`)
- **Date:** _(fill in)_

## Sprint 4–22 carry-overs (`S4-18`–`S22-08`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-22/S22-08-results.md](../sprint-22/S22-08-results.md)

## Version & Interactive Geometry Toolbox (offline, `S23-01`–`S23-04`)

- [ ] Install signed `chalkmate-v0.15.0.apk` cleanly (or update over `v0.14.0`) -> open `Settings` -> verify `"About and privacy"` displays **`Version 0.15.0 (14)`** in light and dark themes
- [ ] Turn on Airplane mode (strictly offline) -> open **`Shapes`** (or compact `"Insert"` menu on a phone) -> tap **`Geometry Box`**
- [ ] On **Ruler**: drag body, rotate end knob (verify gentle snap near `0°/15°/45°/90°` when `Snap 5°` is on), verify live `L = cm · °` readout updates smoothly, tap **`Draw edge`** -> verify 1 line appears and **1 Undo** removes it
- [ ] On **Protractor `180°`** and **Perigon `360°`**: drag pivot onto a vertex, drag angle arm, verify live `θ = ° · rad · r = cm` readout, tap **`Stamp angle`** -> verify 2 rays + arc + degree text appear and **1 Undo** removes all 4 items
- [ ] On **Compass**: drag needle pivot and pencil arm, verify live `r = cm · d = cm · C = cm` readout (`360°`) and `r = cm · θ = ° · s = cm` (for `90°`/`180°` partial arcs), tap **`Draw circle`** / **`Draw arc`** -> verify **1 Undo** removes it
- [ ] Zoom in (`200%`) and pan while each tool is open -> confirm tool ticks and live readouts scale 1:1 with the page; tap **`Close`** (scroll tray horizontally on phones if needed)

## Math Solver v2 & Autopilot Handoff (`S23-05`–`S23-06`)

- [ ] Open `Insert -> Equation`, enter `x^2 - 5*x + 6`, select **`Factor`**, tap **`Solve with SymPy`** -> confirm **`Result: (x - 3)*(x - 2)`**
- [ ] Tap **`Use as input`** -> confirm field updates to `(x - 3)*(x - 2)` and stale result clears; select **`Expand`**, tap **`Solve with SymPy`** -> confirm **`Result: x**2 - 5*x + 6`**
- [ ] Tap **`Ask Autopilot to explain`** -> confirm `Autopilot` opens with a pre-filled explanation prompt and **does not auto-send**

## TalkBack & Physical Device Checks

- [ ] With TalkBack enabled, verify Geometry Box chips (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, `Snap 5°`, `90°`/`180°`/`360°`), primary commit button, `Close`, `Factor`, `Expand`, `Use as input`, and `Ask Autopilot to explain` announce cleanly
- [ ] Re-verify `MainActivityUiConfigurationTest` on an Android 16 OEM device (e.g., `vivo I2404`) over USB

## Notes / defects found

_(record physical device notes, TalkBack phrasing, and linked issues here)_
