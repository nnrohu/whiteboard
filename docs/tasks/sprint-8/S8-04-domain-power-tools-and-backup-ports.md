# S8-04: domain: duplicate/clear page, reorder elements, width settings, backup ports

## Goal
Add `DuplicatePageUseCase`, `ClearPageUseCase`, `ReorderElementsUseCase`, `BoardSortOrder`, thickness presets on `SessionSettings`, and pure-Kotlin `BoardBackupExporter` / `BoardBackupImporter` interfaces.

## Assigned role
A0 Architect

## Paths
- `core/domain/`

## Acceptance criteria
- [ ] `core:domain` remains pure Kotlin (no Android/ZIP imports)
- [ ] Duplicate page clones elements reusing `AssetId` inside one `1.1` group; clear page removes top-down in one `1.1` group
- [ ] `:core:domain:check :architecture-tests:test` pass
