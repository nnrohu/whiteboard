# 0013: `reorder_pages` and `canvas-ops` 1.5

- Status: Accepted
- Date: 2026-12-23
- Deciders: product owner, A0, A2 (A7 for the tests)

## Context

Sprint 7 lets teachers reorder slides inside the `"Pages"` sheet with single-step undo/redo and
full persistence across force-stop ([teaching-elements-and-page-order spec](../specs/teaching-elements-and-page-order.md)).

- `contracts/canvas-ops.schema.json` (`1.4`) can create pages (`create_page`), remove pages
  (`remove_page`), change backgrounds (`set_page_background`), and edit titles (`set_page_title`),
  but has no op to change the order of existing pages.
- [ADR 0002](0002-canvas-ops-as-single-write-path.md) requires every change to a board to travel as
  a `CanvasOp` appended to the op log.
- [ADR 0008](0008-op-groups-and-canvas-ops-1-1.md) pins grouped page-level ops to `"1.1"` and says
  writers emit the lowest `schemaVersion` that describes each op.
- [ADR 0009](0009-board-level-ops-and-board-delete.md) introduced board-level ops with
  `set_board_title` (`"1.2"`), which has no `pageId`, no `groupId`, and no `revertsOpId` because
  board renames happen on the home screen outside the board editor's undo stack.
- Reordering slides is different: it happens *on* the board screen while preparing a lesson, so
  teachers expect an accidental Move up / Move down tap to be undoable with one tap on Undo, just
  like `set_page_background` ([ADR 0011](0011-set-page-background-and-canvas-ops-1-3.md)) and
  `set_page_title` ([ADR 0012](0012-set-page-title-and-canvas-ops-1-4.md)).

## Decision

### 1. `canvas-ops` 1.5: `reorder_pages`

- **Version:** the schema accepts `schemaVersion` `"1.0"`, `"1.1"`, `"1.2"`, `"1.3"`, `"1.4"` and
  `"1.5"`. This is a backwards-compatible minor version adding one board-level op type.
- **Lowest version rule:** pre-1.5 ops keep emitting their lowest valid version:
  - `add_element`, `update_element`, `remove_element`, `create_page` and `remove_page` emit
    `"1.0"`, or `"1.1"` with a `groupId` (never `"1.2"`, `"1.3"`, `"1.4"` or `"1.5"`);
  - `set_board_title` emits `"1.2"`;
  - `set_page_background` emits `"1.3"`;
  - `set_page_title` emits `"1.4"`;
  - only `reorder_pages` emits `"1.5"`.
- **Payload:**
  - `pageIds` (required): array of `$defs/pageId` with `minItems: 2` and `uniqueItems: true`,
    representing the complete ordered list of the board's live pages after reordering.
  - `pageId` (forbidden): reordering belongs to the board, not to a single page.
  - `groupId` (forbidden): single ungrouped op only in `1.5`.
  - `revertsOpId` (optional): allowed for undo and redo.
- **Why board-level *and* undoable (contrast with `set_board_title` `1.2`):**
  `set_board_title` lives outside the undo stack because teachers rename boards on the home screen
  and would be surprised if Undo on the board canvas reverted a home-screen rename. `reorder_pages`
  is triggered directly from the board screen's `"Pages"` sheet alongside page creation, deletion,
  background changes and page titles, so it belongs on the board's undo/redo history despite having
  no single `pageId`.
- **Readers:** a reader that knows only `1.4` rejects `reorder_pages`, as the schema is strict.
  In the app, `core:model` adds `"1.5"` in `S7-03` before any writer emits it.

### 2. Cross-op invariants, reducer and undo/redo rules

Because JSON Schema validates one op at a time, `core:model` and `core:data` enforce these rules
across the op log:

- **Exact permutation:** `pageIds` must contain the exact same set of ids as the board's live pages
  at the point the op is applied (no missing pages, no unknown or removed pages, no duplicates).
- **Reducer:** applying `reorder_pages` reorders the board's live `pages` list to match `pageIds`
  and updates each page's `index` (`0..pageIds.lastIndex`), keeping every page's `id`, `title`,
  `background` and `elements` intact.
- **Undo / redo:** a teacher `reorder_pages` pushes onto the undo stack with an inverse
  `reorder_pages` holding the previous live `pageIds` order (and clears the redo stack, like other
  teacher board-editing ops). Undoing emits `reorder_pages` with `revertsOpId` pointing at the
  reordered op and restores the prior order; redoing emits `reorder_pages` with `revertsOpId`
  pointing at the undo op and reapplies the new order.
- **No-op suppression:** UI/use-case code skips appending an op when `pageIds` already matches the
  current live order.
- **Active page preserved:** the UI keeps the teacher's currently selected `PageId` active across
  reordering, undo and redo.
- **No Room migration:** `canvas_ops` stores JSON payloads with nullable `page_id` (already used
  by `set_board_title`), so `reorder_pages` requires zero Room schema migration.

## Consequences

- Reordering pages offline persists in the op log, replays deterministically after force-stop,
  survives future sync/export and works cleanly with single-step undo/redo.
- `core:model` (`S7-03`) adds `CanvasOp.ReorderPages` (`schemaVersion = "1.5"`), updates
  `BoardReducer`, `InverseSpec`, `UndoRedoHistory` and `CanvasOpJson`, and adds `"1.5"` to
  `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS`. Until `S7-03`, `core:model` skips the new `1.5`
  valid fixtures cleanly.
- `FastStrokeOpDecoder` remains scoped strictly to canonical `"1.0"` `add_element` stroke JSON and
  is unaffected.
- `:contracts:test` covers the new schema rules with:
  - valid (3): reordering 2 pages, reordering 3 pages, and an undo op with `revertsOpId`;
  - invalid (11): `schemaVersion` `"1.0"`, `schemaVersion` `"1.4"`, missing `pageIds`, fewer than
    2 `pageIds`, duplicate `pageIds`, invalid `pageId` format, `pageId` present, `groupId` present,
    unknown top-level property, pre-1.5 `remove_page` emitting `"1.5"`, and pre-1.5 `set_page_title`
    emitting `"1.5"`.
- `contracts/README.md`, `docs/architecture.md`, `docs/adr/README.md` and `docs/glossary.md` list
  `canvas-ops` `1.5` and `reorder_pages`.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Pairwise `move_page(pageId, newIndex)` op | Reordering via index shifts is fragile under partial replay or concurrent edits; a full `pageIds` permutation makes every state unambiguous and makes the exact inverse trivial to compute. |
| Reuse `update_page` or mutate `create_page.page.index` | `create_page` only creates new pages, and changing one page's index leaves sibling indices ambiguous without a multi-op group. |
| Non-undoable `reorder_pages` (like `set_board_title`) | Page reordering happens inside the board screen right beside page add/delete and title edits; teachers expect Undo to revert an accidental Move up / Move down tap. |
| Allow `groupId` on `reorder_pages` in `1.5` | ADR 0008 pins grouped page-level ops to `"1.1"`; reordering is a single atomic board-level step with no multi-op gesture today. |
| Let pre-1.5 ops emit `"1.5"` | Writers emit the lowest version describing each op; keeping pre-1.5 ops on `"1.0"`–`"1.4"` preserves backwards compatibility. |

## References

- [Teaching elements and page ordering spec](../specs/teaching-elements-and-page-order.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0009: Board-level ops, canvas-ops 1.2 and deleting a board](0009-board-level-ops-and-board-delete.md)
- [ADR 0011: `set_page_background` and `canvas-ops` 1.3](0011-set-page-background-and-canvas-ops-1-3.md)
- [ADR 0012: `set_page_title` and `canvas-ops` 1.4](0012-set-page-title-and-canvas-ops-1-4.md)
- [contracts/README.md](../../contracts/README.md)
