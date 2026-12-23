# S7-07: ink: shape/text/image renderers (board/present/PDF/PNG) + resize handles

## Goal
Render `Element.Shape`, `Element.Text` and `Element.Image` identically across Board, Present, PDF and PNG, and add draw-phase shape preview and corner resize handles.

## Assigned role
A2 Canvas and ink

## Paths
- `core/ink/src/main/`, `core/ink/src/test/`, `core/ink/src/androidTest/`, `core/ink/README.md`

## Acceptance criteria
- [ ] Split into clean PRs under ~450 lines each (Part 1: element renderers across dry cache, Present, PDF and PNG with missing-image placeholder; Part 2: shape drag preview + lasso corner resize handles in draw phase)
- [ ] Preserves API < 26 bitmap cap (`#179`) and highlighter compositing (`ADR 0007`)
- [ ] `:core:ink:check :core:ink:connectedDebugAndroidTest` pass on `SM-M526B`
