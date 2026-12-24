# S10-03: testing: `FakePdfPageImporter`, `FakeElementClipboard`, and fixtures

## Goal
Add deterministic fakes (`FakePdfPageImporter` with call tracking, truncation metadata, failure injection, and hold/release gate; `InMemoryElementClipboard` / fixture helpers) in `core:testing`.

## Assigned role
A7 QA

## Paths
- `core/testing/`

## Acceptance criteria
- [ ] Fakes record calls, inject failures, and reset cleanly
- [ ] `:core:testing:check :architecture-tests:test` pass
