# S3-15: benchmarks: Baseline Profile and the 1 second targets

## Goal
We can show whether each open case is under 1 s on the reference phone.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [F1](../../specs/boards-and-fast-open.md#opening-fast), [F2](../../specs/boards-and-fast-open.md#opening-fast), [F3](../../specs/boards-and-fast-open.md#opening-fast), [F4](../../specs/boards-and-fast-open.md#opening-fast), [F8](../../specs/boards-and-fast-open.md#opening-fast)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-03](S3-03-navigation-3-baseline-profile-plugin.md), [S3-10](S3-10-saved-image-first-all-boards.md), [S3-12](S3-12-routes-between-home-board.md), [S3-14](S3-14-seed-many-boards-benchmarks.md)

## Paths
- `benchmarks/`, `app/src/main/generated/baselineProfiles/` (generated, checked in)

## In scope / out of scope
- In: A `BaselineProfileGenerator` covering: cold start to board, cold start to home, open a board from home, draw and erase a stroke, switch pages
- In: Run the three startup cases with `CompilationMode.Partial(BaselineProfileMode.Require)` and with `CompilationMode.None`
- In: A new cold-start-to-home benchmark with 50 boards, waiting for fully drawn
- In: Report time to interactive (first moment the page accepts a stroke) for the seeded board
- Out: App changes to make the target

## Contracts touched
None

## Acceptance criteria
- [ ] Results on the SM-M526B in the PR: medians of 10 for every case, both compilation modes, with traces for any miss
- [ ] A benchmark fails if the Baseline Profile is missing from the APK

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
