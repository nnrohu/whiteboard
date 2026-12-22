# S4-14: home: list or grid by window size class

## Goal
Home picks its layout the way Sprint 3 decided.

## Assigned role
A5 Feature builder (feature:home)

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [C5](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-04](S4-04-window-size-class-library.md)

## Paths
- `feature/home/`

## In scope / out of scope
- In: Replace the `BoxWithConstraints` breakpoint in `HomeScreen` with Material 3 window size classes: list on compact width, grid on medium and expanded
- Out: Icon tokens (#83, A1)

## Contracts touched
None

## Acceptance criteria
- [ ] Screenshot tests unchanged for the existing three layouts, plus a foldable-size medium width
- [ ] Compose accessibility check passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
