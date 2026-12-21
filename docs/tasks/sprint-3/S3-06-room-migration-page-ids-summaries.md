# S3-06: data: Room migration for page ids, summaries and board delete

## Goal
Storage can answer 'did this page change?' and 'list my boards' without decoding ops, and can delete a board.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [B3](../../specs/boards-and-fast-open.md#before-builders-start), [F9](../../specs/boards-and-fast-open.md#opening-fast), [BH5](../../specs/boards-and-fast-open.md#boards-on-the-home-screen)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-02](S3-02-read-write-canvas-ops-12.md), [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md)

## Paths
- `core/data/` (Room schema, migration, DAO)

## In scope / out of scope
- In: Database version 2: a `page_id` column on `canvas_ops` (null for board-level ops), backfilled once from each row's payload, with an index on (`board_id`, `page_id`, `seq`)
- In: A `board_summaries` table: board id, title, page count, last change, last seq
- In: Replace the `prevent_canvas_ops_delete` trigger with one that still aborts every delete except a whole-board delete in progress (for example a guard row checked in `WHEN`); keep the update trigger
- In: Exported schema JSON for version 2
- Out: Keeping summaries up to date and the deleter (S3-07)

## Contracts touched
None

## Acceptance criteria
- [ ] Migration test from version 1 with a sprint 2 fixture board: every row gets the right `page_id`, summaries match a rebuild
- [ ] A plain `DELETE` on `canvas_ops` still aborts; the guarded whole-board delete succeeds
- [ ] A9 reviews the trigger change

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
