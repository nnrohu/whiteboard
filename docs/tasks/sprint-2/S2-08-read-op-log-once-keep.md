# S2-08: data: read the op log once and keep state in memory

## Goal
A big board opens fast, and drawing on it doesn't get slower as the log grows.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [O2](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [O3](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [B3](../../specs/board-essentials-v2.md#before-builders-start), [SV1](../../specs/board-essentials-v2.md#saving-and-offline)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-05](S2-05-profile-opening-1000-stroke-board.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: `RoomBoardRepository` reads and decodes a board's log once per open and keeps the board and history in memory
- In: `appendAll` validates new ops against the in-memory history and writes them in one transaction, with no full re-read
- In: `observeOps` (or its replacement) emits changes without decoding every row again
- In: If S2-05 recommends it, a cache (for example a snapshot) that is rebuildable from the log, with a Room migration and a migration test
- Out: Domain replay in `ObserveBoardHistoryUseCase` (S2-10)
- Out: UI

## Contracts touched
None

## Acceptance criteria
- [ ] Counting test: one full read for an open followed by 100 writes
- [ ] Deleting the cache and reopening gives the same board and history on every fixture board
- [ ] A store failure after the first op of a group leaves none of the group in the log
- [ ] A9 reviews the Room changes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
