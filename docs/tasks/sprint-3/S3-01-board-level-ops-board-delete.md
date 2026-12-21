# S3-01: contracts: board-level ops and board delete (ADR 0009)

## Goal
Every reader of the op log agrees on board titles and on what deleting a board means.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [B1](../../specs/boards-and-fast-open.md#before-builders-start)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `docs/adr/0009-*.md`, `contracts/`, `docs/glossary.md`, `docs/architecture.md`

## In scope / out of scope
- In: ADR 0009, canvas-ops 1.2 with `set_board_title`, fixtures
- Out: Code (S3-02 onwards)

## Contracts touched
canvas-ops 1.1 -> 1.2 (minor: one op type), ADR 0009

## Acceptance criteria
- [ ] ADR 0009 Accepted and listed; `:contracts:test` passes

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger. Done: merged in #94 with review follow-ups in #95.
