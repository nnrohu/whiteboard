# S6-05: model: `SetPageTitle` (`1.4`), polygon hit-test and stroke translation

## Goal
Implement `CanvasOp.SetPageTitle` (`1.4`), pure-Kotlin lasso point-in-polygon/segment hit-testing and page-clamped stroke translation in `core:model`.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [LS1](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS2](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS4](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PT1](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), Q1, Q2, Q7

## Depends on
[S6-01](S6-01-set-page-title-op-adr-0012.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md)

## Paths
- `core/model/src/main/`, `core/model/src/test/`, `core/model/README.md`
- `core/data/src/main/.../RoomBoardRepository.kt` (exhaustive `when` branch if required by compiler)

## In scope / out of scope
- In: `CanvasOp.SetPageTitle` (`schemaVersion = "1.4"`, nullable `title`), `BoardReducer`, `InverseSpec`, `UndoRedoHistory`, `CanvasOpJson`, `MODEL_SCHEMA_VERSIONS` updated with `"1.4"`
- In: pure-Kotlin `LassoHitTest` (point-in-polygon + segment intersection) and `StrokeTransform` (combined selection bounds, page-clamped `(dx, dy)` translation for `update_element`, duplicate offset `+24, +24`)
- In: unit tests covering replay, undo/redo, clear title, clamping and edge cases
- Out: `core:ink` overlays and UI (`S6-06`, `S6-07`)

## Contracts touched
Implements `set_page_title` (`1.4`); reuses `update_element` (`1.0`/`1.1`).

## Acceptance criteria
- [ ] `core:model` remains pure Kotlin and `FastStrokeOpDecoder` stays scoped to `"1.0"` stroke ops
- [ ] All `1.4` fixtures validate and round-trip in `core:model` and `:contracts:test`
- [ ] `./gradlew :core:model:check :contracts:test :architecture-tests:test` passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines (split if needed).
