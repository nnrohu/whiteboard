# core:model

**Owner:** A2 Canvas and ink · **Layer:** Domain (pure Kotlin)

## Purpose
The scene graph (`Board`, `Page`, `Element`, `Stroke`), `CanvasOp` envelope matching `contracts/canvas-ops.schema.json` (1.0–1.6, including `groupId` per ADR 0008, `set_board_title` per ADR 0009, `set_page_background` per ADR 0011, `set_page_title` per ADR 0012, `reorder_pages` per ADR 0013, and `reorder_elements` per ADR 0014), deterministic op-log reducer (`BoardReducer`), group-level two-stack undo/redo history and atomic write validator (`UndoRedoHistory`), lasso geometry helpers (`LassoHitTest`, `StrokeTransform`, `ElementTransform`), stroke width presets (`PenWidthPreset`, `HighlighterWidthPreset`), typed identifiers, pure-Kotlin ULID generation, and strict JSON serialisation (`CanvasOpJson`).

## Public API
The whole module is public API (exempt from the `api` package rule). Package: `com.chalkmate.core.model`.

| Type | What it does |
| --- | --- |
| `Board`, `Page`, `PageBackground`, `PageSpec` | Immutable scene graph containers (`Board.title` for `canvas-ops` 1.2), 1600 x 900 page constants and `create_page` payload |
| `BoardReducer` | Deterministic op-log reducer (`reduce` / `Session`) implementing ADR 0006/0009 stacking, page-index, and board-title rules |
| `UndoRedoHistory` | Reconstructs ADR 0006/0008/0009 group undo/redo stacks (skipping board-level ops), builds reverse-order inverse ops, and validates single or batched writes (`validateAppend`/`validateAppendAll`) |
| `Element`, `Stroke`, `ElementChanges`, `ElementStyle`, `TextStyle`, `ShapeStyle`, `EquationFormatter` | Sealed `Element` hierarchy (`stroke`, `text`, `shape`, `equation`, `image`), `Stroke` alias, styles, partial updates, and pure-Kotlin classroom LaTeX formatter (`EQ1`) |
| `StrokeSplitter` | Splits strokes over 10,000 points into schema-valid parts with shared boundaries, rebased `t = 0`, and per-part bounds |
| `LassoHitTest` | Pure-Kotlin closed-polygon hit-testing (`selectStrokes` for strokes only; `selectElements` for strokes, shapes, text, images and equations) |
| `StrokeTransform`, `ElementTransform`, `ElementRotation`, `ResizeCorner`, `PageDelta` | Selection union bounds, page-clamped translation deltas, mixed-element move/duplicate, edge-aware duplicate offset (`+24, +24`), corner resize scaling (aspect-locked for images, min `24 x 24`, clamped to `[0, 1600] x [0, 900]`), and rotation angle/point/corner helpers (`RT1`) |
| `Bounds`, `StrokePoint`, `Brush`, `BrushFamily`, `TextFont`, `ShapeKind` | Page-unit geometry, sampled points, brush and typography definitions |
| `Author`, `SystemReason` | Operation author (`teacher`, `ai`, `system`) matching `canvas-ops` 1.0–1.6 |
| `PenWidthPreset`, `HighlighterWidthPreset` | Approved page-unit stroke width presets for pen (`2.5`, `4.5`, `9.0`) and highlighter (`16.0`, `28.0`, `44.0`) |
| `CanvasOp` | Sealed operation envelope (`AddElement`, `UpdateElement`, `RemoveElement`, `CreatePage`, `RemovePage`, `SetBoardTitle`, `SetPageBackground`, `SetPageTitle`, `ReorderPages`, `ReorderElements`) with `BOARD_TITLE_MAX_CODE_POINTS`, `MIN_REORDER_PAGES`, `MIN_REORDER_ELEMENTS`, `requireValidBoardTitle`, optional `groupId`, and `schemaVersionFor(groupId)` (`1.0` without `groupId`, `1.1` with `groupId`, `1.2` for `set_board_title`, `1.3` for `set_page_background`, `1.4` for `set_page_title`, `1.5` for `reorder_pages`, `1.6` for `reorder_elements`) |
| `CanvasOpJson` | Canonical JSON codec (`encodeOp`/`decodeOp`, `encodeOps`/`decodeOps`, `encodeElement`/`decodeElement`, `encodeBoard`/`decodeBoard`) |
| `OpId`, `BoardId`, `PageId`, `ElementId`, `GroupId`, `UserId`, `RunId`, `AssetId`, `ColorToken` | Schema-validated inline identifier and design-token wrappers |
| `Ulid`, `UlidGenerator` | Pure-Kotlin Crockford Base32 ULID encoder (`kotlin.time.Clock` + `kotlin.random.Random`) |

## Allowed dependencies
Nothing app-specific (pure Kotlin stdlib + `kotlinx.serialization`). See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build (`ARCH-002`, `checkModuleDependencies`).

## How to test
- Unit tests: `./gradlew :core:model:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
