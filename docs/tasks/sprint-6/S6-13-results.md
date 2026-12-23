# S6-13: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4 & 5 carry-overs (`S4-18`, `S5-13`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)

## Present mode (`PR1`–`PR4`, `X1`)

- [ ] `"Present"` on Home row custom actions and Board page bar opens Present mode cleanly
- [ ] Canvas announces `"Slide n of m"` and tapping empty canvas toggles the floating HUD
- [ ] `"Previous page"`, `"Page n of m"` (`"Open page list"`), `"Next page"`, `"Laser pointer"` (`"On"` / `"Off"`), and `"Exit present mode"` all announce clearly with >= 48 dp targets
- [ ] Read-only `"Pages"` sheet announces page titles, backgrounds, item counts, and selected state without edit buttons
- [ ] Hardware arrow keys (`Left` / `Right`) switch slides and `Escape` exits Present mode

## Lasso editing (`LS1`–`LS4`, `X1`)

- [ ] `"Lasso"` tool announces selected state inside the toolbar radio group
- [ ] Selecting strokes politely announces `"1 stroke selected"` / `"k strokes selected"`
- [ ] `"Duplicate selection"`, `"Delete selection"`, and `"Clear selection"` announce clearly with >= 48 dp targets
- [ ] Undo restores a deleted/duplicated/moved selection cleanly

## Editable page titles (`PT1`–`PT2`, `X1`)

- [ ] `"Edit title for page n"` inside `"Pages"` sheet is focusable separately from the page row
- [ ] Dialog announces `"Edit page n title"`, text field label, character counter (`n / 80`), validation error when invalid, and `"Save"` / `"Clear"` / `"Cancel"` buttons

## Single-page PNG share (`PNG1`–`PNG2`, `X1`)

- [ ] `"Notes PDF"` / `"Page image (PNG)"` format toggle announces radio/selected state
- [ ] PNG page stepper (`"Previous page"`, `"Page n of m"`, `"Next page"`) and `"1600 × 900 · PNG · light paper"` summary read cleanly
- [ ] `"Export & share PNG"` announces `"Preparing PNG…"` and opens Android's share chooser

## Notes / defects found

_(record observations and linked issues here)_
