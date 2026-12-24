# S11-03: data/testing: persist `SessionSettings.boardTags` in `SettingsDataStore` and add fixtures/fakes

## Goal
Persist and migrate `SessionSettings.boardTags` cleanly in `SettingsDataStore` (zero Room migration) and add tag/shape fixtures in `core:testing`.

## Assigned role
A6 Data & sync / A7 QA

## Paths
- `core/data/`, `core/testing/`

## Acceptance criteria
- [ ] Unit + instrumented tests verify `boardTags` round-trip, malformed entry resilience, and deletion pruning
- [ ] `:core:data:check :core:testing:check :architecture-tests:test` pass
