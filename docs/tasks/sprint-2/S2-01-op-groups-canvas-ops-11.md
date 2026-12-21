# S2-01: contracts: op groups and canvas-ops 1.1 (ADR 0008)

## Goal
Every reader of the op log finds the same gesture groups and the same undo and redo stacks.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [B1](../../specs/board-essentials-v2.md#before-builders-start), [G3](../../specs/board-essentials-v2.md#gesture-level-undo), [G6](../../specs/board-essentials-v2.md#gesture-level-undo), [G8](../../specs/board-essentials-v2.md#gesture-level-undo), [DP3](../../specs/board-essentials-v2.md#deleting-pages)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `docs/adr/0008-*.md`, `docs/adr/0006-*.md` (status only), `docs/adr/README.md`
- `contracts/canvas-ops.schema.json`, `contracts/fixtures/canvas-ops/`, `contracts/README.md`
- `docs/glossary.md`, `docs/architecture.md` (A10 approves)

## In scope / out of scope
- In: ADR 0008 superseding ADR 0006, restating its rules with groups
- In: Schema 1.1: optional `groupId` (ULID), `schemaVersion` 1.0 or 1.1, `groupId` requires 1.1
- In: Valid and invalid fixtures for the single-op rules
- Out: Code (S2-02 onwards)
- Out: Rules that span several ops in JSON Schema (they can't be expressed there)

## Contracts touched
canvas-ops 1.0 -> 1.1 (minor: one optional field), ADR 0008

## Acceptance criteria
- [ ] ADR 0008 is Accepted and listed in docs/adr/README.md and docs/architecture.md; ADR 0006 says Superseded by 0008
- [ ] `./gradlew :contracts:test` passes with new fixtures in both folders
- [ ] Glossary rows for undo and redo and for op groups match the ADR

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger. Done on branch `a0/s2-01-adr-0008-op-groups`; waiting for merge.
