# S14-09: Manual TalkBack & Offline Classroom v0.6 walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.6.0` (`versionCode = 5`)
- **Date:** _(fill in)_

## Sprint 4–13 carry-overs (`S4-18`–`S13-10`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)
- [docs/tasks/sprint-8/S8-12-results.md](../sprint-8/S8-12-results.md) (Duplicate/Clear page, thickness presets, z-order, Home search & sort, `.chalkmate` backup export/import)
- [docs/tasks/sprint-9/S9-10-results.md](../sprint-9/S9-10-results.md) (Home 16:9 thumbnails, starter `Templates` sheet, `Duplicate` board)
- [docs/tasks/sprint-10/S10-09-results.md](../sprint-10/S10-09-results.md) (PDF import/annotate, cross-page Copy/Paste, Present lesson timer)
- [docs/tasks/sprint-11/S11-09-results.md](../sprint-11/S11-09-results.md) (Ink-to-Shape snap, Present Focus tools, Home tags)
- [docs/tasks/sprint-12/S12-09-results.md](../sprint-12/S12-09-results.md) (TalkBack, real EN/HI handwriting accuracy & offline post-download checklist)
- [docs/tasks/sprint-13/S13-10-results.md](../sprint-13/S13-10-results.md) (Equation blocks, Home tags in `.chalkmate` backups, cold ML Kit `"Checking…"` state, streaming PDF import)

## Compact Board `"Insert"` menu (`TB2`)

- [ ] On a compact phone (`< 600 dp` width, light + dark themes), confirm `Pen`, `Highlighter`, `Eraser`, `Lasso`, `Insert`, `Stylus only`, and `Undo`/`Redo` are reachable without clutter and `Shapes`, `Text`, `Equation`, and `Insert image` open cleanly inside the `"Insert"` menu (`>= 48 × 48 dp` targets)
- [ ] On an expanded tablet (`>= 600 dp`), confirm `Shapes`, `Text`, `Equation`, and `Insert image` stay flat inline toolbar icons with no extra `"Insert"` menu tap
- [ ] Select `Text` or a `Shape` on a compact phone -> verify `"Insert"` displays active selected state visually and TalkBack announces the active tool via `stateDescription`
- [ ] From `"Insert"`, tap `Shapes` -> confirm the existing `Shapes` picker opens cleanly with `Filled` toggle and zero focus trap

## Element rotation (`RT1`)

- [ ] On a board with a `Stroke`, `Shape`, `Text`, `Equation`, and `Image`, lasso-select each element one at a time and verify `Rotate left 15 degrees`, `Rotate right 15 degrees`, `Rotate 90 degrees`, and `Reset rotation` (`>= 48 × 48 dp` each) appear in `LassoSelectionBar`
- [ ] Confirm `Reset rotation` is disabled at `0°` and enabled after any non-zero rotation; verify TalkBack announces `"Rotated to <angle>°"` and `"Rotation reset"` politely
- [ ] Rotate an element across `+15°`, `+90°`, and `-15°`, confirm lasso hit-testing still selects the rotated element accurately, and confirm single-step `Undo` / `Redo` restores exact prior angle and stacking order
- [ ] Force-stop and relaunch -> confirm rotated elements persist identically across Board, `Present`, Notes PDF export, and single-page PNG export (including rotated highlighter blending cleanly)
- [ ] Multi-select 2+ elements -> confirm single-element rotation buttons hide cleanly

## Notes PDF export options (`PDF4`)

- [ ] From a multi-page titled board, tap `Share PDF` -> confirm `PDF options` shows `All pages` (selected by default), `Current page` (enabled), `Board title header` (ON), and `Page numbers` (ON), each `>= 48 dp` tall
- [ ] Toggle `Current page` -> confirm summary updates to `1 page`, export offline, and open the PDF in a viewer to verify only the active page is included with safe-margin title header and `1 / 1` (or `Page 1 of 1`) footer
- [ ] Switch back to `All pages`, turn `Board title header` and `Page numbers` OFF -> export offline and confirm all pages render cleanly with no header/footer and zero clipped ink
- [ ] Open Share from Home board overflow (no `initialPageId`) -> verify `Current page` is disabled and `All pages` stays selected

## Notes / defects found

_(record real TalkBack phrasing, rotation rendering/hit-test edge cases, PDF layout inspection notes, and linked issues here)_
