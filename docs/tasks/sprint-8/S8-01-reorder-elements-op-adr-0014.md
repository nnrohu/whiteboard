# S8-01: contracts: `reorder_elements` op (`canvas-ops` 1.6) and ADR 0014

## Goal
Bump `contracts/canvas-ops.schema.json` from `1.5` to `1.6`, accept undoable page-level `reorder_elements` (`pageId`, `elementIds` permutation `minItems=2`, optional `revertsOpId`, no `groupId`), and add accepted ADR 0014 + valid/invalid fixtures.

## Assigned role
A0 Architect

## Paths
- `contracts/`, `docs/adr/`, `docs/architecture.md`, `docs/glossary.md`

## Acceptance criteria
- [ ] Pre-1.6 ops reject `schemaVersion = "1.6"`; `reorder_elements` requires `schemaVersion = "1.6"` and `pageId`
- [ ] Valid and invalid fixtures cover all `reorder_elements` rules
- [ ] `:contracts:test` and `:architecture-tests:test` pass
