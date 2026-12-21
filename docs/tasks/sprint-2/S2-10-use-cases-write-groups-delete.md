# S2-10: domain: use cases write groups and delete pages

## Goal
Teacher gestures write one group each, and a page can be deleted with full undo.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [G1](../../specs/board-essentials-v2.md#gesture-level-undo), [G2](../../specs/board-essentials-v2.md#gesture-level-undo), [G5](../../specs/board-essentials-v2.md#gesture-level-undo), [G9](../../specs/board-essentials-v2.md#gesture-level-undo), [DP1](../../specs/board-essentials-v2.md#deleting-pages), [DP3](../../specs/board-essentials-v2.md#deleting-pages), [DP4](../../specs/board-essentials-v2.md#deleting-pages), [DP8](../../specs/board-essentials-v2.md#deleting-pages), [O2](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-03](S2-03-interfaces-stylus-only-page-delete.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: `AddStrokeUseCase` and `EraseStrokesUseCase` set one `groupId` when they write more than one op (version 1.1), none for one op (1.0)
- In: `DeletePageUseCase`: `remove_element` for each element top-down, then `remove_page`, as one group; rejects the last page
- In: `UndoUseCase` and `RedoUseCase` revert whole groups
- In: `ObserveBoardHistoryUseCase` updates history incrementally instead of replaying the whole log on every change
- Out: UI state (S2-11)

## Contracts touched
canvas-ops 1.1 (writer)

## Acceptance criteria
- [ ] Unit tests with S2-04 fakes for every use case, including the single-op case staying 1.0
- [ ] History use case test: 100 writes cause no full replay

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
