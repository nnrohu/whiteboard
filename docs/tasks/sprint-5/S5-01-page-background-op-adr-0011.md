# S5-01: contracts: `set_page_background` op (`canvas-ops` 1.3) and ADR 0011

## Goal
Define the `canvas-ops` 1.3 page-level `set_page_background` contract and record why existing ops stay at `1.0`/`1.1`/`1.2`.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG3](../../specs/classroom-essentials.md#page-backgrounds), Q1, Q2
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
Product owner approval of [classroom-essentials.md](../../specs/classroom-essentials.md) (especially Q1 and Q2)

## Paths
- `contracts/canvas-ops.schema.json`, `contracts/fixtures/canvas-ops/`, `contracts/README.md`
- `docs/adr/0011-*.md`, `docs/adr/README.md`, `docs/architecture.md`, `docs/glossary.md`

## In scope / out of scope
- In (if Q1 = a): ADR 0011 (Accepted on merge), `set_page_background` in `canvas-ops.schema.json` (`schemaVersion = "1.3"`, required `pageId` and `background`, optional `revertsOpId`), valid and invalid fixture JSONs, glossary entry
- In (if Q1 = b): replace this task with a short ADR note recording create-only backgrounds (no schema change)
- Out: Kotlin implementation (`S5-05`), Room changes (none needed)

## Contracts touched
`contracts/canvas-ops.schema.json` (`1.2` -> `1.3`, minor backwards-compatible addition; existing ops continue emitting `1.0`/`1.1`/`1.2`)

## Acceptance criteria
- [ ] ADR 0011 lists alternatives (create-only background vs non-undoable op vs `1.3` undoable page-level op) and is marked Accepted
- [ ] Schema accepts `1.0`, `1.1`, `1.2` and `1.3`, and rejects `set_page_background` with wrong `schemaVersion`, missing `pageId` or invalid `background`
- [ ] `./gradlew :contracts:test` passes with valid and invalid `set_page_background` fixtures

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines.
