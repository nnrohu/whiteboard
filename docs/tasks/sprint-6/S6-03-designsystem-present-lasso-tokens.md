# S6-03: designsystem: laser, lasso, Present HUD tokens and shared icons

## Goal
Add light and dark design tokens for the laser pointer, lasso selection overlay and Present HUD, plus shared Material vector icons for Sprint 6 screens.

## Assigned role
A1 Design system

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PR3](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [LS1](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [X1](../../specs/present-and-canvas-editing.md#accessibility-x1), Q3
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
Product owner approval of [present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md) (Q3)

## Paths
- `core/designsystem/src/main/`, `core/designsystem/src/test/`, `core/designsystem/README.md`

## In scope / out of scope
- In: `board.laser` / `board.laserGlow`, `board.lassoStroke` / `board.lassoFill`, `board.selectionStroke` / `board.selectionFill` (light + dark, >= 3:1 non-text contrast against paper), `presentHudSurface` / stroke tokens, dimension tokens (lasso dash, laser stroke/decay, offset constants) and shared icons (`Present`, `Lasso`, `Duplicate`, `EditTitle`, `LaserPointer`, `ExportImage`, `Close`)
- In: contrast and token unit tests
- Out: feature UI or `core:ink` rendering

## Contracts touched
None

## Acceptance criteria
- [ ] All new tokens defined in both light and dark themes with contrast tests passing
- [ ] Zero raw colours or sizes introduced in feature modules
- [ ] `./gradlew :core:designsystem:check` passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines.
