# S12-04: data/testing: persist `handwritingLanguage` and add fakes/fixtures

## Goal
Persist `SessionSettings.handwritingLanguage` (`handwriting_language_v1`, defaulting to `"en"` and sanitizing unknown codes) in `DataStoreSessionSettingsRepository`, and add `FakeStrokeRecognizer`, `FakeHandwritingModelManager`, and EN/HI handwriting stroke fixtures in `core:testing`.

## Assigned role
A6 Data & sync / A7 QA

## Paths
- `core/data/`, `core/testing/`

## Acceptance criteria
- [ ] Zero Room schema migration; unit + instrumented DataStore round-trip tests pass
- [ ] `:core:data:check :core:testing:check :architecture-tests:test` pass
