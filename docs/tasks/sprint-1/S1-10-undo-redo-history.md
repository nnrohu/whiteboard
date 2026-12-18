# S1-10: model: undo and redo history rebuilt from the op log

## Goal
Undo and redo follow the spec's two-stack rules and survive a restart because they come from the log alone.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [U1](../../specs/board-core.md#undo-and-redo), [U3](../../specs/board-core.md#undo-and-redo), [U4](../../specs/board-core.md#undo-and-redo), [U5](../../specs/board-core.md#undo-and-redo), [U9](../../specs/board-core.md#undo-and-redo)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-09](S1-09-board-reducer.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: Inverse of each op type (spec table)
- In: Two stacks of teacher ops; system ops never on a stack
- In: Rebuild the stacks by replaying the rules over the log
- In: A validator that rejects an op whose revertsOpId matches neither stack top (used by S1-12 on write)
- Out: Writing ops (S1-16)
- Out: Which page the UI shows (S1-17)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Unit tests for every inverse, including remove_page -> create_page with the earlier index and background
- [ ] Sequence tests: draw A, draw B, undo, undo, redo then rebuild: B redoable, A undoable; draw A, undo, draw B clears redo; erase three strokes needs three undos
- [ ] The system first page is never undoable
- [ ] An op with an unmatched revertsOpId is rejected

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
