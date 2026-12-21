# S2-15: tests: end-to-end group undo, page delete and stylus only

## Goal
The sprint 2 behaviours survive a kill, a rotation and every layout on a device.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [G7](../../specs/board-essentials-v2.md#gesture-level-undo), [DP2](../../specs/board-essentials-v2.md#deleting-pages), [DP5](../../specs/board-essentials-v2.md#deleting-pages), [SO1](../../specs/board-essentials-v2.md#stylus-only), [SO6](../../specs/board-essentials-v2.md#stylus-only), [L3](../../specs/board-essentials-v2.md#open-questions), [SV1](../../specs/board-essentials-v2.md#saving-and-offline)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-13](S2-13-wire-stylus-only-fully-drawn.md)

## Paths
- `e2e/`, `app/src/androidTest/`

## In scope / out of scope
- In: Erase three strokes in one drag, undo, redo, kill, reopen, undo (G7)
- In: Delete a page with strokes, kill, reopen, undo: page and strokes back in order
- In: Stylus only: injected finger draws nothing, stylus draws; setting survives a kill
- In: Toggle and delete button reachable in compact portrait and compact-height landscape
- Out: Performance (S2-16)

## Contracts touched
None

## Acceptance criteria
- [ ] Pass on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator; results in the PR

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
