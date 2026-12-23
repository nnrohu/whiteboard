# S7-03: model: `ReorderPages` (`1.5`), mixed lasso hit-test and resize math

## Goal
Add `CanvasOp.ReorderPages` (`1.5`) and extend pure-Kotlin hit-test/transform helpers across strokes, shapes, text and images including corner resize scaling.

## Assigned role
A2 Canvas and ink

## Paths
- `core/model/src/main/`, `core/model/src/test/`, `core/model/README.md`
- `core/data/src/main/.../RoomBoardRepository.kt` (exhaustive `when` branch)

## Acceptance criteria
- [ ] `CanvasOp.ReorderPages` validates permutation, supports undo/redo (`InverseSpec`, `UndoRedoHistory`), and enables `"1.5"` in `MODEL_SCHEMA_VERSIONS`
- [ ] `LassoHitTest` selects strokes plus intersecting/enclosed shapes, text and images
- [ ] `ElementTransform` supports move, duplicate offset and corner resize (aspect-locked for images, min `24 x 24`, clamped to `[0, 1600] x [0, 900]`)
- [ ] `:core:model:check :contracts:test :core:data:testDebugUnitTest :architecture-tests:test` pass
