# S2-12: board: screen controls, announcements and tokens

## Goal
Teachers can delete a page and turn on stylus only, at every window size, with TalkBack.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [L1](../../specs/board-essentials-v2.md#board-screen-featureboard), [L2](../../specs/board-essentials-v2.md#board-screen-featureboard), [L3](../../specs/board-essentials-v2.md#open-questions), [DP6](../../specs/board-essentials-v2.md#deleting-pages), [SO4](../../specs/board-essentials-v2.md#stylus-only), [SO5](../../specs/board-essentials-v2.md#stylus-only), [O4](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [R2](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review), [X1](../../specs/board-essentials-v2.md#accessibility), [X2](../../specs/board-essentials-v2.md#accessibility), [X3](../../specs/board-essentials-v2.md#accessibility), [B4](../../specs/board-essentials-v2.md#before-builders-start)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-07](S2-07-stylus-only-pointer-filter-drawn.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: Delete page button in the page bar with its description and disabled state
- In: Stylus only toggle placed per Q3, announced as a switch
- In: Polite announcements for page deleted and the stylus-only hint
- In: Pass `stylusOnly` and callbacks into the drawing surface slot
- In: Report fully drawn from the ink drawn signal instead of `isReady`
- In: Move the remaining hard-coded sizes to `core:designsystem` tokens (open an A1 issue for any missing token)
- In: Error message for a board that can't be decoded
- Out: New design tokens (A1)

## Contracts touched
None

## Acceptance criteria
- [ ] Screenshot tests light and dark in tablet landscape, compact portrait and compact-height landscape; Compose accessibility check passes
- [ ] Every new control has a 48 dp target and a 3:1 icon and indicator in both themes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
