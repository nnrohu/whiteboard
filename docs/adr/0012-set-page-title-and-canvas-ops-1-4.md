# 0012: `set_page_title` and `canvas-ops` 1.4

- Status: Accepted
- Date: 2026-12-23
- Deciders: product owner, A0, A2 (A7 for the tests)

## Context

Sprint 6 adds editable page titles so teachers can label and navigate multi-page lessons from the
page-jump sheet and Present mode ([present-and-canvas-editing spec](../specs/present-and-canvas-editing.md)).

- `contracts/canvas-ops.schema.json` (`1.3`) allows an optional `title` (up to 200 characters)
  **only on `create_page`**. There is no op to edit or clear the title of an existing page.
- [ADR 0002](0002-canvas-ops-as-single-write-path.md) requires every change to a board to travel as
  a `CanvasOp` appended to the op log.
- [ADR 0008](0008-op-groups-and-canvas-ops-1-1.md) pins grouped page-level ops to `"1.1"` and says
  writers emit the lowest `schemaVersion` that describes each op.
- [ADR 0009](0009-board-level-ops-and-board-delete.md) pins board-level ops (`set_board_title`) to
  `"1.2"` and defines `$defs/boardTitle` as 1 to 80 Unicode code points, single-line, trimmed, with
  no control characters (`U+0000`–`U+001F`, `U+007F`) or line/paragraph separators
  (`U+2028`, `U+2029`).
- [ADR 0011](0011-set-page-background-and-canvas-ops-1-3.md) pins `set_page_background` to `"1.3"`.
- Teachers expect to rename or clear a page's title mid-lesson without deleting and recreating the
  page, and to undo an accidental title edit right from the board.

## Decision

### 1. `canvas-ops` 1.4: `set_page_title`

- **Version:** the schema accepts `schemaVersion` `"1.0"`, `"1.1"`, `"1.2"`, `"1.3"` and `"1.4"`.
  This is a backwards-compatible minor version adding one page-level op type.
- **Lowest version rule:** pre-1.4 ops keep emitting their lowest valid version:
  - `add_element`, `update_element`, `remove_element`, `create_page` and `remove_page` emit
    `"1.0"`, or `"1.1"` with a `groupId` (never `"1.2"`, `"1.3"` or `"1.4"`);
  - `set_board_title` emits `"1.2"`;
  - `set_page_background` emits `"1.3"`;
  - only `set_page_title` emits `"1.4"`.
- **Payload:**
  - `pageId` (required): existing page on the board.
  - `title` (required, nullable): `$defs/pageTitle`, which is either `null` (to clear the title)
    or `$defs/boardTitle` (`string`, 1 to 80 Unicode code points, single-line, trimmed, no control
    characters `U+0000`–`U+001F` / `U+007F`, no line/paragraph separators `U+2028` / `U+2029`).
  - `revertsOpId` (optional): allowed for undo and redo.
  - `groupId` (forbidden): single ungrouped op only in `1.4`.
- **`create_page.page.title` unchanged:** stays `type: "string", maxLength: 200` for backwards
  compatibility with `1.0`.
- **Readers:** a reader that knows only `1.3` rejects `set_page_title`, as the schema is strict.
  In the app, `core:model` adds `"1.4"` in `S6-05` before any writer emits it.

### 2. Reducer and undo/redo rules

- **Reducer:** applying `set_page_title` to an existing page replaces its `title` (setting a string
  or clearing to `null`) while keeping its `index`, `background` and `elements` intact. Applying it
  to a missing or removed page is rejected.
- **Undo / redo:** a teacher `set_page_title` pushes onto the undo stack with an exact inverse
  `set_page_title` restoring the previous `title` (including `null`), and clears the redo stack
  like other teacher page ops. Undoing restores the prior title and pushes the redo inverse; redoing
  reapplies it.
- **No-op suppression:** UI/use-case code trims user input (mapping blank input to `null`) and skips
  appending an op when the normalized title already matches the page's current `title`.
- **No Room migration:** `canvas_ops` stores JSON payloads indexed by `page_id`, so
  `PageOpReader` and `PageRevisionReader` include `set_page_title` automatically.

## Consequences

- Editing or clearing a page title offline persists in the op log, replays deterministically after
  process death, survives future sync/export and works cleanly with undo/redo.
- `core:model` (`S6-05`) adds `CanvasOp.SetPageTitle` (`schemaVersion = "1.4"`), updates
  `BoardReducer`, `InverseSpec`, `UndoRedoHistory` and `CanvasOpJson`, and adds `"1.4"` to
  `CanvasOpFixturesTest.MODEL_SCHEMA_VERSIONS`. Until `S6-05`, `core:model` skips the new `1.4`
  valid fixtures cleanly.
- `FastStrokeOpDecoder` remains scoped strictly to canonical `"1.0"` `add_element` stroke JSON and
  is unaffected.
- `:contracts:test` covers the new schema rules with:
  - valid (4): setting a title, an 80-code-point emoji title, clearing with `title: null`, and an
    undo op with `revertsOpId`;
  - invalid (11): `schemaVersion` `"1.0"`, `schemaVersion` `"1.3"`, missing `pageId`, missing
    `title`, empty string `""`, leading whitespace, newline, 81 characters, `groupId` present,
    pre-1.4 `set_page_background` emitting `"1.4"`, and pre-1.4 `remove_page` emitting `"1.4"`.
- `contracts/README.md`, `docs/architecture.md`, `docs/adr/README.md` and `docs/glossary.md` list
  `canvas-ops` `1.4` and `set_page_title`.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Allow up to 200 characters matching `create_page` | Longer titles wrap poorly in the page-jump sheet and Present page list; reusing `$defs/boardTitle` (80 Unicode code points, trimmed, single line) keeps board and page title rules uniform (ADR 0009). |
| Non-undoable `set_page_title` (like `set_board_title`) | Page titles are edited directly from the board screen alongside drawing and background changes; teachers expect Undo to revert an accidental rename or clear (matching ADR 0011). |
| Use empty string `""` instead of `null` to clear | `Page.title` is nullable in the scene graph and `""` blurs "untitled" with an invalid blank title; explicit `null` makes clearing unambiguous and lets `$defs/boardTitle` enforce `minLength: 1`. |
| Allow `groupId` on `set_page_title` in `1.4` | ADR 0008 pins grouped ops to `"1.1"`; editing a page title is a single dialog action with no multi-op gesture today. |
| Let pre-1.4 ops emit `"1.4"` | Writers already emit the lowest version describing each op; keeping pre-1.4 ops on `"1.0"`/`"1.1"`/`"1.2"`/`"1.3"` preserves backwards compatibility. |

## References

- [Present mode and canvas editing spec](../specs/present-and-canvas-editing.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0009: Board-level ops, canvas-ops 1.2 and deleting a board](0009-board-level-ops-and-board-delete.md)
- [ADR 0011: `set_page_background` and `canvas-ops` 1.3](0011-set-page-background-and-canvas-ops-1-3.md)
- [contracts/README.md](../../contracts/README.md)
