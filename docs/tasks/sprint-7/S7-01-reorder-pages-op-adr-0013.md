# S7-01: contracts: `reorder_pages` op (`canvas-ops` 1.5) and ADR 0013

## Goal
Define the `canvas-ops` `1.5` undoable board-level `reorder_pages` op and record why it differs from non-undoable `set_board_title` (`1.2`).

## Assigned role
A0 Architect

## Paths
- `contracts/canvas-ops.schema.json`, `contracts/fixtures/canvas-ops/`, `contracts/README.md`
- `docs/adr/0013-*.md`, `docs/adr/README.md`, `docs/architecture.md`, `docs/glossary.md`

## Acceptance criteria
- [ ] Schema accepts `1.0`–`1.5`, requires `pageIds` (`minItems = 2`, `uniqueItems = true`), forbids `pageId` and `groupId`, allows optional `revertsOpId`, and rejects pre-1.5 ops emitting `"1.5"`
- [ ] ADR 0013 Accepted with alternatives; valid + invalid fixtures pass `:contracts:test`
- [ ] `:core:model:test` skips `1.5` fixtures cleanly until `S7-03`
