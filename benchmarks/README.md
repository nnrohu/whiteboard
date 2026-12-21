# benchmarks

**Owner:** A7 QA · **Layer:** Test (`com.android.test`)

## Purpose
Jetpack Macrobenchmark tests (`S1-21`, `F1`, stretch `F2`) targeting `:app`'s `benchmark` build type (`com.advik.whiteboard`) from a separate process (`self-instrumenting = true`).

## Suites and harness
All types are `internal` (no public API):
- `DrawingBenchmark`: `drawPenStrokes` and `drawHighlighterStrokes` (`FrameTimingMetric`, `CompilationMode.DEFAULT`, 5 iterations, 4 strokes per iteration).
- `StartupBenchmark`: required `coldStartupEmptyBoard` and `coldStartupSeededBoard` (`StartupTimingMetric`, `StartupMode.COLD`, 10 iterations via `STARTUP_BENCHMARK_ITERATIONS`, waits for `'Page 1 of 1, <n> items'` and `ReportDrawnWhen` wired to `onDryPageDrawn`; `S2-16`, `O5`, `O6`).
- `BoardBenchmarkHarness`: clears app state + broadcasts `ProfileInstaller` `WRITE_SKIP_FILE` (`resetToCleanBoard`), swipes page strokes (`drawBoardStrokes`), and calls `:app`'s `BenchmarkSeedProvider` (`content://com.advik.whiteboard.benchmark.seed`, method `"seed"`, declared visible via `<queries>` in `AndroidManifest.xml`) to seed 1,000 strokes (1,001 ops) before cold startup.

## Allowed dependencies
`core:testing` and test runner / Macrobenchmark / UI Automator / JUnit4 libraries (`targetProjectPath = ":app"` supplies only the target APK; the `debug` variant is disabled). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
- Build APK: `./gradlew :benchmarks:assemble`
- Run on a physical device (required for valid performance numbers): `./gradlew :benchmarks:connectedCheck` (or `:benchmarks:connectedBenchmarkAndroidTest`)
- Local emulator smoke check only (`API 29+` with `tracefs`, not for performance numbers):
  `./gradlew :benchmarks:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`
  *(API 24 emulator images without `tracefs` fail with `DEVICE-TRACING-MISCONFIGURED`.)*
