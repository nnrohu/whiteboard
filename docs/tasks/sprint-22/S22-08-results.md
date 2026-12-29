# S22-08: Manual TalkBack, Live SymPy Solver, Offline Classroom Tools & `v0.14.0` walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini generation spends tiny quota on the Lightsail gateway; Play Console upload requires the publisher account owner; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.14.0` (`versionCode = 13`)
- **Date:** _(fill in)_

## Sprint 4–21 carry-overs (`S4-18`–`S21-07`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-20/S20-09-results.md](../sprint-20/S20-09-results.md)
- [docs/tasks/sprint-21/S21-07-results.md](../sprint-21/S21-07-results.md) (built-in beta gateway default, `Test connection`, persistent `Clear` opt-out, Lightsail backup restore drill)

## Version & live SymPy Math Solver (`ADR 0020`, `S22-02`–`S22-04`)

- [ ] Install signed `chalkmate-v0.14.0.apk` cleanly (or update over `v0.13.0`) -> open `Settings` -> verify `"About and privacy"` displays **`Version 0.14.0 (13)`** in light and dark themes
- [ ] Open `Insert -> Equation`, enter `2*x + 5 = 17`, tap **`Solve with SymPy`** -> confirm **`Result: x = 6`** and numbered steps render cleanly (smoke-verified on `vivo I2404` debug build over 4G in `2 s`; verify on signed release APK and in light mode)
- [ ] Switch operation chip (`Simplify`, `Evaluate`, `Differentiate`, `Integrate`) and verify deterministic results + error message on invalid syntax
- [ ] Tap **`Insert result & steps`** -> confirm equation + numbered steps appear on the board and a **single Undo** removes both
- [ ] Clear `Gateway URL` in `Settings`, return to Equation dialog, tap **`Solve with SymPy`** -> confirm calm offline message with zero crash

## Live Gemini `verify_math` loop (`S22-03`)

- [ ] Restore `https://3.6.120.164.sslip.io` in `Settings`, open `Autopilot`, tap **`Math example`**, tap **`Draft lesson`** -> confirm live Gemini math draft streams cleanly without exposing any internal `verify_math` tool calls in the proposal list
- [ ] Confirm gateway logs (`journalctl -u chalkmate-gateway`) record only `run_id`, `operation`, and `expression_len` (zero raw math expressions)

## Offline Classroom Tools (`S22-05`–`S22-06`, `#342`)

- [ ] Turn on Airplane mode (strictly offline) -> open **`Shapes`** -> insert **`Coordinate axes`**, **`Number line`**, and **`3×3 Table`** -> confirm each is editable and clears in **one Undo**
- [ ] Select **`Line`** or **`Arrow`** and drag near `0°`, `15°`, `45°`, and `90°` -> confirm crisp snapping in both preview and commit, while mid-angles stay freehand
- [ ] Add 2+ pages (e.g., title page 2 `"Fractions"`), open **`Pages`** sheet -> confirm `"Search pages"` stays collapsed with **no autofocus cursor** and single **`Back`** closes the sheet
- [ ] Edit page 2 title, save, reorder pages, press **`Back`** once -> confirm sheet closes on the first press
- [ ] Tap **`Search pages`**, filter by `"Frac"` and page content/equation, confirm empty-match message on nonsense query, tap **`Clear page search`** (`>= 48 dp` target) -> confirm all pages return and bar collapses cleanly

## TalkBack & USB real-device regression re-check

- [ ] With TalkBack enabled, verify Equation solver chips, `Solve with SymPy`, `Result: ...` live region, `Insert result & steps`, diagram preset buttons, `"Search pages"`, and `"Clear page search"` announce cleanly
- [ ] Attach `SM-M526B` or a USB-cabled Android 16 phone and re-run `:core:recognition`, `:app` (`MainActivityUiConfigurationTest`), and full `:e2e` (incl. `OfflineV13`) over USB

## Notes / defects found

_(record physical device notes, TalkBack phrasing, live Gemini `verify_math` latency/cost, and linked issues here)_
