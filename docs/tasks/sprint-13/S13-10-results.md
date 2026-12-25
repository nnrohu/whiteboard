# S13-10: Manual TalkBack & Offline Classroom v0.5 walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.5.0` (`versionCode = 4`)
- **Date:** _(fill in)_

## Sprint 4–12 carry-overs (`S4-18`–`S12-09`)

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

## Offline Equation blocks & renderer (`EQ1`, `X1`)

- [ ] On a board (compact `360 dp` phone and tablet, light + dark themes), confirm the `Equation` toolbar button is reachable, `>= 48 × 48 dp`, and announced clearly by TalkBack
- [ ] Tap `Equation` -> verify `Add equation` opens with live serif preview on the board page background, `LaTeX` input (`1..5000` counter), quick-insert chips (`a/b`, `√`, `x²`, `xᵢ`, `π`, `×`, `±`, `≤`, `≥`, `θ`), size chips (`36, 48, 64, 80`), and colour swatches — zero clipping and soft keyboard does not permanently block `Save`
- [ ] Build `\frac{a}{b} + \sqrt{x^2}` using chips + typing -> confirm preview matches rendered equation on the board after `Save`
- [ ] Enter an unsupported command (e.g. `\unknown{x}`) or incomplete `\frac{a}` -> confirm safe raw fallback without crashing or losing braces
- [ ] Select the equation with `Lasso`, resize/move it, confirm `Edit` opens `Edit equation`, change to `E = mc^2`, save, and verify single-step `Undo` / `Redo`
- [ ] Force-stop and relaunch -> confirm equation persists cleanly; verify identical serif rendering in `Present`, Notes PDF export, and single-page PNG export

## Home tags in `.chalkmate` ZIP backups (`TB1`, `BK1`)

- [ ] Export an **untagged** board via Share -> `Board backup` -> `Export & share backup`; confirm `.chalkmate` backup imports cleanly on another install/after clearing app data
- [ ] Add `1–5` tags (including mixed case / Devanagari / max `24` chars) to a board on Home, export `.chalkmate` backup, clear app data (or use a second device), import the `.chalkmate` backup, and confirm all normalized tags are restored and filterable on Home
- [ ] Confirm malformed/unknown-field or duplicate-tag backup archives fail cleanly with an error message and leave existing boards untouched

## Cold ML Kit `"Checking…"` state & PDF streaming (`HR3`, `PI2`)

- [ ] After a fresh install / cold start, open `Settings` -> `Handwriting recognition` -> verify `"Checking…"` shows briefly with action buttons hidden (never flashing `"Not downloaded"` erroneously) and settles to `"Not downloaded"` or `"Ready offline"`
- [ ] On Board, lasso-select freehand strokes immediately after a cold start and tap `"Convert to text"` -> if the cold check exceeds `300 ms`, confirm polite `"Checking language model…"` pill announces cleanly before converting or prompting to download
- [ ] Import a multi-page PDF (`5–20` pages) from device storage via `Import PDF` -> confirm smooth offline import with zero OOM or jank, and confirm `> 20` pages truncates at `20` with the expected notice

## Notes / defects found

_(record real TalkBack phrasing, equation formatting/export edge cases, backup round-trip observations, and linked issues here)_
