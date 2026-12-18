# S1-01: contracts: record the op log rules for redo and re-adding

## Goal
Every reader of the op log (app, backend, sync, Present) replays redo and re-added elements and pages the same way.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B4](../../specs/board-core.md#before-builders-start)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
None

## Paths
- `docs/adr/0006-*.md`
- `contracts/canvas-ops.schema.json (descriptions only)`
- `docs/glossary.md, docs/adr/README.md, docs/architecture.md (A10 approves)`

## In scope / out of scope
- In: ADR 0006: redo appends the inverse of an undo op; an add_element or create_page that reuses an earlier id restores the element's stacking position or the page's index
- In: Update the revertsOpId description in the schema (no structural change, schemaVersion stays 1.0)
- In: Update the glossary row for undo and redo
- In: Change the `ink.primary` example to `ink.default` in the glossary and the schema's colorToken description (spec amendment; wording only)
- Out: Any change to the schema's structure or version
- Out: Code

## Contracts touched
canvas-ops 1.0: descriptions only, no structural change (ADR 0006)

## Acceptance criteria
- [ ] ADR 0006 is Accepted and listed in docs/adr/README.md and docs/architecture.md
- [ ] `./gradlew :contracts:test` still passes; all fixtures unchanged
- [ ] Glossary and schema wording match the ADR

## Definition of done
CI green, reviewed by A0 (author), A10 for the docs files, product owner merges, docs updated by A10. Under ~400 changed lines; split the PR if larger.
