# S2-13: app: wire stylus only, fully drawn and the benchmark build

## Goal
The running app passes the new setting and signals through, and benchmark-only code never ships.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [SO5](../../specs/board-essentials-v2.md#stylus-only), [O4](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [R3](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review), [SV2](../../specs/board-essentials-v2.md#saving-and-offline)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-07](S2-07-stylus-only-pointer-filter-drawn.md), [S2-12](S2-12-screen-controls-announcements-tokens.md)

## Paths
- `app/`

## In scope / out of scope
- In: Pass `stylusOnly` and the finger and drawn callbacks through the Ink surface slot
- In: Keep the `FullyDrawnReporter` setup working with the new drawn signal (API < 26 included)
- In: A check that `BenchmarkSeedProvider` is absent from the debug and release merged manifests; A9 decides on a signature permission
- Out: Feature code

## Contracts touched
None

## Acceptance criteria
- [ ] Merged-manifest check fails if the provider leaks into debug or release
- [ ] `MainActivitySmokeTest` still sees fully drawn reported
- [ ] No `INTERNET` permission; `checkModuleDependencies` passes

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
