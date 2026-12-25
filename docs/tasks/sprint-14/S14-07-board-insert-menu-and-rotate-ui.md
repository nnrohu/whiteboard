# S14-07: `feature:board`: compact `"Insert"` menu and lasso rotate controls

## Goal
Group `Shapes`, `Text`, `Equation`, and `Insert image` behind an accessible `"Insert"` dropdown menu on compact widths (keeping flat icons on expanded tablets), and add `-15°`, `+15°`, `+90°`, and `Reset` rotation controls to `LassoSelectionBar` for single selected elements.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] Compact toolbar shows `"Insert"` (`>= 48 × 48 dp`) and keeps `Stylus only` and `Undo`/`Redo` directly accessible
- [ ] Single selected elements rotate cleanly with polite angle announcement and single-step Undo/Redo
- [ ] Unit, Compose a11y, and light/dark Roborazzi screenshot tests pass
