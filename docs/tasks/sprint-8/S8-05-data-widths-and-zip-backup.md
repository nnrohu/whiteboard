# S8-05: data: DataStore width presets and hardened `ZipBoardBackupService`

## Goal
Persist `penWidthPreset` / `highlighterWidthPreset` in DataStore and implement `.chalkmate` ZIP export/import (`manifest.json`, `ops.jsonl`, `assets/<assetId>.png`) with strict zip-slip, zip-bomb, PNG signature, `UndoRedoHistory`, and fresh-ID-remapping guards.

## Assigned role
A6 Data (mandatory A9 security review)

## Paths
- `core/data/`

## Acceptance criteria
- [ ] Rejects path traversal, unknown entries, `> 200` entries, `> 50 MB` uncompressed, `> 16 MB`/PNG, `> 50k` ops, and corrupt logs with zero partial DB/asset writes
- [ ] Import always mints fresh IDs and never overwrites an existing board
- [ ] `:core:data:check :architecture-tests:test` pass
