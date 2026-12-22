# S4-05: testing: fakes and fixtures for page-first open and zoom

## Goal
Builders test page-first open and zoom against shared fakes.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F3](../../specs/zoom-and-fast-first-open.md#fast-first-open), [Z7](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [B2](../../specs/zoom-and-fast-first-open.md#before-builders-start)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-02](S4-02-viewport-type-its-maths.md), [S4-03](S4-03-read-one-pages-ops-first.md)

## Paths
- `core/testing/`

## In scope / out of scope
- In: A fake page-first reader built on the fake op log, so tests compare it with a full replay
- In: Fixture boards where page-first and full replay could differ: a deleted page, undo and redo across pages, a group on one page
- In: Viewport fixtures: fit, 2x centred, 4x at each corner, for screenshot and transform tests
- Out: Production code

## Contracts touched
None

## Acceptance criteria
- [ ] For every fixture board and page, the fake page-first result reduces to the same page as a full replay
- [ ] Fakes have their own unit tests

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
