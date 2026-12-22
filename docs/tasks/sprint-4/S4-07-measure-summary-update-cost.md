# S4-07: data: measure the summary update cost

## Goal
We know whether updating the board summary on every append slows drawing on big boards.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [C6](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-05](S4-05-fakes-fixtures-page-first-open.md)

## Paths
- `core/data/`, `benchmarks/` (trace section only)

## In scope / out of scope
- In: A trace section around the summary update in `appendAll`
- In: Measure its median on the 1,000-stroke board on the SM-M526B; record it in the PR
- In: Only if the median is over 2 ms: update the summary incrementally (page count and last change from the new ops) instead of walking the whole board
- Out: Changing the home list reader unless the measurement asks for it

## Contracts touched
None

## Acceptance criteria
- [ ] The measurement and the decision (keep or change) are in the PR and the sprint review
- [ ] If changed: deleting summaries and rebuilding still gives the same list on every fixture

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
