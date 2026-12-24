# S12-06: settings: handwriting language picker, model download/delete, and privacy notice

## Goal
Add a `"Handwriting recognition"` section in `feature:settings` with `English` (`en`) / `Hindi (Devanagari)` (`hi`) selection, per-language model state + explicit `Download (~20 MB)` / `Delete` controls (`>= 48×48 dp`), error/retry state, and a clear privacy notice disclosing on-device inference and Google ML Kit SDK diagnostic metrics.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/settings/`

## Acceptance criteria
- [ ] Zero auto-download; every action `>= 48×48 dp` with TalkBack labels
- [ ] Unit, Compose a11y, and light/dark Roborazzi screenshots pass
- [ ] `:feature:settings:check :feature:settings:verifyRoborazziDebug :architecture-tests:test :app:lintDebug` pass
