# S15-08: Manual TalkBack & Offline Classroom v0.7 walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.7.0` (`versionCode = 6`)
- **Date:** _(fill in)_

## Sprint 4–14 carry-overs (`S4-18`–`S14-09`)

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
- [docs/tasks/sprint-14/S14-09-results.md](../sprint-14/S14-09-results.md) (compact `"Insert"` menu `TB2`, element rotation `RT1`, Notes PDF options `PDF4`)

## Compact `"Arrange"` menu & circular rotation icons (`LS7`)

- [ ] On a compact phone (`< 600 dp` width, light + dark themes), lasso-select a single element -> confirm `Arrange` (`>= 48 × 48 dp` stacked-layers icon) replaces inline z-order and rotation buttons, keeping `Delete` and `Clear` quickly reachable
- [ ] Tap `Arrange` -> confirm `Bring to front`, `Send to back`, `Rotate left 15 degrees`, `Rotate right 15 degrees`, `Rotate 90 degrees`, and `Reset rotation` (disabled at `0°`) are each `>= 48 dp` tall with clear TalkBack labels and crisp circular `RotateLeft`/`RotateRight` arrows visually distinct from `Undo`/`Redo`
- [ ] Multi-select 2+ elements on a compact phone -> confirm `Arrange` lists only `Bring to front` / `Send to back` (rotation actions hidden)
- [ ] On an expanded tablet (`>= 600 dp`), confirm z-order and rotation controls stay flat inline with no `"Arrange"` dropdown button

## `"Pages"` sheet mini-thumbnails (`PG1`)

- [ ] Create a multi-page board, draw on page 1 (so its dry-page PNG is cached), add page 2 (unvisited), and open `"Pages"` -> confirm page 1 renders a crisp `16:9` bordered preview thumbnail and unvisited page 2 shows a calm paper-background placeholder matching its background pattern
- [ ] Open `"Pages"` on a board with many pages -> verify zero main-thread stutter, zero op-log decode delay, and accurate light/dark contrast on both thumbnails and placeholders
- [ ] Verify TalkBack reads page number, title, background, item count, and selection state cleanly without redundant announcements from decorative thumbnail previews
- [ ] Trigger low-memory / reopen board after editing page 1 -> confirm updated dry-page thumbnail refreshes automatically and never shows another page's cached image

## Notes / defects found

_(record real TalkBack phrasing, `"Arrange"` menu UX feedback, `"Pages"` thumbnail crispness/wrapping notes on narrow devices, and linked issues here)_
