# S1-12: data: append-only op log in Room

## Goal
Every op is stored durably in order, and a killed app loses nothing that was committed.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [S1](../../specs/board-core.md#saving-and-offline), [U5](../../specs/board-core.md#undo-and-redo)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-03](S1-03-dependency-proposals.md), [S1-07](S1-07-domain-interfaces.md), [S1-10](S1-10-undo-redo-history.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: Room database with an append-only op log per board, stored as schema JSON
- In: Implements the S1-07 op log and board interfaces; Hilt module
- In: Rejects an invalid revertsOpId on write using the S1-10 validator
- In: Append returns only after the transaction commits
- Out: Sync, backup, migrations beyond version 1

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Repository logic (ordering, append-only, revertsOpId rejection) has JVM unit tests against a fake DAO
- [ ] DAO and database tests are instrumented (core/data/src/androidTest, in-memory Room), run locally on a current API and on API 24, results in the PR
- [ ] Ops are never updated or deleted (test)
- [ ] Room schema exported and committed

## Definition of done
CI green, reviewed by A0, A7, A9 (data), docs updated by A10. Under ~400 changed lines; split the PR if larger.
