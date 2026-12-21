# S2-09: data: stylus-only setting, settings read errors and undecodable rows

## Goal
The new setting is saved, and bad storage never crashes the board.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [SO1](../../specs/board-essentials-v2.md#stylus-only), [R1](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review), [Q5](../../specs/board-essentials-v2.md#open-questions)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-03](S2-03-interfaces-stylus-only-page-delete.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: Persist `stylusOnly` in the session settings DataStore (default false)
- In: `.catch` an `IOException` from DataStore and emit default settings
- In: An undecodable op row surfaces the S2-03 typed error instead of crashing; nothing is written to that board
- Out: Recovering a board with a bad row (later spec with A9)
- Out: The error screen (S2-11)

## Contracts touched
None

## Acceptance criteria
- [ ] Unit tests: setting round-trip; IOException gives defaults; a bad row gives the typed error and blocks writes
- [ ] A9 reviews

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
