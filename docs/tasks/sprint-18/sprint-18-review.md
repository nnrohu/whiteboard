# Sprint 18 Review — Autopilot v2 (`v0.10.0`)

- **Date:** `2026-12-26`
- **Target release:** `v0.10.0` (`versionCode = 9`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#303` (`dc5fead`), `#304` (`208ba6e`), `#305` (`b35c040`), `#306` (`a6ffa73`), `#307` (`f8d1453`), `#308` (`88a3acf`), plus `S18-07` (this PR)
- **Backend checks (`backend/agent-gateway/`):** `ruff check .` (0 errors), `mypy` strict (0 errors in 9 source files), `pytest -v` (**9/9 PASS**, including SQLite WAL restart persistence and zero-leak JSON log tests). Live Gemini smoke check against gitignored `.env` (override `GEMINI_MODEL=gemini-3.5-flash-lite`, because `gemini-helium` timed out `>20s`/`>60s`) returned `HTTP 200` with 3 Draft 2020-12–valid tool calls (`set_page_title`, `add_text`, `add_equation`) and `completed` at `$0.000831`.
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` stays `1.0`, zero Room migrations, exact 6 allow-listed permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: `[]`.

## 1. Key changes in `S18-07`

- Bound `GatewayLoopbackPolicy` in `app/src/main/kotlin/com/chalkmate/app/di/AppModule.kt` strictly to `(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0` (`buildConfig = false` preserved; `false` in `release` and `benchmark`).
- Wired `onOpenSettingsClick = onOpenSettings` into `AutopilotRoute` in `ChalkmateNavHost.kt`.
- Added debug-only `app/src/debug/res/xml/network_security_config.xml` (referenced only by `app/src/debug/AndroidManifest.xml`) allowing cleartext strictly for `localhost`, `127.0.0.1`, and `10.0.2.2`.
- Synced `docs/security/threat-model.md` (`T5`, `T11`, DPDP note) and `app/README.md`.
- Added `OfflineV10AutopilotUndoE2eTest` (HTTPS rejection verifying `"Gateway requires HTTPS"` + local IPv4 `127.0.0.1` loopback SSE mock gateway → draft → `Accept & apply` → `"Added by AI"` badge → single-step Undo → Redo → force-stop persistence) and extracted `clickTextWhenSettled` into `E2eSettleHelpers.kt` so API 24 Compose `verticalScroll` flings cannot swallow button taps in `Settings`.

## 2. Three-target instrumentation matrix

| Device / AVD | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `SM-M526B` (`RFCR91BNLAF`, API 33, `100%`, `29.0 °C -> 33.4 °C`) | **49/49** (`40.0 s`) | **16/16** (`5.8 s`) | **1/1** (`6.6 s`) | **18/18** (`19.1 s`) | **54/54** (`1,239.4 s`) | Clean single sequential pass (`--max-workers=1`), incl. `OfflineV10AutopilotUndoE2eTest` (`12.8 s` / `48.2 s`) and `OfflineV8E2eTest` (`18.8 s` / `24.0 s`). |
| `Pixel_Tablet` (API 36, hardware GPU) | **49/49** (retest) | **16/16** (`3.9 s`) | **1/1** (`15.8 s`) | **18/18** (`11.1 s`) | **54/54** (`1,406.3 s`) | One `:core:ink` timing flake during parallel contention (`laserTrailDrawsClearsImmediatelyOnPageOrToggleChangeAndFadesAfterDecay`) passed solo (`3.3 s`). `E2eSettleHelpers.kt` was extracted after this run and verified on `Api24_Tablet` (`3/3`) and full `SM-M526B` (`54/54`). |
| `Api24_Tablet` (API 24, sequential `--max-workers=1`) | **48/48** (`24.8 s`) | **16/16** (`0.7 s`) | **1/1** (`2.6 s`) | **18/18** (`9.1 s`) | **52/52** runnable (2 `am kill` skips, retest) | Initial pass `49/52` (`752.8 s`). Retested `PowerToolsE2eTest#zOrderBringToFrontAndSendToBackSupportUndo` **PASS** (`11.3 s`). After adding `clickTextWhenSettled` (`E2eSettleHelpers.kt`), retest passed `OfflineV10AutopilotUndoE2eTest` (`13.3 s` / `18.7 s`) and `OfflineV8E2eTest#settingsShowsVersionAndClearsPreviewCacheWithoutLosingBoards` (`17.2 s`). |

## 3. `StartupBenchmark` (`SM-M526B`, `100%`, `30.3 °C -> 33.3 °C`, **9/9 PASS**)

| Benchmark | `v0.9.0` TTFD | `v0.10.0` TTID | `v0.10.0` TTFD | Delta vs `v0.9.0` |
| --- | ---: | ---: | ---: | ---: |
| `coldStartupHomeFiftyBoardsProfile` | `377.3 ms` | `270.0 ms` | **`407.1 ms`** | `+29.8 ms` |
| `coldStartupEmptyBoardProfile` | `505.1 ms` | `271.5 ms` | **`543.3 ms`** | `+38.2 ms` |
| `coldStartupSeededBoardProfile` | `494.0 ms` | `269.2 ms` | **`534.2 ms`** | `+40.2 ms` |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,079.5 ms` | `269.4 ms` | **`1,121.5 ms`** | `+42.0 ms` |
| `coldStartupSeededBoardTimeToInteractive` | `1,077.5 ms` | `277.7 ms` | **`1,132.5 ms`** | `+55.0 ms` |

`None` baselines (`SM-M526B`): `coldStartupHomeFiftyBoardsNone` TTID `271.3 ms` / TTFD `407.3 ms`, `coldStartupEmptyBoardNone` TTID `273.5 ms` / TTFD `533.5 ms`, `coldStartupSeededBoardNone` TTID `278.7 ms` / TTFD `614.7 ms`, `coldStartupSeededBoardNoPageCacheNone` TTID `277.7 ms` / TTFD `1,224.6 ms`.

## 4. Release APK & secret/manifest audit

- `:app:assembleRelease`: **`38,859,036 B`** (**`+54,284 B`** / `+53.0 KB` vs `v0.9.0` `38,804,752 B`).
- `android:allowBackup="false"`: **True** (`allowBackup="true"`: `0`).
- `testpdfprovider`: **`0`**; `BenchmarkSeedProvider`: **`offenders: none`, `status: OK`**.
- Permissions: exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `disallowed: none`, `status: OK`).
- Release cleartext checks: `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: **`[]`**.
- DEX/properties/XML/JSON scan (`AIza…`, `GEMINI_API_KEY`, `JWT_SECRET`, `sk-ant-`, `generativelanguage.googleapis.com`, `com/google/genai`): **`[]` (zero hits)**.

## 5. Open manual & hardware tracks (not fabricated)

- `S12-09`–`S17-09` manual walkthroughs (`PENDING MANUAL`).
- `S18-08` manual walkthrough including live Gemini gateway UX, TalkBack on `"Added by AI"` badge & Settings gateway URL editor (`PENDING MANUAL`).
- Local `backend/agent-gateway/.env` model note: `gemini-helium` timed out in live smoke testing; user has an unstaged `.env.example` update switching to `gemini-3.5-flash-lite` (kept untouched outside Sprint 18 PRs).
- GitHub issue `#63`: active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
