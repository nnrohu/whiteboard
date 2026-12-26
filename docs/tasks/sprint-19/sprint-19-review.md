# Sprint 19 Review — Autopilot v3 (`v0.11.0`)

- **Date:** `2026-12-26`
- **Target release:** `v0.11.0` (`versionCode = 10`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#311` (`37ccbb3`), `#312` (`19a6845`), `#313` (`2429e4b`), `#314` (`217ef30`), `#315` (`5e51364`), `#316` (`c28364c`), plus `S19-07` (this PR)
- **Backend checks (`backend/agent-gateway/`, PR `#314`):** `ruff check .` (0 errors), `mypy` strict (0 issues in 9 files), `pytest -v` (**11/11 PASS**, `0.30 s`, including `agent-tools` `1.1` multi-page `MockLlmProvider`, `validate_page_ref_order`, `GEMINI_REQUEST_TIMEOUT_SECONDS`, and `/healthz` `schemaVersion: "1.1"`).
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` bumped additively to `1.1` (backward-compatible with `1.0`, forbidding `tempPageId`/`tmp_` in `1.0`), zero Room migrations, `core:model`'s `PageId` regex unchanged (`^p_[A-Za-z0-9]{1,40}$`), exact 6 allow-listed permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: `[]`.

## 1. Key changes in `S19-07`

- Fixed `OfflineV8E2eTest#settingsShowsVersionAndClearsPreviewCacheWithoutLosingBoards` on `Api24_Tablet` (`2560x1600` landscape): `findScrollableMatch` inferred scroll axis from viewport aspect ratio (`width >= height` → horizontal `RIGHT`/`LEFT`), so `scrollDownToTextContaining("Version ")` never scrolled the vertical `Settings` column (`137.3 s` failure).
- Added vertical `BoardE2eDriver.scrollDownToTextContaining(substring)` to `e2e/src/main/kotlin/com/chalkmate/e2e/E2eSettleHelpers.kt` and removed the duplicate private helpers in `OfflineV8E2eTest.kt` and `OfflineV9AutopilotE2eTest.kt`.
- Verified `:e2e:ktlintCheck :e2e:detekt` clean and retested all 3 affected tests on `Api24_Tablet` (**3/3 PASS**).

## 2. Three-target instrumentation matrix

| Device / AVD | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `SM-M526B` (wireless ADB, API 33, `96% -> 94%`, `31.8 °C -> 35.9 °C`) | **49/49** (`39.5 s`) | **16/16** (`5.6 s`) | **1/1** (`6.5 s`) | **18/18** (`19.1 s`) | **55/55** (`1,285.1 s`) | Clean single sequential pass (`--max-workers=1`), zero disconnects, incl. `OfflineV10AutopilotUndoE2eTest` (`12.690 s` / `49.387 s`) and `OfflineV11AutopilotMultiPageE2eTest` (**`15.789 s`**). |
| `Pixel_Tablet` (API 36, hardware GPU) | **49/49** (`31.6 s`) | **16/16** (`0.9 s`) | **1/1** (`16.1 s`) | **18/18** (`30.0 s`) | **55/55** (`1,239.3 s`) | Clean single sequential pass (`--max-workers=1`), incl. `OfflineV10AutopilotUndoE2eTest` (`14.565 s` / `20.326 s`) and `OfflineV11AutopilotMultiPageE2eTest` (**`20.865 s`**). |
| `Api24_Tablet` (API 24, `2560x1600`, sequential `--max-workers=1`) | **48/48** (`24.8 s`) | **16/16** (`0.6 s`) | **1/1** (`8.5 s`) | **18/18** (`30.1 s`) | **52/52** runnable (2 `am kill` skips, retest) | Initial pass `52/55` (`1,480.8 s`, incl. `OfflineV10` `13.923 s` / `18.973 s` and `OfflineV11` **`17.965 s`**; 2 skipped: `ProcessDeathE2eTest` `48.256 s`, `ZoomE2eTest` `40.086 s` — API 24 kept process alive across `am kill`). After extracting vertical `scrollDownToTextContaining`, retest passed **3/3**: `OfflineV8E2eTest#settingsShowsVersionAndClearsPreviewCacheWithoutLosingBoards` (`31.396 s`) and `OfflineV9AutopilotE2eTest` (`6.269 s` / `8.531 s`). |

`SM-M526B` and `Pixel_Tablet` runs were executed on `c28364c` before the test-only `E2eSettleHelpers.kt` vertical-scroll fix; the fix was verified on `Api24_Tablet` (`3/3`) and static analysis (`:e2e:ktlintCheck`, `:e2e:detekt`).

## 3. `StartupBenchmark` (`SM-M526B`, wireless ADB, **9/9 PASS**, `11m 10s`)

| Benchmark | `v0.10.0` TTFD | `v0.11.0` TTID | `v0.11.0` TTFD | Delta vs `v0.10.0` |
| --- | ---: | ---: | ---: | ---: |
| `coldStartupHomeFiftyBoardsProfile` | `407.1 ms` | `251.4 ms` | **`365.2 ms`** | **`-41.9 ms`** |
| `coldStartupEmptyBoardProfile` | `543.3 ms` | `268.9 ms` | **`541.5 ms`** | `-1.8 ms` |
| `coldStartupSeededBoardProfile` | `534.2 ms` | `264.4 ms` | **`547.2 ms`** | `+13.0 ms` |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,121.5 ms` | `271.5 ms` | **`1,115.0 ms`** | `-6.5 ms` |
| `coldStartupSeededBoardTimeToInteractive` | `1,132.5 ms` | `267.4 ms` | **`1,129.1 ms`** | `-3.4 ms` |

`None` baselines (`SM-M526B`): `coldStartupHomeFiftyBoardsNone` TTID `249.2 ms` / TTFD `440.4 ms`, `coldStartupEmptyBoardNone` TTID `256.6 ms` / TTFD `562.0 ms`, `coldStartupSeededBoardNone` TTID `264.1 ms` / TTFD `590.8 ms`, `coldStartupSeededBoardNoPageCacheNone` TTID `260.6 ms` / TTFD `1,063.1 ms`.

## 4. Release APK & secret/manifest audit

- `:app:assembleRelease`: **`38,860,860 B`** (**`+1,824 B`** / `+1.8 KB` vs `v0.10.0` `38,859,036 B`).
- `android:allowBackup="false"`: **`1`** (`allowBackup="true"`: **`0`**).
- `testpdfprovider`: **`0`**; `BenchmarkSeedProvider`: **`offenders: none`, `status: OK`**.
- Permissions (`release-allowed-permissions.txt`): exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `disallowed: none`, `status: OK`).
- Release cleartext checks: `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: **`[]`**.
- DEX/properties/XML/JSON scan (`AIza…`, `GEMINI_API_KEY`, `JWT_SECRET`, `sk-ant-`, `generativelanguage.googleapis.com`, `com/google/genai`): **`[]` (zero hits)**.

## 5. Open manual & hardware tracks (not fabricated)

- `S12-09`–`S18-08` manual walkthroughs (`PENDING MANUAL`).
- `S19-08` manual walkthrough covering multi-page `agent-tools` `1.1` preview grouping, checkbox toggling + `create_page` cascade, TalkBack, and live Gemini gateway UX (`PENDING MANUAL`).
- Local `backend/agent-gateway/.env` model note: `gemini-helium` timed out in earlier live smoke testing; user has an unstaged `.env.example` edit switching `GEMINI_MODEL` to `gemini-3.5-flash-lite` (kept untouched outside Sprint 19 PRs).
- GitHub issue `#63`: active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
