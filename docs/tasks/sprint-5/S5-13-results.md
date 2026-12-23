# S5-13: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Sprint 4 carry-over (`S4-18`)

Complete every item in [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan).

## Page backgrounds (`BG3`, `X1`)

- [ ] `"Page background"` button announces label and current paper state (e.g. `"Plain"`)
- [ ] Opening the picker announces `Plain`, `Ruled`, `Grid`, `Dots` with radio/selected state
- [ ] Selecting `Ruled` closes the picker and updates `"Page background"` state to `"Ruled"`
- [ ] Undo restores `"Plain"` and Redo reapplies `"Ruled"`

## Direct page jump (`PJ1`, `X1`)

- [ ] `"Page n of m"` announces `"Jump to page"` button action
- [ ] Opening the sheet focuses `"Pages"` heading; each row announces page number, background, item count, and selected state
- [ ] Selecting another page closes the sheet and announces `"Page n of m, k items"`

## Settings (`ST1`, `X1`)

- [ ] `"Settings"` button on Home top bar and Board page bar opens Settings cleanly
- [ ] Theme (`System`, `Light`, `Dark`) and Default background (`Plain`, `Ruled`, `Grid`, `Dots`) rows announce radio/selected state
- [ ] `"Stylus only"` announces switch checked/unchecked state and description
- [ ] `"About and privacy"` heading and `"Boards stay on this device."` read cleanly

## Offline Notes PDF share (`PDF2`, `X1`)

- [ ] `"Share PDF"` from Board bar and Home board row custom action opens Share PDF
- [ ] Board title, page count, and `"A4 landscape · light paper"` announce clearly
- [ ] `"Export & share PDF"` announces `"Preparing PDF…"` progress and opens Android's share sheet

## Notes / defects found

_(record observations and linked issues here)_
