# S2-06: model: group-level undo and redo rebuilt from the op log

## Goal
One undo reverts one gesture, and the history still comes from the log alone.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [G1](../../specs/board-essentials-v2.md#gesture-level-undo), [G3](../../specs/board-essentials-v2.md#gesture-level-undo), [G4](../../specs/board-essentials-v2.md#gesture-level-undo), [G5](../../specs/board-essentials-v2.md#gesture-level-undo), [G6](../../specs/board-essentials-v2.md#gesture-level-undo), [G8](../../specs/board-essentials-v2.md#gesture-level-undo), [DP2](../../specs/board-essentials-v2.md#deleting-pages), [DP3](../../specs/board-essentials-v2.md#deleting-pages), [DP8](../../specs/board-essentials-v2.md#deleting-pages), [SV1](../../specs/board-essentials-v2.md#saving-and-offline)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-02](S2-02-canvasop-reads-writes-canvas-ops.md), [S2-04](S2-04-fakes-fixture-logs-groups-page.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: `UndoRedoHistory` stacks of groups; inverses in reverse order sharing one new `groupId`
- In: `validateAppendAll` applies every ADR 0008 rule: same board, page and author in a group; all or none with `revertsOpId`; exact revert of the top group; no reused `groupId`; `remove_page` only on an empty page; all or nothing
- In: Undo of a page delete returns `create_page` then the elements bottom-up, so the reducer restores stacking order
- Out: Writing ops (S2-10)
- Out: Which page the UI shows (S2-12)

## Contracts touched
canvas-ops 1.1 (rules from ADR 0008)

## Acceptance criteria
- [ ] Every fixture log from S2-04 replays as expected; every rejected case is rejected with a message naming the rule
- [ ] Sequence tests: erase three in one drag, undo, redo, rebuild, undo (G7 at the model level); split stroke undone in one step; delete page with elements, undo, redo, rebuild
- [ ] Sprint 1 fixture boards give the same history as before

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
