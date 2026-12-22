# S4-10: ink: encode the saved page image after fully drawn

## Goal
Saving the page image no longer delays the first open.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F3](../../specs/zoom-and-fast-first-open.md#fast-first-open)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `core/ink/`

## In scope / out of scope
- In: Start the PNG encode for a newly drawn page only after the page has been reported drawn (`onDryPageDrawn`), off the main thread
- In: If the app is killed first, the next open draws from strokes and saves then (images are a cache)
- Out: Page-first decoding (S4-06, S4-12)

## Contracts touched
None

## Acceptance criteria
- [ ] A test shows `onDryPageDrawn` fires before the encode starts
- [ ] `InkSavedImageFirstTest` still passes: the saved image equals the strokes path pixel for pixel

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
