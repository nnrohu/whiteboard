# S6-01: contracts: `set_page_title` op (`canvas-ops` 1.4) and ADR 0012

## Goal
Define the `canvas-ops` `1.4` page-level `set_page_title` contract and record why existing ops keep emitting `1.0`/`1.1`/`1.2`/`1.3`.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PT1](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), Q2
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
Product owner approval of [present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md) (especially Q2)

## Paths
- `contracts/canvas-ops.schema.json`, `contracts/fixtures/canvas-ops/`, `contracts/README.md`
- `docs/adr/0012-*.md`, `docs/adr/README.md`, `docs/architecture.md`, `docs/glossary.md`

## In scope / out of scope
- In: ADR 0012 (Accepted on merge), `set_page_title` in `canvas-ops.schema.json` (`schemaVersion = "1.4"`, required `pageId` and nullable `title`, optional `revertsOpId`, forbidden `groupId`), valid and invalid fixture JSONs, glossary entry
- Out: Kotlin implementation (`S6-05`), Room changes (none needed)

## Contracts touched
`contracts/canvas-ops.schema.json` (`1.3` -> `1.4`, minor backwards-compatible addition; pre-1.4 ops continue emitting their lowest valid version)

## Acceptance criteria
- [ ] ADR 0012 documents title validation rules (null to clear vs trimmed single-line 1–80 code points matching ADR 0009, vs 200-char alternative) and undo/redo rules
- [ ] Schema accepts `1.0`, `1.1`, `1.2`, `1.3` and `1.4`, and rejects `set_page_title` with wrong `schemaVersion`, missing `pageId`, `groupId`, blank/newline/overlong title or pre-1.4 ops claiming `"1.4"`
- [ ] `./gradlew :contracts:test` passes with valid and invalid `set_page_title` fixtures

## Definition of done
CI green, reviewed by A7 and the product owner, docs updated by A10. Under ~400 changed lines.
