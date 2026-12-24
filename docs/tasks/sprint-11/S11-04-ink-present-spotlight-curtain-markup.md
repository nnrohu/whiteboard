# S11-04: ink: Spotlight, Screen Curtain, and ephemeral Quick Markup overlays in `InkPresentSurface`

## Goal
Extend `InkPresentSurface` with optional ephemeral Spotlight (fixed `180` page-unit draggable focus cutout), top-down draggable Screen Curtain shade, and temporary freehand Quick Markup ink (`colors.board.laser`, zero `CanvasOp` writes, cleared on page change or token reset).

## Assigned role
A2 Canvas & ink

## Paths
- `core/ink/`

## Acceptance criteria
- [ ] Zero `CanvasOp` writes; idle frame callbacks remain zero
- [ ] Instrumented tests verify rendering/bounds/clearing behavior
- [ ] `:core:ink:check :architecture-tests:test` pass
