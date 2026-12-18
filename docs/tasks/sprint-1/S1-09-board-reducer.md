# S1-09: model: apply ops to build the board, deterministically

## Goal
Replaying a board's op log always yields the same board, with restored elements and pages in their original place.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [S5](../../specs/board-core.md#saving-and-offline), [U6](../../specs/board-core.md#undo-and-redo)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-01](S1-01-adr-op-log-rules.md), [S1-06](S1-06-model-types.md), [S1-08](S1-08-testing-fakes.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: Apply each of the five op types to the scene graph in log order
- In: Re-adding an element or page id restores its stacking position or index (ADR 0006)
- Out: Undo/redo stacks (S1-10)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Replay of every fixture board twice gives equal boards
- [ ] Replay test: pen stroke A, highlighter B over it, erase A, re-add A: A is under B again
- [ ] Re-added page returns to its earlier index

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
