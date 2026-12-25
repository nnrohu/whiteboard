# S13-07: settings & board: surface cold ML Kit `Checking…` state

## Goal
Render `HandwritingModelState.Checking` as `"Checking…"` (subtle progress indicator, button disabled) in `SettingsHandwritingSection` and show a polite `"Checking language model…"` pill in `feature:board` when a conversion check takes longer than `300 ms`.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/settings/`, `feature/board/`

## Acceptance criteria
- [ ] Zero clipped labels; light/dark Compose a11y checks pass
- [ ] Unit tests cover delayed lookup pill visibility & clearing plus Settings `Checking` rendering
- [ ] `./gradlew :feature:settings:check :feature:settings:verifyRoborazziDebug :feature:board:check :feature:board:verifyRoborazziDebug :architecture-tests:test` pass
