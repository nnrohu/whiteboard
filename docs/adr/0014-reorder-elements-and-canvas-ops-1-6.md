# 0014: `reorder_elements` and `canvas-ops` 1.6

- Status: Accepted
- Date: 2026-12-24
- Deciders: product owner, A0, A2 (A7 for the tests)

## Context

Sprint 8 lets teachers layer annotations on a page with `"Bring to front"` and `"Send to back"`
actions inside the lasso selection bar, with single-step undo/redo and full persistence across
force-stop and `.chalkmate` backup/import
([offline classroom power tools spec](../specs/offline-classroom-power-tools.md)).

- `contracts/canvas-ops.schema.json` (`1.5`) can add, update and remove elements (`add_element`,
  `update_element`, `remove_element`) and reorder pages (`reorder_pages`), but has no op to change
  the stacking order (z-order) of existing elements on a page.
- [ADR 0002](0002-canvas-ops-as-single-write-path.md) requires every change to a board to travel as
  a `CanvasOp` appended to the op log.
- [ADR 0008](0008-op-groups-and-canvas-ops-1-1.md) pins grouped page-level ops to `"1.1"` and says
  writers emit the lowest `schemaVersion` that describes each op.
- [ADR 0013](0013-reorder-pages-and-canvas-ops-1-5.md) established the full-permutation pattern for
  reordering (`reorder_pages` with `minItems: 2`, `uniqueItems: true`, optional `revertsOpId`, no
  `groupId`). Applying the same pattern to a page's elements keeps z-order deterministic across
  Board, Present, PDF, PNG, undo/redo and backup replay.

## Decision

### 1. `canvas-ops` 1.6: `reorder_elements`

- **Version:** the schema accepts `schemaVersion` `"1.0"`, `"1.1"`, `"1.2"`, `"1.3"`, `"1.4"`,
  `"1.5"` and `"1.6"`. This is a backwards-compatible minor version adding one page-level op type.
- **Lowest version rule:** pre-1.6 ops keep emitting their lowest valid version:
  - `add_element`, `update_element`, `remove_element`, `create_page` and `remove_page` emit
    `"1.0"`, or `"1.1"` with a `groupId` (never `"1.2"`, `"1.3"`, `"1.4"`, `"1.5"` or `"1.6"`);
  - `set_board_title` emits `"1.2"`;
  - `set_page_background` emits `"1.3"`;
  - `set_page_title` emits `"1.4"`;
  - `reorder_pages` emits `"1.5"`;
  - only `reorder_elements` emits `"1.6"`.
- **Payload:**
  - `pageId` (required): page-level op identifying the page whose elements are reordered.
  - `elementIds` (required): array of `$defs/elementId` with `minItems: 2` and
    `uniqueItems: true`, representing the complete ordered list of the page's live elements from
    back (drawn first) to front (drawn last) after reordering.
  - `groupId` (forbidden): single ungrouped op only in `1.6`.
  - `revertsOpId` (optional): allowed for undo and redo.
- **Readers:** a reader that knows only `1.5` rejects `reorder_elements`, as the schema is strict.
  In the app, `core:model` adds `"1.6"` in `S8-03` before any writer emits it.

### 2. Cross-op invariants, reducer and undo/redo rules

Because JSON Schema validates one op at a time, `core:model` and `core:data` enforce these rules
across the op log:

- **Exact permutation:** `pageId` must refer to a live page, and `elementIds` must contain the
  exact same set of ids as that page's live elements at the point the op is applied (no missing
  elements, no unknown or removed elements, no duplicates).
- **Reducer:** applying `reorder_elements` reorders the page's live `elements` list (back to
  front) to match `elementIds`, keeping every element's fields intact.
- **Undo / redo:** a teacher `reorder_elements` pushes onto the undo stack with an inverse
  `reorder_elements` holding the previous live `elementIds` order (and clears the redo stack).
  Undoing emits `reorder_elements` with `revertsOpId` pointing at the reordered op and restores
  the prior z-order; redoing emits `reorder_elements` with `revertsOpId` pointing at the undo op
  and reapplies the new z-order.
- **Relative order & no-op suppression:** `"Bring to front"` moves selected elements to the end
  preserving their relative order; `"Send to back"` moves them to the start preserving their
  relative order. Use-case code skips appending an op when `elementIds` already matches the
  current live order.
- **No Room migration:** `canvas_ops` stores JSON payloads keyed by `page_id`, so
  `reorder_elements` requires zero Room schema migration.

## Consequences

- Layering annotations offline persists in the op log, replays deterministically after force-stop
  and backup import, renders identically across Board, Present, PDF and PNG, and works cleanly
  with single-step undo/redo.
- `core:model` (`S8-03`) adds `CanvasOp.ReorderElements` (`schemaVersion = "1.6"`), updates
  `BoardReducer`, `InverseSpec`, `UndoRedoHistory` and `CanvasOpJson`, and adds `"1.6"` to
  `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS`. Until `S8-03`, `core:model` skips the new `1.6`
  valid fixtures cleanly.
- `FastStrokeOpDecoder` remains scoped strictly to canonical `"1.0"` `add_element` stroke JSON and
  is unaffected.
- `:contracts:test` covers the new schema rules with:
  - valid (3): reordering 2 elements, reordering 3 elements, and an undo op with `revertsOpId`;
  - invalid (11): `schemaVersion` `"1.0"`, `schemaVersion` `"1.5"`, missing `pageId`, missing
    `elementIds`, fewer than 2 `elementIds`, duplicate `elementIds`, invalid `elementId` format,
    `groupId` present, unknown top-level property, pre-1.6 `remove_page` emitting `"1.6"`, and
    pre-1.6 `set_page_title` emitting `"1.6"`.
- `contracts/README.md`, `docs/architecture.md`, `docs/adr/README.md` and `docs/glossary.md` list
  `canvas-ops` `1.6` and `reorder_elements`.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Remove and re-add elements to move them to front/back | Emits huge multi-op groups duplicating full stroke point payloads and risks bloating the op log and `.chalkmate` backups. |
| Add a numeric `zIndex` field on `Element` | Sparse or floating-point z-indices collide, require rebalancing, and complicate undo/redo compared to an explicit permutation of live element ids. |
| Pairwise `move_element(elementId, index)` op | Index shifts are fragile under partial replay; a full `elementIds` permutation makes every state unambiguous and makes the exact inverse trivial to compute, matching ADR 0013. |
| Allow `groupId` on `reorder_elements` in `1.6` | ADR 0008 pins grouped page-level ops to `"1.1"`; reordering is a single atomic step with no multi-op gesture today. |
| Let pre-1.6 ops emit `"1.6"` | Writers emit the lowest version describing each op; keeping pre-1.6 ops on `"1.0"`–`"1.5"` preserves backwards compatibility. |

## References

- [Offline classroom power tools spec](../specs/offline-classroom-power-tools.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0011: `set_page_background` and `canvas-ops` 1.3](0011-set-page-background-and-canvas-ops-1-3.md)
- [ADR 0012: `set_page_title` and `canvas-ops` 1.4](0012-set-page-title-and-canvas-ops-1-4.md)
- [ADR 0013: `reorder_pages` and `canvas-ops` 1.5](0013-reorder-pages-and-canvas-ops-1-5.md)
- [contracts/README.md](../../contracts/README.md)
