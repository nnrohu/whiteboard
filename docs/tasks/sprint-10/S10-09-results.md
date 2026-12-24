# S10-09: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4–9 carry-overs (`S4-18`, `S5-13`, `S6-13`, `S7-12`, `S8-12`, `S9-10`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)
- [docs/tasks/sprint-8/S8-12-results.md](../sprint-8/S8-12-results.md) (Duplicate/Clear page, thickness presets, z-order, Home search & sort, `.chalkmate` backup export/import)
- [docs/tasks/sprint-9/S9-10-results.md](../sprint-9/S9-10-results.md) (Home 16:9 thumbnails, starter `Templates` sheet, `Duplicate` board)

## PDF import / annotate (`PI1`, `X1`)

- [ ] Inside the `"Pages"` sheet header, `"Import PDF"` (`>= 48 × 48 dp`) sits cleanly beside `"Duplicate page"` and `"Clear page"` and opens the Android document picker filtered to PDFs
- [ ] Importing a multi-page PDF announces `"Importing PDF…"` politely, lands on the first imported page, and announces `"Imported n PDF pages"` (or `"Imported first 20 of m pages"` when truncated)
- [ ] Cancelling the picker leaves the board unchanged with no spurious error announcement
- [ ] Picking a corrupt or password-protected PDF announces `"Couldn't import PDF"` politely without crashing or leaving blank/partial pages
- [ ] Drawing and highlighting over an imported PDF page works smoothly and persists across force-stop

## Copy / paste across pages (`CP1`, `X1`)

- [ ] With elements lasso-selected on page 1, `"Copy selection"` (`>= 48 × 48 dp`) in the selection bar announces `"Copied n items"` politely
- [ ] `"Paste copied items"` (`>= 48 × 48 dp`) appears in the board page bar without clipping or requiring horizontal scrolling on compact phones (`360 dp`) and tablets
- [ ] Pasting onto page 2 keeps original coordinates, announces `"Pasted n items"` politely, and leaves page 1 intact
- [ ] Pasting onto the same source page offsets pasted items by `(+24, +24)` inside page bounds so items remain visible and selectable
- [ ] Single-step `Undo` removes the entire pasted batch cleanly without deleting shared image assets

## Present-mode lesson timer (`PT1`, `X1`)

- [ ] Inside the Present floating pill HUD, `"Lesson timer, 00:00"` (`>= 48 × 48 dp`) is reachable alongside `"Previous page"`, `"Page n of m"`, `"Next page"`, `"Laser pointer"`, and `"Exit present mode"` with zero clipping on compact phones (`360 dp`)
- [ ] Opening the panel exposes all five mode chips (`Stopwatch`, `5m`, `10m`, `15m`, `30m`), `Start`/`Pause`, `Reset`, and `Hide` — each `>= 48 × 48 dp`
- [ ] Activating `Hide` collapses the panel back to the ticking `MM:SS` chip while the timer keeps counting
- [ ] When a countdown hits `00:00`, `"Time's up"` is announced politely (both with panel open and collapsed) with no audio or vibration permissions
- [ ] Exiting Present mode clears the timer cleanly and writes zero board ops

## Notes / defects found

_(record observations and linked issues here)_
