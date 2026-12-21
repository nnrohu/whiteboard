# S2-05: perf: profile opening a 1,000-stroke board

## Goal
We know where the ~3 s board open goes before we change anything.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [O1](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [B3](../../specs/board-essentials-v2.md#before-builders-start)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- None committed: a profile report in the issue and the PR of S2-08
- Optional: `benchmarks/` trace config (A7 approves)

## In scope / out of scope
- In: System trace of a cold open of the 1,000-stroke fixture on the SM-M526B
- In: Time split: reading rows, decoding JSON, replay (board and history), building Ink strokes, first draw
- In: A recommendation for S2-08 (incremental state, a cache, or both) with the expected gain
- Out: Code changes

## Contracts touched
None

## Acceptance criteria
- [ ] The issue has the time split as a table and the trace files are attached
- [ ] The recommendation names which parts S2-08 fixes and which it leaves

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger. No code: done when A0 accepts the report in the issue.
