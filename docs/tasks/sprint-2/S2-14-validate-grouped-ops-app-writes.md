# S2-14: contracts: validate grouped ops the app writes

## Goal
Every op the app writes in sprint 2 matches canvas-ops 1.1.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [G10](../../specs/board-essentials-v2.md#gesture-level-undo)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-10](S2-10-use-cases-write-groups-delete.md)

## Paths
- `contracts/src/test/`

## In scope / out of scope
- In: Extend `AppCanvasOpsContractTest` with grouped erase, split stroke, delete page, and undo and redo of each
- In: Validate the mixed 1.0 and 1.1 fixture board
- Out: Schema changes

## Contracts touched
canvas-ops 1.1 (tests only)

## Acceptance criteria
- [ ] `./gradlew :contracts:test` passes; every emitted op validates and round-trips through `CanvasOpJson`
- [ ] Ops of one gesture or step share one `groupId`; single ops have none and say 1.0

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
