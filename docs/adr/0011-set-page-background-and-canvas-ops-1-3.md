# 0011: `set_page_background` and `canvas-ops` 1.3

- Status: Accepted
- Date: 2026-12-22
- Deciders: product owner, A0, A2 (A7 for the tests)

## Context

Sprint 5 adds selectable page backgrounds (`plain`, `ruled`, `grid`, `dots`) to Chalkmate
([classroom-essentials spec](../specs/classroom-essentials.md)).

- `contracts/canvas-ops.schema.json` (`1.2`) already defines the four `PageBackground` values,
  **only on `create_page`**. There is no op to change the background of an existing page.
- [ADR 0002](0002-canvas-ops-as-single-write-path.md) requires every change to a board to travel as
  a `CanvasOp` appended to the op log.
- [ADR 0008](0008-op-groups-and-canvas-ops-1-1.md) pins grouped page-level ops to `"1.1"` and says
  writers emit the lowest `schemaVersion` that describes each op.
- [ADR 0009](0009-board-level-ops-and-board-delete.md) pins board-level ops (`set_board_title`) to
  `"1.2"`.
- Teachers expect to switch an open plain page to ruled, grid or dots mid-lesson without deleting
  and recreating the page, and to undo an accidental background change.

## Decision

### 1. `canvas-ops` 1.3: `set_page_background`

- **Version:** the schema accepts `schemaVersion` `"1.0"`, `"1.1"`, `"1.2"` and `"1.3"`. This is a
  backwards-compatible minor version adding one page-level op type.
- **Lowest version rule:** pre-1.3 page-level ops (`add_element`, `update_element`,
  `remove_element`, `create_page`, `remove_page`) keep emitting `"1.0"`, or `"1.1"` with a
  `groupId`; they never emit `"1.2"` or `"1.3"`. Board-level ops (`set_board_title`) keep emitting
  `"1.2"`. `set_page_background` must emit `"1.3"`.
- **Payload:**
  - `pageId` (required): existing page on the board.
  - `background` (required): `$defs/pageBackground` (`"plain"`, `"ruled"`, `"grid"` or `"dots"`),
    shared with `create_page`.
  - `revertsOpId` (optional): allowed for undo and redo.
  - `groupId` (forbidden): single ungrouped op only in `1.3`.
- **Readers:** a reader that knows only `1.2` rejects `set_page_background`, as the schema is
  strict. In the app, `core:model` adds `"1.3"` in `S5-05` before any writer emits it.

### 2. Reducer and undo/redo rules

- **Reducer:** applying `set_page_background` to an existing page replaces its `background` while
  keeping its `index`, `title` and `elements` intact. Applying it to a missing or removed page is
  rejected.
- **Undo / redo:** a teacher `set_page_background` pushes onto the undo stack with an exact inverse
  `set_page_background` restoring the previous `background` (and clears redo, like other teacher
  page ops). Undoing restores the prior background and pushes the redo inverse; redoing reapplies it.
- **No-op suppression:** UI/use-case code skips appending when the requested `background` already
  matches the page's current `background`.
- **No Room migration:** `canvas_ops` stores JSON payloads indexed by `page_id`, so
  `PageOpReader` and `PageRevisionReader` include `set_page_background` automatically.
- **Cache invalidation:** `core:ink` folds `PageBackground` into `DryPageImageKey`,
  `computeDryPageFingerprint`, `DryPageCacheKey` and zoomed layer keys so a background change never
  reuses a cached image rendered with the previous paper pattern.

## Consequences

- Switching a page's background offline persists in the op log, replays deterministically after
  process death, survives future sync/export and works cleanly with undo/redo.
- `core:model` (`S5-05`) adds `CanvasOp.SetPageBackground` (`schemaVersion = "1.3"`), updates
  `BoardReducer`, `InverseSpec`, `UndoRedoHistory` and `CanvasOpJson`, and adds `"1.3"` to
  `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS`. Until `S5-05`, `core:model` skips the new `1.3`
  fixtures automatically.
- `FastStrokeOpDecoder` remains scoped strictly to canonical `"1.0"` `add_element` stroke JSON and
  is unaffected.
- `:contracts:test` covers the new schema rules with:
  - valid (4): `set_page_background` by a teacher (`ruled`), `grid`, `dots`, and an undo op with
    `revertsOpId` (`plain`);
  - invalid (7): `schemaVersion` `"1.0"`, `schemaVersion` `"1.2"`, missing `pageId`, missing
    `background`, invalid `background` (`"hex"`), `groupId` present, and a pre-1.3 page-level op
    (`remove_page`) emitting `"1.3"`.
- `contracts/README.md`, `docs/architecture.md`, `docs/adr/README.md` and `docs/glossary.md` list
  `canvas-ops` `1.3` and `set_page_background`.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Pick `background` only inside `create_page` (no schema change) | Forces a teacher to delete and recreate a page (losing ink) just to switch plain paper to ruled or grid mid-lesson. |
| Non-undoable `set_page_background` (like `set_board_title`) | A page background change happens on the board screen right beside drawing; teachers expect Undo to revert an accidental tap. |
| Allow `groupId` on `set_page_background` in `1.3` | ADR 0008 pins grouped ops to `"1.1"`; background changes are single taps with no multi-op gesture today. |
| Let pre-1.3 page-level ops emit `"1.3"` | Writers already emit the lowest version describing each op; keeping pre-1.3 ops on `"1.0"`/`"1.1"` preserves backwards compatibility. |

## References

- [Classroom essentials spec](../specs/classroom-essentials.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0009: Board-level ops, canvas-ops 1.2 and deleting a board](0009-board-level-ops-and-board-delete.md)
- [contracts/README.md](../../contracts/README.md)
