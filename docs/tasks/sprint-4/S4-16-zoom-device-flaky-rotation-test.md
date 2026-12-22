# S4-16: tests: zoom on a device and the flaky rotation test

## Goal
Zoom behaves on a real device, and the suite is stable.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [Z3](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z7](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z9](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [C3](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-13](S4-13-wire-viewport-application-scope.md)

## Paths
- `e2e/`, `app/src/androidTest/`

## In scope / out of scope
- In: Zoom in, draw, zoom out: the stroke is where it was drawn
- In: Pinch with a finger already drawing leaves no stroke; stylus-only one-finger pan
- In: Zoom, switch pages (zoom kept, top-left), kill in the background and restore (zoom kept), reopen from home (100%)
- In: Fix `BoardsNavigationE2eTest.startRulesRotationOnBothScreensAndHomeScrollPositionPersist`: wait for the rotation to settle, and make its Home scroll check unconditional
- Out: Performance (S4-15)

## Contracts touched
None

## Acceptance criteria
- [ ] The rotation test passes 10 full-suite runs in a row on a phone emulator; results in the PR

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
