# S2-02: model: CanvasOp reads and writes canvas-ops 1.1

## Goal
The app can read and write grouped ops, and still reads every sprint 1 board.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [B2](../../specs/board-essentials-v2.md#before-builders-start), [G2](../../specs/board-essentials-v2.md#gesture-level-undo), [G4](../../specs/board-essentials-v2.md#gesture-level-undo)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-01](S2-01-op-groups-canvas-ops-11.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: `CanvasOp` accepts schemaVersion 1.0 and 1.1 and carries an optional `groupId`
- In: Reject a `groupId` on a 1.0 op; a 1.1 op without `groupId` is valid
- In: A helper that picks the lowest version for an op (1.1 only with a `groupId`)
- In: `CanvasOpJson` round-trips both versions; unknown versions still fail with a clear error
- Out: Group rules across ops (S2-06)
- Out: Setting `groupId` in use cases (S2-10)

## Contracts touched
canvas-ops 1.1 (reader and writer types only)

## Acceptance criteria
- [ ] Unit tests: 1.0 and 1.1 ops decode and encode unchanged; `groupId` on 1.0 is rejected; 1.2 and 2.0 are rejected
- [ ] Every op in `contracts/fixtures/canvas-ops/valid/` decodes, and every schema-version fixture in `invalid/` fails
- [ ] Existing reducer and history tests pass unchanged

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
