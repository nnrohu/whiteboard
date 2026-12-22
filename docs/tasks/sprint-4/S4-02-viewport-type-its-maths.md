# S4-02: model: Viewport type and its maths

## Goal
One tested place decides what part of the page is on screen at every zoom.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [B2](../../specs/zoom-and-fast-first-open.md#before-builders-start), [Z1](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z4](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z5](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z7](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [S3](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-01](S4-01-viewport-is-view-state-adr.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: `Viewport` (zoom and top-left page position), pure Kotlin, no Android or Compose imports (ADR 0010, decision 2)
- In: Zoom limits 1 to 4 and button steps 1, 1.5, 2, 3, 4; `canZoomIn`, `canZoomOut`, `isFit`
- In: Zoom around a point (pinch centre, mouse pointer, screen centre) keeping that page point under it
- In: Pan, half-screen move steps per direction and `canMove(direction)`
- In: Clamp so no space past a page edge shows; page-to-screen and screen-to-page for a window size
- In: Eraser tolerance helper: a screen distance to page units at the current zoom
- Out: Gestures (S4-09)
- Out: Drawing (S4-08)
- Out: State and buttons (S4-11)

## Contracts touched
None

## Acceptance criteria
- [ ] Unit tests: round trip page -> screen -> page at zoom 1, 1.5, 2, 4 and odd window sizes
- [ ] Zooming around a point keeps that point fixed; clamping holds at every edge and corner
- [ ] Button steps never skip a level or pass 1 or 4; move steps stop exactly at the edges
- [ ] `:architecture-tests:test` passes (`core:model` stays pure Kotlin)

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
