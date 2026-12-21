# S2-18: ink: off-thread stroke build and dry-layer cache

## Goal
Opening a 1,000-stroke board no longer blocks the main thread for ~1.25 s inside `AndroidOwner:draw`, making the `< 1 s` target reachable alongside [S2-08](S2-08-read-op-log-once-keep.md).

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [O5](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second), [O6](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second)
- Contract rules: [ADR 0007](../../adr/0007-board-ink-route-and-highlighter-compositing.md), [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Why added (`S2-05` profile)
Analysis of the 5 `SM-M526B - 13` cold-start Perfetto traces from PR `#57` (`StartupBenchmark.coldStartupSeededBoard`, median TTFD **`3,015.3 ms`**) showed two separate bottlenecks:
- Data wait (2x Room read + 2x JSON decode + replay): **`1,235.6 ms`** median (`S2-08` scope).
- Main-thread `AndroidOwner:draw` (`DryInkRenderer.drawDryPage`): **`1,253.3 ms`** median (`1,228.5–1,270.0 ms`, including **`131.0 ms`** overlapping concurrent copying GC).
- Process -> TTID: **`413.3 ms`** median; final `RenderThread` `DrawFrames`: **`113.2 ms`** median.

`S2-08` alone therefore cannot hit `< 1 s` on the `SM-M526B`.

## Depends on
[S2-05](S2-05-profile-opening-1000-stroke-board.md), [S2-07](S2-07-stylus-only-pointer-filter-drawn.md) *(sequenced after S2-07 to avoid overlapping edits in `core/ink/`)*

## Paths
- `core/ink/`

## In scope / out of scope
- In: Build `androidx.ink.strokes.Stroke` meshes off the main thread (via injected dispatcher, seeding `DryStrokeCache` before first draw)
- In: Cache rendered dry strokes in a backing layer (e.g. `Bitmap` or `RenderNode`), invalidated only when page strokes, surface size, or theme palette changes (preserving `ADR 0007` highlighter compositing on API 24+)
- In: Keep wet-to-dry handoff flicker-free and preserve `S2-07`'s drawn signal semantics (signalled only after all strokes of the current page are drawn)
- In: Benchmark/unit coverage proving repeated frames reuse the cached dry layer and theme switches re-colour strokes cleanly
- Out: Room / JSON / op-log loading (`S2-08`)
- Out: Drawing frame-timing regressions while inking wet strokes

## Contracts touched
None

## Acceptance criteria
- [ ] Cold-open `AndroidOwner:draw` for the 1,000-stroke fixture drops well below `300 ms` on the `SM-M526B` (verified in `S2-16` with fresh Perfetto traces)
- [ ] Light/dark theme switch re-colours all dry strokes via tokens (`C3`) and preserves `ADR 0007` highlighter compositing on API 24 and API 36
- [ ] Existing `core:ink` unit, screenshot, and instrumented drawing tests pass on API 24 and API 36

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
