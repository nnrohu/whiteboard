# S4-01: docs: the viewport is view state (ADR 0010)

## Goal
Every module agrees that zoom and pan are view state and who owns them.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [B1](../../specs/zoom-and-fast-first-open.md#before-builders-start)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `docs/adr/0010-*.md`, `docs/adr/0007-*.md` (status only), `docs/glossary.md`, `docs/architecture.md`

## In scope / out of scope
- In: ADR 0010, ADR 0007 status line, glossary "Viewport"
- Out: Code (S4-02 onwards)

## Contracts touched
None (no `canvas-ops` change)

## Acceptance criteria
- [ ] ADR 0010 Accepted and listed

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger. Done: merged in #120.
