# core:model

**Owner:** A2 Canvas and ink · **Layer:** Domain (pure Kotlin)

## Purpose
The scene graph (`Board`, `Page`, `Element`, `Stroke`), `CanvasOp` envelope matching `contracts/canvas-ops.schema.json` (1.0 and 1.1 with optional `groupId`, ADR 0008), deterministic op-log reducer (`BoardReducer`), group-level two-stack undo/redo history and atomic write validator (`UndoRedoHistory`), typed identifiers, pure-Kotlin ULID generation, and strict JSON serialisation (`CanvasOpJson`).

## Public API
The whole module is public API (exempt from the `api` package rule). Package: `com.chalkmate.core.model`.

| Type | What it does |
| --- | --- |
| `Board`, `Page`, `PageBackground`, `PageSpec` | Immutable scene graph containers, 1600 x 900 page constants and `create_page` payload |
| `BoardReducer` | Deterministic op-log reducer (`reduce` / `Session`) implementing ADR 0006 stacking and page-index rules |
| `UndoRedoHistory` | Reconstructs ADR 0006/0008 group undo/redo stacks (`PendingGroup`, `undoGroups`/`redoGroups`, `nextUndoGroup`/`nextRedoGroup`, incremental `Session`), builds reverse-order inverse ops, and validates single or batched writes (`validateAppend`/`validateAppendAll`) |
| `Element`, `Stroke`, `ElementChanges`, `ElementStyle`, `TextStyle`, `ShapeStyle` | Sealed `Element` hierarchy (`stroke`, `text`, `shape`, `equation`, `image`), `Stroke` alias, styles and partial updates |
| `StrokeSplitter` | Splits strokes over 10,000 points into schema-valid parts with shared boundaries, rebased `t = 0`, and per-part bounds |
| `Bounds`, `StrokePoint`, `Brush`, `BrushFamily`, `TextFont`, `ShapeKind` | Page-unit geometry, sampled points, brush and typography definitions |
| `Author`, `SystemReason` | Operation author (`teacher`, `ai`, `system`) matching `canvas-ops` 1.0/1.1 |
| `CanvasOp` | Sealed operation envelope (`AddElement`, `UpdateElement`, `RemoveElement`, `CreatePage`, `RemovePage`) with optional `groupId` and `schemaVersionFor(groupId)` (`1.0` without `groupId`, `1.1` with `groupId`) |
| `CanvasOpJson` | Canonical JSON codec (`encodeOp`/`decodeOp`, `encodeOps`/`decodeOps`, `encodeElement`/`decodeElement`, `encodeBoard`/`decodeBoard`) |
| `OpId`, `BoardId`, `PageId`, `ElementId`, `GroupId`, `UserId`, `RunId`, `AssetId`, `ColorToken` | Schema-validated inline identifier and design-token wrappers |
| `Ulid`, `UlidGenerator` | Pure-Kotlin Crockford Base32 ULID encoder (`kotlin.time.Clock` + `kotlin.random.Random`) |

## Allowed dependencies
Nothing app-specific (pure Kotlin stdlib + `kotlinx.serialization`). See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build (`ARCH-002`, `checkModuleDependencies`).

## How to test
- Unit tests: `./gradlew :core:model:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
