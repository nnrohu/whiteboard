# Sprint 4 Review: Zoom and Fast First Open

Date: `2026-12-22` · Spec: [zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md) · ADR: [0010-viewport-is-view-state.md](../../adr/0010-viewport-is-view-state.md)

## Delivered PRs

- **Wave 1–3 merged on `main`:** `S4-05` (`#127`), `S4-14` (`#128`), `S4-08` (`#129`), `S4-09` (`#131`), `S4-06` (`#132`), `S4-07` (`#133`), `S4-11` (`#134`), `S4-12` (`#135`), `S4-13` (`#136`).
- **Wave 4 & follow-ups open:** `C4` DataStore `@ApplicationScope` (`#137`), `S4-15` benchmarks & profile (`#138`), `S4-16` zoom E2E & rotation stabilization (`#139`).

## `S4-07`: Summary update cost (`SM-M526B`, Android 13 / API 33)

50 appends after 5 warmup appends on a file-backed Room DB seeded with 1,000 strokes (`chalkmate.summaryUpdate` trace section):

| Samples | Median | P90 | Max | Full append median | Threshold | Decision |
| ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 50 | `1.051 ms` | `1.488 ms` | `2.010 ms` | `38.048 ms` | `<= 2.0 ms` | **KEEP** existing `computeSummaryEntity` |

## `S4-15`: Macrobenchmarks (`SM-M526B`, Android 13 / API 33)

Baseline Profile regenerated on `SM-M526B`: `baseline-prof.txt` `26,269 → 26,673` rules (257 viewport/zoom rules), `startup-prof.txt` `21,842 → 21,867` rules.

### Startup (`StartupTimingMetric`, 10 runs each)

| Case | Mode | TTID median | TTFD median (min–max) | Target | Status |
| --- | --- | ---: | ---: | --- | --- |
| `coldStartupEmptyBoard` | `Partial(Require)` | `302.41 ms` | `536.18 ms` (517–571) | `< 1,000 ms` | PASS |
| `coldStartupEmptyBoard` | `None` | `302.31 ms` | `581.79 ms` (565–640) | `< 1,000 ms` | PASS |
| `coldStartupHomeFiftyBoards` | `Partial(Require)` | `297.74 ms` | `422.08 ms` (409–434) | `< 1,000 ms` | PASS |
| `coldStartupHomeFiftyBoards` | `None` | `299.99 ms` | `472.41 ms` (467–495) | `< 1,000 ms` | PASS |
| `coldStartupSeededBoard` (cached PNG) | `Partial(Require)` | `298.13 ms` | `553.05 ms` (533–1637) | `< 1,000 ms` | PASS |
| `coldStartupSeededBoard` (cached PNG) | `None` | `302.71 ms` | `594.18 ms` (581–1754) | `< 1,000 ms` | PASS |
| `coldStartupSeededBoardNoPageCache` | `Partial(Require)` | `367.76 ms` | `1,599.95 ms` (1569–1723) | `< 1,000 ms` | **MISS (+600 ms)** |
| `coldStartupSeededBoardNoPageCache` | `None` | `361.79 ms` | `1,445.67 ms` (1380–1468) | `< 1,000 ms` | **MISS (+446 ms)** |
| `coldStartupSeededBoardTimeToInteractive` | `Partial(Require)` | `367.36 ms` | `1,615.46 ms` (1573–1757) | reported | REPORTED |

### Zoom & Pan (`FrameTimingMetric`, `Partial(Require)`, 5 runs, median 66 frames)

| Metric | P50 | P90 | P95 | P99 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `frameDurationCpuMs` | `22.41 ms` | `28.45 ms` | `32.77 ms` | `38.43 ms` | — | REPORTED |
| `frameOverrunMs` | `17.60 ms` | `28.11 ms` | `30.81 ms` | `34.61 ms` | `P90 <= 0 ms` | **MISS (+28.11 ms)** |

### Perfetto root-cause findings for follow-up optimization PRs

1. **Uncached first open (`StartupBenchmark_coldStartupSeededBoardNoPageCacheProfile_iter005`):**
   - `DefaultDispatch` burned `4,439.6 CPU-ms` inside `[450..1400 ms]` plus `307 ms` of `arch_disk_io_*` SQLite reads because `S4-12` decodes all 1,000 strokes for page-first preview and `openOrCreateBoard` / `observeBoardHistory` immediately decode the same 1,000 strokes again.
   - `Jit thread pool` spent `184 ms baseline + 74 ms optimized + 38 ms GC` (vs `69 ms` in `None`), explaining why `Profile` (`1,600 ms`) trailed `None` (`1,446 ms`).
   - Cold `RenderThread` `shader_compile` took `112.5 ms`; `EmojiCompatInit` took `103 ms`; `Recomposer:recompose` took `204.2 ms`.
   - `S4-10` confirmed working: `Bitmap.compress` (`81.7 ms`) ran at `1,583.8 ms`, after `Recomposer:recompose` finished at `1,573 ms`.
   - **Recommended fix:** deduplicate the initial decoded log across `pageOpReader` / `openOrCreateBoard` / `observeBoardHistory` (or cache by `(boardId, lastSeq)` inside `RoomBoardRepository`).
2. **Zoom/pan frame overrun (`ZoomPanBenchmark_pinchZoomAndPanThousandStrokes_iter002`):**
   - `RenderThread` averaged only `2.4 ms/frame` (`164 ms / 67 frames`) — GPU and bitmap blitting are fast.
   - Main thread spent `1,303.2 ms / 66 frames` (`~19.75 ms/frame`) in `Recomposer:recompose` / `Compose:recompose` because each pinch `ACTION_MOVE` emits `Viewport` through `BoardViewModel.uiState`, recomposing `BoardScreen` and `InkDrawingSurface` on every frame.
   - **Recommended fix:** keep active gesture `Viewport` in snapshot state inside `InkDrawingSurface` (read in draw phase / matrix transform) and commit to `BoardViewModel` on gesture end (or throttle chrome percentage updates).

### Follow-up optimization results (`SM-M526B`, Android 13 / API 33)

Applied three fixes on branch `perf/s4-15-startup-and-zoom-fixes`:
1. **`core:data` startup decode deduplication (`PreloadedPageOpsStore` + `CanvasOpDao.getByBoardExcludingPageUpTo`):** reuses rows decoded during `RoomPageOpReader.getPageOps` in `RoomBoardRepository`'s initial load (0 extra row decodes on single-page boards; merges non-preloaded rows and concurrent appends in `seq` order on multi-page boards; clears on delete/evict).
2. **`core:data` deferred orphan cleanup:** `OrphanDerivedDataCleaner.scheduleCleanupOnce()` waits `5_000 ms` before querying `canvas_ops`, removing `40–61 ms` of cold-start `SQLiteConnection` contention.
3. **`core:ink` draw-phase gesture viewport:** stopped reading `gestureViewportState.value` and `isGestureActiveState.value` in composition inside `InkDrawingSurface`, moved zoomed sharp-rebuild syncing to `snapshotFlow`, and deferred `onViewportChange` until `onGestureEnd()`.
4. **`baselineprofile`:** fixed `"Move right"` -> `"Move page right"`, persisted 8 strokes before reopening, and regenerated profiles (`baseline-prof.txt` `26,673 -> 26,842` rules, `startup-prof.txt` `21,867 -> 21,921` rules).

| Benchmark | Mode / Metric | Baseline (`7ba4f7a`) | Pass 1 (code fixes) | Pass 2 (+ defer + profile, 37.9°C) | Target | Status |
| --- | --- | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoard` | `Partial(Require)` TTFD | `536.18 ms` | `513.47 ms` | `520.07 ms` | `< 1,000 ms` | PASS |
| `coldStartupHomeFiftyBoards` | `Partial(Require)` TTFD | `422.08 ms` | `372.53 ms` | `378.65 ms` | `< 1,000 ms` | PASS |
| `coldStartupSeededBoard` (cached PNG) | `Partial(Require)` TTFD | `553.05 ms` | `524.69 ms` | `534.86 ms` | `< 1,000 ms` | PASS |
| `coldStartupSeededBoardNoPageCache` | `Partial(Require)` TTID | `367.76 ms` | `257.54 ms` | `250.02 ms` | reported | `-118 ms` |
| `coldStartupSeededBoardNoPageCache` | `Partial(Require)` TTFD | `1,599.95 ms` | `1,226.15 ms` | `1,325.96 ms` | `< 1,000 ms` | **IMPROVED** (still > 1 s) |
| `coldStartupSeededBoardNoPageCache` | `None` TTFD | `1,445.67 ms` | `1,097.00 ms` | `1,407.82 ms` | `< 1,000 ms` | **IMPROVED** (`Profile` beats `None` by `82 ms` in Pass 2) |
| `coldStartupSeededBoardTimeToInteractive` | `Partial(Require)` TTFD | `1,615.46 ms` | `1,276.03 ms` | `1,315.84 ms` | reported | `-300 to -339 ms` |
| `pinchZoomAndPanThousandStrokes` | `frameDurationCpuMs` P50 / P90 / P95 / P99 | `22.41 / 28.45 / 32.77 / 38.43 ms` | `6.44 / 8.44 / 17.42 / 49.94 ms` | `6.28 / 7.38 / 7.93 / 22.09 ms` | — | **~3.6× faster** |
| `pinchZoomAndPanThousandStrokes` | `frameOverrunMs` P50 / P90 / P95 / P99 | `+17.60 / +28.11 / +30.81 / +34.61 ms` | `-7.80 / -4.62 / +13.23 / +38.80 ms` | `-7.91 / -5.67 / -4.69 / +7.62 ms` | `P90 <= 0 ms` | **PASS** |

Perfetto verification after Pass 1/Pass 2:
- `ZoomPanBenchmark_iter002`: `Recomposer:recompose` dropped from `1,303.2 ms` across 66 frames to `106.0 ms` across 6 frames (the 3 gesture-end commits only; zero recomposition during active pinch/pan frames).
- `StartupBenchmark_coldStartupSeededBoardNoPageCacheProfile`: `DefaultDispatch` CPU dropped from `4,439.6 ms` to `3,003.2 ms` in Pass 1 (`arch_disk_io` contention dropped from `60.7 ms` to `0 ms` in Pass 2). Pass 2 ran with battery at `37.9°C` after back-to-back profile generation and benchmarking (lifting even unmodified `NoPageCacheNone` `DefaultDispatch Running` from `2,595 ms` to `3,763 ms`), while `Partial(Require)` beat `None` by `82 ms` (`1,325.96 ms` vs `1,407.82 ms`).
- Remaining uncached-open gap (`~226–326 ms` above `1,000 ms`): decoding + building native Jetpack Ink meshes + rasterizing 1,000 uncached strokes from scratch on cold start, plus cold shader compilation (~`40 ms` after `pm clear`) and residual `kotlinx.serialization.json.internal.StreamingJsonDecoder` JIT (`~148 ms` baseline + `~53 ms` optimized).

### Pass 3: Fast stroke JSON decode & ink mesh build (`perf/s4-15-cold-open-decode-and-mesh`)

Measured the 5 uncached cold-open stages on `SM-M526B` (`benchmark-1000-strokes.json`: 6.61 MB, 1,000 strokes / 150,000 `StrokePoint`s):

| Stage | Before (`ae351f5`) | After (`FastStrokeOpDecoder` + brush/batch reuse + work-stealing) |
| --- | ---: | ---: |
| `pageOpReader` SQLite read (`1,001` rows) | `99.66 ms` | `97.28 ms` |
| `pageOpReader` JSON decode (`150k` points) | `249.10 ms` | **`76.31 ms` (`3.3×` faster)** |
| `pageFirstReduce` / `repoReduce` | `3.33 / 2.43 ms` | `2.93 / 4.05 ms` |
| `inkBuild` mesh build (`1,000` strokes) | `306.81 ms` | **`276.94 ms` (`-30 ms`)** |
| `inkBuild` rasterize | `73.64 ms` | `74.76 ms` |

Changes:
1. **`core:model` `FastStrokeOpDecoder`:** single-pass scanner wired into `CanvasOpJson.decodeOp` for canonical `add_element` stroke JSON (`schemaVersion = "1.0"`, teacher author, no `groupId`/`revertsOpId`/`rotation`); returns `null` on any deviation (including leading zeros, exponents, escapes, extra/reordered keys, or invalid values) to fall back to `kotlinx.serialization` with identical validation and error semantics.
2. **`core:ink` per-worker `InkBrush` cache + `MutableStrokeInputBatch` reuse + work-stealing:** avoids rebuilding identical brushes and input batches across 1,000 strokes in `InkStrokeMapper.toInkStrokeInternal` and switches `DryStrokeBatchBuilder` to dynamic 16-stroke chunk work-stealing across workers.

Clean log-free `SM-M526B` results (`35.5°C -> 37.1°C` across the 3-benchmark run; standalone `NoPageCacheProfile` right before was `1,094.72 ms`):

| Benchmark | Baseline (`7ba4f7a`) | `ae351f5` (`37.4°C`) | After (`perf/s4-15-cold-open-decode-and-mesh`) | Delta vs `ae351f5` / `7ba4f7a` |
| --- | ---: | ---: | ---: | --- |
| `coldStartupSeededBoardNoPageCacheProfile` TTFD | `1,599.95 ms` | `1,298.08 ms` | **`1,118.28 ms`** (min `1,073.81`, max `1,181.65`) | **`-179.8 ms` / `-481.7 ms`** |
| `coldStartupSeededBoardNoPageCacheNone` TTFD | `1,445.67 ms` | `1,414.93 ms` | **`1,200.77 ms`** (min `1,165.75`, max `1,260.41`) | **`-214.2 ms` / `-244.9 ms`** |
| `coldStartupSeededBoardTimeToInteractive` TTFD | `1,615.46 ms` | `1,320.88 ms` | **`1,102.95 ms`** (min `1,084.60`, max `1,281.32`) | **`-217.9 ms` / `-512.5 ms`** |

`Partial(Require)` beats `None` by `82.5 ms` (`1,118.28 ms` vs `1,200.77 ms`). Cached reopen remains ~`525–535 ms` (`PASS`).

## Closeout decision (`2026-12-22`)

Sprint 4 is **closed** by Product Owner decision on `main` (`6bda0a0`):
- **`F1` accepted at `~1.1 s`:** uncached 1,000-stroke (`6.61 MB`, `150k` points) first open improved from `1,599.95 ms` to `1,118.28 ms` (standalone `1,094.72 ms`) across `#141` and `#143`; cached reopen stays `~525–535 ms` (`PASS`).
- **`P1` (`ZoomPanBenchmark`):** **PASS** (`frameOverrunMs P90`: `+28.11 ms -> -5.67 ms`).
- **Resolved during closeout:** `#83` (`#144`), `#84` (`#147`), `#91` (A9 review closed), `InkDrawingSurfaceTest` virtual-clock fix (`#142`), and CI docs-only skip (`#146`).

## Carried over to Sprint 5

- [S4-17-results.md](S4-17-results.md): emulator matrix runs (`Pixel_Tablet` API 36, `Api24_Tablet` API 24, `Pixel_10` phone emulator). `SM-M526B` is green across all suites post-`#143`.
- [S4-18-results.md](S4-18-results.md): manual TalkBack walkthroughs (`C1` boards & navigation, `X6` zoom & pan).
- Minor A1 cleanup: `HomeIcons.kt` hard-coded size/color and remaining shared vectors in `BoardIcons.kt`.
- Independent hardware/PO issue still open: `#63` (active-stylus `[D1]` check, optional projector `[C2]`, Open Question 2 reference devices).
