# S9-10: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4–8 carry-overs (`S4-18`, `S5-13`, `S6-13`, `S7-12`, `S8-12`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)
- [docs/tasks/sprint-8/S8-12-results.md](../sprint-8/S8-12-results.md) (Duplicate/Clear page, thickness presets, z-order, Home search & sort, `.chalkmate` backup export/import)

## Home cached 16:9 board thumbnails (`HT1`, `X1`)

- [ ] Swiping through Home lands on each board card as a **single focus stop** (title, page count, and edited date announced together; decorative thumbnail and placeholder are skipped cleanly)
- [ ] Visited boards show crisp 16:9 previews; unvisited boards show the calm paper placeholder without flicker or stutter
- [ ] Scrolling a populated Home list or tablet grid remains smooth with zero TalkBack lag or stray announcements

## Starter templates modal sheet (`TP1`, `X1`)

- [ ] On compact phones (`< 600 dp`), the `"Templates"` icon button beside `Sort` (>= 48 × 48 dp) is reachable with clear spacing from `"Boards"` and `"New board"`
- [ ] On tablets (`>= 600 dp`), the `"Templates"` icon button in the top bar (>= 48 × 48 dp) is reachable cleanly beside `Import backup` and `Settings`
- [ ] When Home is empty (`"No boards yet"`), the `"Templates"` button (>= 48 × 48 dp) opens the same sheet
- [ ] Activating `"Templates"` announces `"Starter templates"` and moves focus through all four options:
  - `"Blank, 1 plain page"`
  - `"Ruled lesson, 3 ruled pages"`
  - `"Grid math, 2 grid pages"`
  - `"Dot notes, 2 dotted pages"`
- [ ] Selecting `"Ruled lesson"` opens the new board directly on page 1 of 3 (`"Warm-up"`) and survives force-stop

## Duplicate board (`BD1`, `X1`)

- [ ] Each board card exposes `"Duplicate"` both in the overflow menu (`"More options"`) and as a TalkBack custom accessibility action (`Present`, `Share PDF`, `Duplicate`, `Rename`, `Delete`)
- [ ] Activating `"Duplicate"` announces `"Duplicated '<title> copy'"` (or `"Board duplicated"`) and leaves the source board unchanged
- [ ] Deleting either the source or duplicated board preserves shared image elements on the remaining board

## Notes / defects found

_(record observations and linked issues here)_
