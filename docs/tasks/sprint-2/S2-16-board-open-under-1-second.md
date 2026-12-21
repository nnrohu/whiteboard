# S2-16: benchmarks: board open under 1 second

## Goal
We can show the 1,000-stroke board opens in under 1 s, or exactly how far off it is.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [O5](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [O6](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-08](S2-08-read-op-log-once-keep.md), [S2-13](S2-13-wire-stylus-only-fully-drawn.md), [S2-18](S2-18-ink-off-thread-stroke-build-and-dry-cache.md)

## Paths
- `benchmarks/`

## In scope / out of scope
- In: Make the open-board Macrobenchmark required (no longer a stretch goal) with the 1,000-stroke, ~150-point fixture
- In: Report time to full display, median of 10 cold starts
- Out: Drawing frame timing changes

## Contracts touched
None

## Acceptance criteria
- [ ] Results on the SM-M526B in the PR, before and after S2-08 and S2-18, with the S2-05 profile
- [ ] A miss is reported in the sprint review, not hidden

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
