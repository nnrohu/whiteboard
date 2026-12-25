# Sprint 17 Review — Autopilot v1 (`v0.9.0`)

- **Date:** `2026-12-25`
- **Target release:** `v0.9.0` (`versionCode = 8`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#293` (`75e17fd`), `#294` (`7a6de51`), `#295` (`b766e53`), `#296` (`ae9fcb6`), `#297` (`cbe9802`), `#298` (`d6cf9e2`), `#299` (`24924dc`), `#300` (`7169ff2`)
- **Backend checks (`backend/agent-gateway/`):** `ruff check .` (0 errors), `mypy` strict (0 errors in 8 source files), `pytest -v` (**7/7 PASS**, including all 6 valid + 7 invalid `contracts/fixtures/agent-tools/` fixtures)
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` `1.0`, zero Room migrations, exact 6 allow-listed permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`.

## 1. E2E runtime improvement (`S17-00`, `PR #294`)

Eliminated ~45 s wasted container scroll loops per click on compact phones (`< 600 dp`) in `clickArrangeAction`, `clickInsertAction`, and `selectTextToolAdaptive`, and fixed an API 24 `StaleObjectException` during `S17-08` by adding `waitForIdle()` + `By.desc(actionLabel).enabled(true)` fallback across 3 retries in `BoardInsertMenuE2eHelpers.kt`.

| Metric (`SM-M526B`, API 33) | Sprint 16 (`50` tests) | Sprint 17 (`52` tests) | Delta |
| --- | ---: | ---: | ---: |
| `:e2e` total test time | `2,022.2 s` (`33.7 min`) | **`1,182.2 s` (`19.7 min`)** | **`-840.0 s` (`-41.5%`)** |
| `rotateShapeUndoRedoAndPersistAcrossForceStop` (`PR #294` check) | `369.7 s` | **`27.5 s`** | **`13.4×` faster** |
| `zOrderBringToFrontAndSendToBackSupportUndo` (`PR #294` check) | `277.8 s` | **`22.5 s`** | **`12.3×` faster** |
| `duplicateAndClearPageSupportUndoAndForceStop` | `94.6 s` | **`25.5 s`** | **`-69.1 s`** |

## 2. Three-target instrumentation matrix

| Device / AVD | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `SM-M526B` (`RFCR91BNLAF`, API 33, `100%`, `30.7 °C -> 35.6 °C`) | **49/49** (`40.0 s`) | **16/16** (`5.7 s`) | **1/1** (`6.6 s`) | **18/18** (`19.1 s`) | **52/52** (`1,182.2 s`) | Clean single pass including `OfflineV9AutopilotE2eTest` (2/2) |
| `Pixel_Tablet` (API 36) | **49/49** (retest) | **16/16** | **1/1** | **18/18** (retest) | **52/52** (`889.8 s`, retest) | Initial `-gpu swiftshader_indirect` run hit 2 `:core:ink` timing flakes + native `libhwui.so` `SIGSEGV` in `DrawFrameTask::run()+104`; switching to default hardware GPU passed all 3 retests. One `BoardsNavigationE2eTest#startRulesRotationOnBothScreensAndHomeScrollPositionPersist` flake passed on retest (`53 s`). |
| `Api24_Tablet` (API 24) | **48/48** (`25.5 s`) | **16/16** (`0.6 s`) | **1/1** (`2.7 s`) | **18/18** (`9.2 s`) | **50/50** runnable (`744.9 s`, 2 `am kill` skips, retest) | Retested `PowerToolsE2eTest#zOrderBringToFrontAndSendToBackSupportUndo` **PASS** (`22 s`) after adding `By.desc` + `waitForIdle()` 3-retry stale guard. |

## 3. `StartupBenchmark` (`SM-M526B`, `100%`, `34.5 °C -> 35.6 °C`, **9/9 PASS**)

| Benchmark | `v0.8.0` TTFD | `v0.9.0` TTID | `v0.9.0` TTFD | Delta vs `v0.8.0` |
| --- | ---: | ---: | ---: | ---: |
| `coldStartupHomeFiftyBoardsProfile` | `356.6 ms` | `249.6 ms` | **`377.3 ms`** | `+20.7 ms` |
| `coldStartupEmptyBoardProfile` | `499.0 ms` | `253.1 ms` | **`505.1 ms`** | `+6.1 ms` |
| `coldStartupSeededBoardProfile` | `508.2 ms` | `244.8 ms` | **`494.0 ms`** | **`-14.2 ms`** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,079.7 ms` | `255.5 ms` | **`1,079.5 ms`** | `-0.2 ms` |
| `coldStartupSeededBoardTimeToInteractive` | `1,092.7 ms` | `254.2 ms` | **`1,077.5 ms`** | **`-15.2 ms`** |

## 4. Release APK & secret/manifest audit

- `:app:assembleRelease`: **`38,804,752 B`** (`+187 KB` vs `v0.8.0` `38,617,461 B`).
- `android:allowBackup="false"`: **True**.
- `testpdfprovider`: **`0`**; `benchmark.seed`: **`0`** (`offenders: none`, `status: OK`).
- Permissions: exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `disallowed: none`, `status: OK`).
- DEX/properties secret scan (`AIza…`, `GEMINI_API_KEY`, `JWT_SECRET`, `sk-ant-`): **`[]` (zero hits)**.

## 5. Open manual & hardware tracks (not fabricated)

- `S12-09`–`S16-08` manual walkthroughs (`PENDING MANUAL`).
- `S17-09` manual walkthrough including live Google Gemini gateway verification and TalkBack review (`PENDING MANUAL`).
- GitHub issue `#63`: active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
