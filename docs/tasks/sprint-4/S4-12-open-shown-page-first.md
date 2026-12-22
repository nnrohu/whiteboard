# S4-12: board: open on the shown page first

## Goal
A board with no saved page image opens in under a second.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F1](../../specs/zoom-and-fast-first-open.md#fast-first-open), [F3](../../specs/zoom-and-fast-first-open.md#fast-first-open), [F4](../../specs/zoom-and-fast-first-open.md#fast-first-open), [Z10](../../specs/zoom-and-fast-first-open.md#zoom-and-pan)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-06](S4-06-page-first-read-owned-cleanup.md), [S4-10](S4-10-encode-saved-page-image-after.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: On open, read the shown page with the page-first reader and draw it; report fully drawn when it is on screen
- In: Then load the whole log; page input, undo, redo and page changes stay disabled until it has loaded (Sprint 3, F8)
- In: The saved page image path (Sprint 3, F5) is tried first, as today
- Out: Benchmarks (S4-15)

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests: page-first state shown before the full log; input disabled until the full log; the final page equals the page-first page
- [ ] A corrupt or missing page-first result falls back to the full load

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
