# S4-13: app: wire the viewport and the application scope

## Goal
The board screen and the ink surface share one viewport, and start-up work has an owner.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [B2](../../specs/zoom-and-fast-first-open.md#before-builders-start), [Z9](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [C4](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-03](S4-03-read-one-pages-ops-first.md), [S4-08](S4-08-draw-erase-through-viewport.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md)

## Paths
- `app/`

## In scope / out of scope
- In: Pass the `Viewport` and its change callback through ADR 0007's slot (`BoardPageSlotState`) to the ink surface
- In: Provide the `@ApplicationScope` `CoroutineScope` (Hilt) used by `core:data`
- Out: Feature code

## Contracts touched
None

## Acceptance criteria
- [ ] `checkModuleDependencies` and architecture tests pass; `feature:board` still has no `core:ink` dependency
- [ ] Instrumented test: zoom, rotate, kill in the background and restore: same zoom and position

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
