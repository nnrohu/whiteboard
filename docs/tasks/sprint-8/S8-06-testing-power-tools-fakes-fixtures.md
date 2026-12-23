# S8-06: testing: backup fakes and `PowerToolsFixtures`

## Goal
Add `FakeBoardBackupExporter`, `FakeBoardBackupImporter`, and deterministic `PowerToolsFixtures` covering `duplicate_page`, `clear_page`, `reorder_elements` (`1.6`) undo/redo, and corrupt ZIP test inputs.

## Assigned role
A7 QA

## Paths
- `core/testing/`

## Acceptance criteria
- [ ] All fixtures validate against `canvas-ops` `1.6`
- [ ] `:core:testing:check :contracts:test :architecture-tests:test` pass
