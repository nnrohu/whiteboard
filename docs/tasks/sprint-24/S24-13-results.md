# S24-13: Manual TalkBack, Set Square, Lasso Flip, Formula Library, Diagrams & `v0.16.0` walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini generation spends tiny quota on the Lightsail gateway; Play Console upload requires the publisher account owner; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.16.0` (`versionCode = 15`)
- **Date:** _(fill in)_

## Sprint 4–23 carry-overs (`S4-18`–`S23-09`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-23/S23-09-results.md](../sprint-23/S23-09-results.md)

## Version & Set Square (`S24-04`–`S24-06`)

- [ ] Install signed `chalkmate-v0.16.0.apk` cleanly (or update over `v0.15.0`) -> open `Settings` -> verify `"About and privacy"` displays **`Version 0.16.0 (15)`** in light and dark themes
- [ ] Turn on Airplane mode (strictly offline) -> open **`Shapes`** -> **`Geometry Box`** -> **`Set Square`**
- [ ] Switch between **`45°`** (`45°–45°–90°`) and **`30°–60°`** (`30°–60°–90°`) presets; drag body and corner knob (verify canonical snap when `Snap 5°` is on and live `b = cm · h = cm · °` readout updates smoothly)
- [ ] Tap **`Stamp triangle`** -> verify 3 crisp edges + 3 angle labels appear and **1 Undo** removes all 6 items cleanly

## Lasso Flip (`S24-07`)

- [ ] Draw a diagonal stroke -> select with `Lasso` -> tap **`Flip H` / `Flip horizontally`** and **`Flip V` / `Flip vertically`** (wide bar on tablets, `Arrange` menu on phones) -> verify stroke mirrors and **Undo** restores exact original points
- [ ] Select a lone `Shape`, `Text`, `Equation`, or `Image` -> verify `Flip` is disabled and TalkBack announces `"Select a stroke or multiple elements to flip"`
- [ ] Select a stroke + shape together -> verify `Flip H` reflects positions across the union center while keeping glyphs upright, and **1 Undo** restores both

## Offline Formula Reference Library (`S24-08`–`S24-09`)

- [ ] Open `Insert -> Equation` -> tap **`Formulas`**
- [ ] Filter by **`Mathematics`**, **`Physics`**, and **`Chemistry`** chips; search `"Ohm"` or `"Quadratic"` and verify instant offline serif previews
- [ ] Tap **`Solve with SymPy`** on **`Quadratic formula`** -> verify `Equation` dialog pre-fills `a*x^2 + b*x + c = 0` with **zero auto-send**
- [ ] Re-open **`Formulas`** -> tap **`Insert formula`** -> verify equation element appears on the board and **1 Undo** removes it

## Expanded Classroom Diagrams (`S24-10`–`S24-11`)

- [ ] Open `Shapes` -> confirm quick favorites (`Coordinate axes`, `Number line`, `3×3 Table`) still insert in one tap
- [ ] Tap **`More diagrams…`** -> filter by **`Math`**, **`Organizers`**, and **`Science`** chips -> insert **`Bohr atom starter`** (`8` items) and **`Simple circuit frame`** -> verify **1 Undo** removes each diagram atomically

## TalkBack & Physical Device Checks

- [ ] With TalkBack enabled, verify `Set Square`, `45°`, `30°–60°`, `Stamp triangle`, `Flip horizontally` / `Flip vertically` (enabled & disabled states), `Formulas`, formula search/chips/`Insert formula`/`Solve with SymPy`, `More diagrams…`, and diagram category chips announce cleanly

## Notes / defects found

_(record physical device notes, TalkBack phrasing, and linked issues here)_
