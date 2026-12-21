# 0009: Board-level ops, canvas-ops 1.2 and deleting a board

- Status: Accepted
- Date: 2026-12-21
- Deciders: product owner, A0, A5, A6, A10 (A9 reviews the delete rule)

## Context

Sprint 3 adds many boards ([boards-and-fast-open spec](../specs/boards-and-fast-open.md)). Each board
has a title the teacher can change, and a teacher can delete a board.

- Every op in `canvas-ops` 1.1 belongs to a page: `pageId` is required on all of them. A title
  belongs to the board, not to a page.
- [ADR 0002](0002-canvas-ops-as-single-write-path.md) makes the op log the only way to change a board
  and says ops are never removed. Deleting a board has to remove what the teacher drew, or it isn't a
  delete. India's DPDP Act and the plan's privacy rule ("minimal data") point the same way.
- [ADR 0008](0008-op-groups-and-canvas-ops-1-1.md) says an op carries the lowest version that
  describes it, and an op with a `groupId` must say "1.1". This ADR doesn't change that.

## Decision

### 1. `canvas-ops` 1.2: board-level ops

- **Version:** the schema accepts `schemaVersion` "1.0", "1.1" and "1.2". This is a minor version: it
  adds one op type ([contracts/README.md](../../contracts/README.md)).
- **Page-level ops:** the five 1.1 op types. Each requires a `pageId` and says "1.0", or "1.1" with a
  `groupId`. They never say "1.2".
- **Board-level ops:** have no `pageId`, `groupId` or `revertsOpId`, and say "1.2". This version adds
  one board-level op, `set_board_title`, with a required `title`:
  - 1 to 80 Unicode code points, measured in code points rather than UTF-16 units;
  - one line, with no control characters (U+0000 to U+001F, U+007F) or line or paragraph
    separators (U+2028, U+2029);
  - no leading or trailing whitespace. Writers trim before writing.
- **Readers:** a reader that knows only 1.1 rejects every board-level op, as the schema is strict. In
  the app, `core:model` reads 1.2 in the same release that first writes it.

### 2. Board titles

- A board's title is the `title` of its latest `set_board_title` in log order.
- A board with no `set_board_title` has no stored title: every board made before 1.2. Readers show a
  fallback built from the `createdAt` of the board's first op, formatted like a default title. They
  never write one.
- **New board:** "New board" writes `create_page` (author `system`, reason `template`) and then
  `set_board_title` (author `system`, reason `template`, the creation date and time in the device's
  locale) in one `appendAll`. They aren't a group: groups are page-level (ADR 0008).
- **Rename:** writes one `set_board_title` with the teacher author.
- **No undo:** board-level ops never go on the undo or redo stacks, and they don't clear the redo stack
  either. A rename on the home screen leaves the board's history exactly as it was. Undo on the board
  screen never changes the title.

### 3. Deleting a board

- Deleting a board removes its whole op log at once. It is the only way ops are ever removed. No op
  records it, and the board id is never used again (ids are ULIDs).
- **One transaction:** the op log rows and the board's summary (the data behind the home list) are
  removed together, all or nothing.
- **After it commits:**
  - the board's derived files and settings are removed: saved page images, the last page shown and,
    if it was the last board opened, that pointer;
  - these are caches, so a crash in between leaves orphans, never a half-deleted board;
  - on the next start, derived data for a board with no op rows is removed.
- **No undo** and no trash. The home screen asks for confirmation first (spec, open question 2).
- **Sync:** none exists yet, so a deleted board is gone from this device only. When sync arrives, its
  spec must add a deletion record (a tombstone), so another device doesn't bring the board back. That
  is a contract change with its own ADR.

## Consequences

- Titles travel with the board's op log, so a future sync, Present or export reads them like any
  other change. The undo history is untouched by them.
- `core:model` must change:
  - read and write `set_board_title` and "1.2", and reject "1.2" on page-level ops;
  - make `pageId` optional at the type level for board-level ops only;
  - have the reducer keep the board's title;
  - have `UndoRedoHistory` skip board-level ops.

  The S3-02 task adds "1.2" to `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS`. Until then the three
  `set_board_title` fixtures show as skipped in `core:model`.
- `core:model` must accept a "1.0" `create_page` and a "1.2" `set_board_title` in one ungrouped
  `appendAll` batch (the new-board write), and `validateAppendAll` must check page rules only on
  page-level ops.
- `core:data` can delete a board's rows, which ADR 0002 ruled out until now. Only the board deleter may
  call it, and A9 reviews that path. Every other write still goes through `OpLogWriter.appendAll`.
- **The append-only trigger:** today `ChalkmateDatabase` installs a `BEFORE DELETE ON canvas_ops`
  trigger, `prevent_canvas_ops_delete`, that aborts every delete. The Room migration replaces it with
  one that still aborts any delete except a whole-board delete in progress. A6 decides the mechanism;
  one option is a guard row (a `board_deletions` table the deleter writes and clears inside the same
  transaction) checked in the trigger's `WHEN` clause. The `BEFORE UPDATE` trigger stays as it is.
  `RoomBoardRepository`'s in-memory op cache for that board is dropped in the same call.
- `:contracts:test` covers the new rules with fixtures:
  - valid (4): `set_board_title` by a teacher and by `system`; an 80-code-point title; an 80-emoji
    title, which is 80 code points but 160 UTF-16 units, so it catches a length check that counts
    UTF-16 units;
  - invalid (13): a title that is empty, 81 code points long, has a leading space, a line break or a
    tab, or is missing; a `set_board_title` that says "1.1", has a `pageId`, a `groupId` or a
    `revertsOpId`; a page-level op with no `pageId`, that says "1.2", or that has a board `title`.
- The glossary gets "Board title" and "Board-level op", and the contracts README says 1.2.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Keep titles in a separate Room table, outside the op log | A board change that isn't an op breaks ADR 0002: sync, export and Present would each need a second path, and the title wouldn't travel with the board. |
| Store the title on the first page (`page.title`) | Deleting or reordering that page would change the board's title, and page titles already mean something else. |
| A `delete_board` tombstone op, keeping the ops | The teacher's drawings would stay on the device after "Delete", against the privacy rule. With no sync yet, a tombstone has no reader. The sync spec adds one when it's needed. |
| Put rename on the undo stack | An undo on the board screen would change a title set on another screen, which a teacher wouldn't expect. |
| Let page-level ops say "1.2" | ADR 0008 pins grouped ops to "1.1". Allowing "1.2" on page ops would change an accepted ADR for no benefit, since writers use the lowest version anyway. |

## References

- [Boards and fast open spec](../specs/boards-and-fast-open.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [contracts/README.md](../../contracts/README.md): minor and major version rule
- [JSON Schema 2020-12 validation: `maxLength` counts characters as code points](https://json-schema.org/draft/2020-12/json-schema-validation#name-maxlength)
- [Digital Personal Data Protection Act, 2023](https://www.meity.gov.in/data-protection-framework) (minimal data; erase data when no longer needed)
