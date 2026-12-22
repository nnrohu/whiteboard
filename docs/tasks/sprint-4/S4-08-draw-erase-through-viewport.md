# S4-08: ink: draw and erase through the viewport

## Goal
Ink appears, lands and erases exactly where the pen is, at every zoom.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [B2](../../specs/zoom-and-fast-first-open.md#before-builders-start), [Z7](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z8](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z10](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [S2](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard), [P2](../../specs/zoom-and-fast-first-open.md#performance), [B3](../../specs/zoom-and-fast-first-open.md#before-builders-start)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-02](S4-02-viewport-type-its-maths.md)

## Paths
- `core/ink/`

## In scope / out of scope
- In: The drawing surface takes a `Viewport` and a viewport-change callback (ADR 0010, decision 3)
- In: Wet ink: the viewport goes into `pointerEventToWorldTransform`, so strokes stay in page units
- In: Erasing: the on-screen tolerance (about 12 dp) converted with the current zoom
- In: Dry ink: zoom 1 unchanged (whole-page bitmap, saved page image); above 1, scale the drawn bitmap during a gesture, then draw the visible part at screen resolution into a bitmap never saved to disk, within 300 ms
- In: `maskPath` for overlays over the page (the move buttons), as ADR 0007 foresees
- In: No new library (Compose foundation and Ink only)
- Out: Gesture recognition (S4-09)
- Out: Buttons and saved state (S4-11)

## Contracts touched
None

## Acceptance criteria
- [ ] Device test: a stroke drawn at zoom 1, 2 and 4 is saved at the same page position; erasing hits the same strokes
- [ ] Device test: the sharp redraw arrives within 300 ms after a gesture ends, and its pixels equal a fresh render of that region
- [ ] No file is written under `dry_pages/` above zoom 1
- [ ] Existing ink device tests pass on API 24 and 36

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
