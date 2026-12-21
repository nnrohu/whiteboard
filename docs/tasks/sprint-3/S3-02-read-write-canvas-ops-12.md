# S3-02: model: read and write canvas-ops 1.2 board titles

## Goal
The app can store a board's title in its op log and every reader agrees on it.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [BH2](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH4](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH6](../../specs/boards-and-fast-open.md#boards-on-the-home-screen)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-01](S3-01-board-level-ops-board-delete.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: `CanvasOp.SetBoardTitle` (no `pageId`, `groupId` or `revertsOpId`; schemaVersion "1.2"); page-level ops reject "1.2"
- In: Title validation in code points: 1-80, one line, no control characters, no leading or trailing whitespace (ADR 0009)
- In: `Board` gains a nullable title: the latest `set_board_title`, else none
- In: `UndoRedoHistory` ignores board-level ops: they neither push nor clear a stack
- In: `validateAppendAll` checks page rules only on page-level ops, and accepts a 1.0 `create_page` plus a 1.2 `set_board_title` in one ungrouped batch
- In: Add "1.2" to `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS` so the 1.2 fixtures run instead of being skipped
- Out: Use cases (S3-08)
- Out: Formatting the default title (S3-08, S3-12)

## Contracts touched
canvas-ops 1.2 (reader and writer types)

## Acceptance criteria
- [ ] All four 1.2 valid fixtures decode and round-trip, including the 80-emoji title; every invalid fixture is rejected
- [ ] Undo and redo sequences with a rename in the middle give the same history as without it
- [ ] A sprint 2 fixture board decodes and replays unchanged

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
