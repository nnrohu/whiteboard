# S2-04: testing: fakes and fixture logs for groups, page delete and stylus only

## Goal
Every sprint 2 builder tests against fakes that follow ADR 0008.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [B2](../../specs/board-essentials-v2.md#before-builders-start), [G6](../../specs/board-essentials-v2.md#gesture-level-undo), [SV1](../../specs/board-essentials-v2.md#saving-and-offline), [O2](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-03](S2-03-interfaces-stylus-only-page-delete.md)

## Paths
- `core/testing/`

## In scope / out of scope
- In: Fake op log that groups appends, validates with the S2-06 rules once they land, and can fail after the first op of a group
- In: A counting option on the fake op log store (full reads per open), for O2
- In: Fixture logs: grouped erase, split stroke, page delete with undo and redo, a mixed 1.0 and 1.1 board, and the rejected cases (partial revert, mixed group, wrong order, reused groupId, remove_page on a non-empty page)
- In: Fake session settings with `stylusOnly`
- Out: Production code

## Contracts touched
None

## Acceptance criteria
- [ ] Fakes compile against the S2-03 interfaces and have their own unit tests
- [ ] Every fixture log is listed in `FixtureBoards` (or a new index) with a name that says what it tests

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
