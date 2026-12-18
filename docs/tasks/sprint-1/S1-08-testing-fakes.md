# S1-08: testing: fakes for the domain interfaces and fixture boards

## Goal
Every module's tests use working fakes instead of mocks, and replay tests share fixture boards.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B2](../../specs/board-core.md#before-builders-start)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-07](S1-07-domain-interfaces.md)

## Paths
- `core/testing/`

## In scope / out of scope
- In: A fake for each S1-07 interface, including a deterministic id generator (or clock and random source)
- In: Fixture boards (op lists): empty board, one page of strokes, several pages, and a 1,000-stroke board of about 150 points per stroke for S1-21
- In: Export the 1,000-stroke board as a JSON file that S1-19 copies into app/src/benchmark/assets (non-test source sets may not depend on core:testing, rule 5)
- Out: Tests of other modules

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Each fake has its own unit test
- [ ] Fixture ops are validated against the schema in S1-11

## Definition of done
CI green, reviewed by A0, docs updated by A10. Under ~400 changed lines; split the PR if larger.
