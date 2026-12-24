# S12-07: board: `"Convert to text"` lasso action with Settings prompt and announcements

## Goal
Add `"Convert to text"` (`ChalkmateIcons.HandwritingToText`, `>= 48×48 dp`) inside `LassoSelectionBar` when `>= 1` pure-stroke elements are selected; wire `RecognizeStrokesToTextUseCase` + `app` navigation callback to `Settings` when the active language model is not downloaded; announce `"Converted to text"` / `"Couldn't recognize handwriting"` / missing-model prompt politely.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`, `app/src/main/kotlin/com/chalkmate/app/navigation/` (if Settings shortcut lambda needs wiring)

## Acceptance criteria
- [ ] Hidden on non-stroke or mixed selections; single-step `Undo` restores exact strokes
- [ ] Unit, Compose a11y, and light/dark Roborazzi screenshots pass
- [ ] `:feature:board:check :feature:board:verifyRoborazziDebug :app:check :architecture-tests:test` pass
