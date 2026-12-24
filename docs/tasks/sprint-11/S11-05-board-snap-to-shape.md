# S11-05: board: `"Snap to shape"` action in `LassoSelectionBar` with polite announcements

## Goal
Wire `SnapSelectionToShapeUseCase` into `feature:board`, showing a `48 x 48 dp` `"Snap to shape"` button inside `LassoSelectionBar` when a single `Element.Stroke` is selected, with polite `"Snapped to <shape>"` / `"Couldn't recognize a shape"` announcements and light/dark screenshots.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] `>= 48 x 48 dp` target; unit, Compose a11y, and Roborazzi tests pass
- [ ] `:feature:board:check :feature:board:verifyRoborazziDebug :architecture-tests:test :app:lintDebug` pass
