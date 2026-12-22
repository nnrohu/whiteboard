# S4-11: board: zoom state, buttons, keyboard and accessibility

## Goal
A teacher can zoom and move the page with buttons, keys or TalkBack, and the zoom survives rotation and process death.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [S1](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard), [S2](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard), [S3](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard), [Z1](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z4](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z5](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z6](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z9](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [X1](../../specs/zoom-and-fast-first-open.md#accessibility), [X2](../../specs/zoom-and-fast-first-open.md#accessibility), [X3](../../specs/zoom-and-fast-first-open.md#accessibility), [X4](../../specs/zoom-and-fast-first-open.md#accessibility), [X5](../../specs/zoom-and-fast-first-open.md#accessibility), [SV1](../../specs/zoom-and-fast-first-open.md#saving-and-offline), [B4](../../specs/zoom-and-fast-first-open.md#before-builders-start)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-02](S4-02-viewport-type-its-maths.md), [S4-08](S4-08-draw-erase-through-viewport.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: The ViewModel owns the `Viewport` in `SavedStateHandle`; never in session settings or Room
- In: Zoom out, Fit page ("100%", state description "Zoom 250%") and Zoom in: page bar on compact widths, bottom of the toolbar rail on wider ones
- In: Four Move page buttons at the page area's edges while zoomed in, 48 dp, disabled at an edge
- In: `Ctrl` + `=` / `-` / `0` shortcuts; TalkBack announces the new zoom level; scroll accessibility actions move the zoomed page
- In: Switching pages keeps the zoom and moves to the top-left; opening a board starts at 100%
- In: Icons and strings from `core:designsystem` and resources (open an A1 issue for anything #83 lacks)
- Out: Gestures (S4-09)
- Out: Slot wiring (S4-13)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests: button steps and disabled states, page switch, saved-state restore, nothing written to settings or the op log
- [ ] Screenshot tests at 100% and zoomed in: light and dark; compact portrait, compact-height landscape and tablet landscape
- [ ] Compose accessibility check passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
