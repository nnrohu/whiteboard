# S16-08: Manual TalkBack & Offline Classroom v0.8 walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.8.0` (`versionCode = 7`)
- **Date:** _(fill in)_

## Sprint 4–15 carry-overs (`S4-18`–`S15-08`)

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
- [docs/tasks/sprint-15/S15-08-results.md](../sprint-15/S15-08-results.md) (compact `"Arrange"` menu & circular rotation icons `LS7`, `"Pages"` mini-thumbnails `PG1`)

## Shared thumbnails & Present `"Pages"` previews (`PG2`)

- [ ] On a multi-page board with drawings on page 1 and unvisited page 2, open Home, Board `"Pages"`, and Present `"Pages"` (light + dark themes) -> confirm all three render matching crisp `16:9` bordered previews for visited pages and calm paper placeholders for unvisited pages with zero flicker or op-log decode delay
- [ ] Verify TalkBack skips decorative thumbnails cleanly and reads page title, background, count, and selection state once per row

## Present keyboard & slide-clicker navigation (`PR4`)

- [ ] Pair a physical keyboard or Bluetooth slide clicker in Present mode -> confirm `ArrowRight`/`PageDown`/`Space`/`Enter` step forward, `ArrowLeft`/`PageUp` step back, and `L` toggles the laser pointer on and off
- [ ] Open Present `"Pages"` sheet and press `Escape` -> confirm only the sheet dismisses without exiting Present mode; press `Escape` again -> confirm Present exits cleanly back to the originating board page
- [ ] Tab onto a HUD button (e.g. `Previous page`, `Focus tools`) and press `Space`/`Enter` -> confirm it activates the focused button rather than advancing the slide

## Settings version label & preview cache control (`ST4`)

- [ ] Open `Settings` after drawing -> confirm `"Storage"` shows a non-zero preview cache size (`B`/`KB`/`MB`) and `"Clear preview cache"` (`>= 48 dp` tall) is enabled
- [ ] Tap `"Clear preview cache"` -> confirm size resets to `0 B`, button disables, TalkBack politely announces `"Preview cache cleared"`, and returning to the board preserves every stroke, element, and board
- [ ] Confirm `"About and privacy"` displays `"Version 0.8.0 (7)"` in both light and dark themes

## Backup hardening (`DOC2`)

- [ ] Confirm on Android 12+ (`adb shell dumpsys package com.advik.whiteboard | grep ALLOW_BACKUP` or `bmgr backupnow`) that OS Auto Backup is disabled (`allowBackup="false"`) and boards leave the device only via explicit `.chalkmate` export

## Notes / defects found

_(record physical clicker model compatibility, TalkBack phrasing, cache-clear UX notes, backup-disabled verification output, and linked issues here)_
