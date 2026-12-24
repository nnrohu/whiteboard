# S8-12: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4, 5, 6 & 7 carry-overs (`S4-18`, `S5-13`, `S6-13`, `S7-12`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)

## Duplicate page & Clear page (`PP1`, `PP2`, `X1`)

- [ ] Inside the `"Pages"` sheet header, `"Duplicate page n"` and `"Clear page n"` announce page number and disabled state when empty with >= 48 dp targets
- [ ] Duplicating a page switches to `"Page n+1 of m"` and announces updated item count; `"Undo"` removes the duplicate in one step
- [ ] Clearing a non-empty page opens `"Clear all k items on page n?"` confirmation dialog with `"You can undo this action in one step."`, `"Cancel"`, and `"Clear"` (>= 48 dp targets)
- [ ] Confirming `"Clear"` announces 0 items; `"Undo"` restores all cleared items in one step

## Stroke thickness presets (`PP3`, `X1`)

- [ ] Compact palette popup announces `"Thickness"` heading and `FilterChip` presets (`"Fine"`, `"Medium"`, `"Bold"` for Pen; `"Narrow"`, `"Medium"`, `"Wide"` for Highlighter) with selected state and >= 48 dp height
- [ ] Tablet inline toolbar announces `"Thickness: <preset>"` menu button with >= 48 dp target and radio items in the dropdown
- [ ] Pen and Highlighter widths persist independently across app restart without changing existing strokes

## Element z-order (`ZO1`, `ZO2`, `X1`)

- [ ] When a selection is active on a page with >= 2 elements, `LassoSelectionBar` exposes `"Bring to front"` and `"Send to back"` buttons with >= 48 dp targets
- [ ] Activating `"Bring to front"` / `"Send to back"` keeps the selection active, updates visual layering identically across Board, Present, PDF, and PNG, and undoes/redoes in one step

## Home search & sort (`HS1`, `X1`)

- [ ] Search field announces `"Search boards"` placeholder and filters boards case-insensitively
- [ ] `"Clear search"` icon button (>= 48 dp) clears the query and restores all boards
- [ ] Empty search state announces `"No boards match '…'"` with a `"Clear search"` button (>= 48 dp)
- [ ] Sort menu button announces `"Sort boards: <current>"` and radio menu items (`"Recently edited"`, `"Title (A–Z)"`, `"Most pages"`) with >= 48 dp row height

## Offline `.chalkmate` backup export & import (`BK1`, `BK2`, `S1`, `X1`)

- [ ] Share screen announces equal-height `"Notes PDF"`, `"Page image (PNG)"`, and `"Board backup"` segmented buttons with selected state and >= 48 dp height
- [ ] Selecting `"Board backup"` announces `"Board backup (.chalkmate)"`, `"ZIP archive · full history & images"`, `"Created offline on this device. Imports safely as a new board."`, and `"Export & share backup"`
- [ ] Exporting opens Android's share chooser via `FileProvider` with zero network or storage permission prompts
- [ ] Home top bar `"Import backup"` icon button (>= 48 dp) opens Android's document picker (`OpenDocument`) with zero storage permission prompts
- [ ] Importing a valid `.chalkmate` file announces `"Imported '<title>'"` (or `"Backup imported"`) without overwriting existing boards; importing a corrupted/invalid file announces `"Couldn't import backup. Check the file and try again."`

## Notes / defects found

_(record observations and linked issues here)_
