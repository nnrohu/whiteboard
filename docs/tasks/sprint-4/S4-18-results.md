# S4-18: Manual TalkBack walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **Date:** _(fill in)_

## Boards & navigation (`C1`, Sprint 3 S3-17)

- [ ] Cold start to Home: `"Boards"` heading and `"New board"` action announced cleanly
- [ ] Board row announces title, page count, and `"edited ..."` timestamp
- [ ] Open a board from Home: announces board page area (`"Page n of m, k items"`)
- [ ] Tap `"All boards"`: returns to Home cleanly
- [ ] Custom action **Rename** on a board row: opens rename dialog, edits title, saves, announces updated title
- [ ] Custom action **Delete** on a board row: confirms delete dialog, removes board, announces empty state or next row

## Zoom & pan (`X6`)

- [ ] Focus traversal order on Board runs page bar → toolbar → page area
- [ ] `"Zoom out"` and `"Fit page"` report disabled at `100%`; `"Zoom in"` is enabled
- [ ] Tap `"Zoom in"`: `"Fit page"` politely announces `"Zoom 150%"` (then `200%`, `300%`, `400%`)
- [ ] `"Move page up/down/left/right"` appear while zoomed in and announce disabled at edges
- [ ] Swipe/scroll actions on zoomed page area move the viewport smoothly (`ScrollAxisRange` + `scrollBy`)
- [ ] Tap `"Zoom out"` and `"Fit page"`: returns to `100%` and hides Move page buttons

## Notes / defects found

_(record observations and linked issues here)_
