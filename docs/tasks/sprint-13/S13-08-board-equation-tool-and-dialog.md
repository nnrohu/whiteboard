# S13-08: board: Equation toolbar tool, LaTeX editor dialog, preview, and lasso Edit

## Goal
Add `"Equation"` (`ChalkmateIcons.Equation`, `>= 48×48 dp`) to `BoardToolbar`, build an accessible Equation create/edit dialog (`LaTeX` input `1..5000`, live formatted preview, quick-insert chip row, colour & size pickers), and enable `LassoSelectionBar` `"Edit"` for single selected `Element.Equation` with single-step `Undo`/`Redo`.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] All controls `>= 48×48 dp`, TalkBack labeled, Compose a11y clean in light and dark themes
- [ ] Unit tests cover create, edit, validation, move/resize/copy/paste/delete, and single-step undo/redo
- [ ] Light/dark Roborazzi screenshots visually inspected and `./gradlew :feature:board:check :feature:board:verifyRoborazziDebug :app:check :architecture-tests:test` pass
