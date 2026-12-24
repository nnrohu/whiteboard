# S11-09: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4–10 carry-overs (`S4-18`, `S5-13`, `S6-13`, `S7-12`, `S8-12`, `S9-10`, `S10-09`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)
- [docs/tasks/sprint-8/S8-12-results.md](../sprint-8/S8-12-results.md) (Duplicate/Clear page, thickness presets, z-order, Home search & sort, `.chalkmate` backup export/import)
- [docs/tasks/sprint-9/S9-10-results.md](../sprint-9/S9-10-results.md) (Home 16:9 thumbnails, starter `Templates` sheet, `Duplicate` board)
- [docs/tasks/sprint-10/S10-09-results.md](../sprint-10/S10-09-results.md) (PDF import/annotate, cross-page Copy/Paste, Present lesson timer)

## Ink-to-Shape snap (`IS1`, `X1`)

- [ ] With a single freehand `Line`, `Arrow`, `Rectangle`, `Ellipse`, or `Triangle` lasso-selected, `"Snap to shape"` (`>= 48 × 48 dp`) appears inside the lasso selection bar
- [ ] With multiple items or a non-stroke element selected, `"Snap to shape"` is hidden or absent cleanly
- [ ] Activating `"Snap to shape"` on a clean stroke replaces it with the snapped shape, selects it, and politely announces `"Snapped to <shape>"`
- [ ] Single-step `Undo` restores the exact original freehand stroke cleanly
- [ ] Activating `"Snap to shape"` on an ambiguous scribble leaves the stroke untouched and politely announces `"Couldn't recognize a shape"`

## Present spotlight, curtain & ephemeral markup (`PT2`, `X1`)

- [ ] Inside the Present floating pill HUD, `"Focus tools"` (`>= 48 × 48 dp`) announces `"Active"` / `"Inactive"` state alongside `"Lesson timer"`, `"Laser pointer"`, page controls, and `"Exit present mode"` with zero clipping on compact phones (`360 dp`, balanced 2-row HUD) and tablets
- [ ] Opening the `"Focus tools"` panel exposes `Spotlight`, `Curtain`, `Quick markup`, `Clear markup`, and `Hide` — each `>= 48 × 48 dp` — and closes the Timer panel when open
- [ ] Toggling `Spotlight` on renders the dimmed slide with a draggable circular cutout without writing any board ops
- [ ] Toggling `Curtain` on renders the draggable top-down shade covering the slide without writing any board ops
- [ ] Toggling `Quick markup` on lets you draw temporary ink over the slide; `Clear markup` wipes it, switching pages clears it automatically, and exiting Present leaves both pages unchanged

## Home tags / folders (`HT2`, `X1`)

- [ ] Each board card exposes `"Manage tags"` in both its overflow menu and TalkBack custom actions (`Present`, `Share PDF`, `Duplicate`, `Manage tags`, `Rename`, `Delete`)
- [ ] Inside the `"Manage tags"` dialog, existing tag toggle chips, `"Add tag"` field, `+` add icon button, `Tags x/5 · y/24` counter, `Cancel`, and `Save` are all `>= 48 × 48 dp` and cleanly navigable with TalkBack
- [ ] Adding > 5 tags or a tag > 24 characters shows readable error text without crashing or losing existing tags
- [ ] Board cards display at most 2 tag chips plus `+n` overflow (e.g. `+1`, `+2`) without clipping on compact phones (`360 dp`) and tablets
- [ ] The horizontal tag filter strip (`All` + sorted distinct tags) composes cleanly with search and sort, shows `"No boards match this tag"` / `"Clear filters"` when empty, copies tags on board duplicate, and persists tags across app restart

## Notes / defects found

_(record observations and linked issues here)_
