# S2-03: domain: interfaces for stylus only, page delete and grouped writes

## Goal
Builders can code against stable interfaces for every sprint 2 behaviour.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [B2](../../specs/board-essentials-v2.md#before-builders-start), [SO1](../../specs/board-essentials-v2.md#stylus-only)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-02](S2-02-canvasop-reads-writes-canvas-ops.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: `SessionSettings.stylusOnly` (default false) and its update path
- In: Interfaces or signatures for deleting a page and for writing a group through the existing `OpLogWriter.appendAll` (no new append API)
- In: A typed error for a board whose op log can't be decoded (Q5), exposed by the board reader
- Out: Implementations (S2-08, S2-09, S2-10)
- Out: Fakes (S2-04)

## Contracts touched
None beyond S2-01

## Acceptance criteria
- [ ] KDoc on every new or changed member says which spec item it serves
- [ ] `./gradlew :core:domain:test :architecture-tests:test` pass
- [ ] No new dependency between modules

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
