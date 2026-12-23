# S8-03: model: `ReorderElements` (`1.6`), reducer/undo/redo, and width presets

## Goal
Add `CanvasOp.ReorderElements` (`schemaVersion = "1.6"`), `PenWidthPreset` / `HighlighterWidthPreset`, `BoardReducer` + `InverseSpec` + `UndoRedoHistory` + `CanvasOpJson` support, and enable `"1.6"` in `CanvasOpFixturesTest`.

## Assigned role
A2 Canvas and ink

## Paths
- `core/model/`, `core/data/src/main/.../RoomBoardRepository.kt` (exhaustive `when` branch only)

## Acceptance criteria
- [ ] Exact permutation check enforced on `reorder_elements`; undo/redo restores exact stacking order
- [ ] `:core:model:check :contracts:test :architecture-tests:test` pass with 0 skipped fixtures
