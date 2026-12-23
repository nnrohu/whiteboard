# S6-06: ink: read-only Present surface, laser trail, lasso overlay and `InkPngExporter`

## Goal
Provide read-only `InkPresentSurface` with an ephemeral fading laser trail, lasso drawing/drag-preview overlay support for `InkDrawingSurface`, and single-page `InkPngExporter`.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PR3](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [PR4](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [LS1](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS2](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PNG1](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2), Q3

## Depends on
[S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-05](S6-05-model-page-title-and-lasso-ops.md)

## Paths
- `core/ink/src/main/`, `core/ink/src/test/`, `core/ink/src/androidTest/`, `core/ink/README.md`

## In scope / out of scope
- In (recommended split into 2–3 small PRs under ~400 lines each):
  - Part 1: read-only `InkPresentSurface` reusing `DryPageBitmapCache`/background/highlighter compositing + ephemeral fading laser pointer trail (~1.5 s decay, view state only, cleared on page change)
  - Part 2: `LassoOverlay` (freehand polygon path, dashed selection box, live draw-phase drag translation preview without rebuilding meshes per frame)
  - Part 3: `InkPngExporter` rendering one `1600 x 900` light-paper `ARGB_8888` page atomically via `.tmp -> .png`
- In: unit and `connectedDebugAndroidTest` coverage on `SM-M526B` (pixel checks for laser, lasso preview, PNG output dimensions and highlighter fidelity)
- Out: `FileProvider`, `feature:present`, `feature:board` and `feature:share` UI

## Contracts touched
None

## Acceptance criteria
- [ ] Laser trail produces zero `CanvasOp`s and clears immediately on page change or exit
- [ ] Dragging a selection translates preview in draw phase (zero Room writes / recomposition per move frame)
- [ ] `InkPngExporter` writes a valid `1600 x 900` PNG with light paper and matching page background
- [ ] `:core:ink:check` and `:core:ink:connectedDebugAndroidTest` pass on `SM-M526B`

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Each PR under ~400 changed lines.
