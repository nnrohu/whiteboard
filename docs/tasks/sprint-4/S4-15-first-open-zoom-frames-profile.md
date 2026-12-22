# S4-15: benchmarks: first open, zoom frames and the profile

## Goal
We can show the uncached first open is under 1 s and zooming doesn't drop frames.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F1](../../specs/zoom-and-fast-first-open.md#fast-first-open), [F2](../../specs/zoom-and-fast-first-open.md#fast-first-open), [F4](../../specs/zoom-and-fast-first-open.md#fast-first-open), [F5](../../specs/zoom-and-fast-first-open.md#fast-first-open), [P1](../../specs/zoom-and-fast-first-open.md#performance), [P3](../../specs/zoom-and-fast-first-open.md#performance)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-09](S4-09-pinch-pan-gesture-rules.md), [S4-12](S4-12-open-shown-page-first.md), [S4-13](S4-13-wire-viewport-application-scope.md)

## Paths
- `benchmarks/`, `baselineprofile/`, `app/src/main/generated/baselineProfiles/` (regenerated)

## In scope / out of scope
- In: Rerun the four Sprint 3 startup cases with `Partial(Require)` and `None`, and time to interactive
- In: A zoom and pan Macrobenchmark on the 1,000-stroke page with `FrameTimingMetric`: pinch in, pan, pinch out
- In: Add pinch, pan and the zoom buttons to the Baseline Profile generator; regenerate and check in the profile
- Out: App changes to make the target

## Contracts touched
None

## Acceptance criteria
- [ ] Results on the SM-M526B in the PR: medians of 10 for every startup case, `frameOverrunMs` P90 and `frameDurationCpuMs` P50/P90/P99, with traces for any miss

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
