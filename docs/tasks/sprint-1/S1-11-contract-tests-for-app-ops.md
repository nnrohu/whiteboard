# S1-11: contracts: validate every op type the app writes against the schema

## Goal
CI fails if the app ever writes an op the schema rejects.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [S6](../../specs/board-core.md#saving-and-offline)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-06](S1-06-model-types.md), [S1-08](S1-08-testing-fakes.md), [S1-14](S1-14-ink-stroke-mapping.md), [S1-16](S1-16-board-use-cases.md)

## Paths
- `contracts/ (tests)`

## In scope / out of scope
- In: `:contracts:test` uses core:testing (allowed for tests by rule 5) to run the S1-16 use cases against fakes, capture every op they append (first page, stroke, erase, undo, redo, add page, inverse remove_page) and serialise it with the core:model JSON
- In: Validate each with the existing networknt validator
- In: Also validate every S1-08 fixture board and strokes converted by the S1-14 mapping (sample strokes serialised with the core:model JSON)
- Out: Changing the schema

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] `./gradlew :contracts:test` covers all seven op shapes
- [ ] A deliberately invalid op from the same code path fails the test (checked once, then removed)

## Definition of done
CI green, reviewed by A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
