# Sprint 20 Review — Autopilot v4, `backend/tools/` SymPy Solver & Play Beta Readiness (`v0.12.0`)

- **Date:** `2026-12-26`
- **Target release:** `v0.12.0` (`versionCode = 11`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#319` (`87c589a`), `#320` (`3ff76f1`), `#321` (`1ae76f8`), `#322` (`c80f239`), `#323` (`956992d`), `#324` (`d94e072`), `#325` (`9fc0dd3`), plus `S20-08` (this PR)
- **Backend checks (`CI/Backend`):**
  - `backend/tools/` (`chalkmate-tools`, SymPy `1.14.0`, BSD-3-Clause, AST-whitelisted parser): `ruff check .` (0 errors), `mypy` strict (0 issues in 2 source files), `pytest -v` (**20/20 PASS**, `0.15 s`).
  - `backend/agent-gateway/`: `ruff check .` (0 errors), `mypy` strict (0 issues in 9 source files), `pytest -v` (**15/15 PASS**, `0.45 s`, incl. `POST /v1/tools/math/solve` 401/200/422/429 and zero raw expression logging).
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` stays `1.1`, zero Room migrations, exact 6 allow-listed release permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: `[]`.

## 1. Key changes in `S20-08`

- Added the Autopilot journey (`Open` → `Math example` chip → `Back`) to `baselineprofile/src/main/kotlin/com/chalkmate/baselineprofile/BaselineProfileGenerator.kt` and regenerated checked-in profiles on `SM-M526B`:
  - `baseline-prof.txt`: **`33,418`** rules (`+1,559` added / `4.53%`, `-1,014` removed / `2.94%`, vs `32,873`).
  - `startup-prof.txt`: **`24,180`** rules (`+266` added / `1.09%`, `-191` removed / `0.78%`, vs `24,105`).
- Replaced the default Android Studio green robot launcher template (approved by product owner) with the Chalkmate slate/chalk/amber-spark artwork across `ic_launcher_background.xml`, `ic_launcher_foreground.xml` (scaled inside `66dp` adaptive safe zone), new `ic_launcher_monochrome.xml` (Android 13+ themed icon), `mipmap-anydpi-v26/ic_launcher{,_round}.xml`, all `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.webp` (visually verified), and promoted `docs/release/chalkmate-icon-512.png`.

## 2. Three-target instrumentation matrix

| Device / AVD | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `SM-M526B` (USB, API 33, `100%`, `32.5 °C -> 36.5 °C`) | **49/49** (`39.8 s`) | **16/16** (`6.1 s`) | **1/1** (`6.6 s`) | **18/18** (`19.1 s`) | **55/56** + retest **1/1** (`1,265.1 s`) | Run with refreshed profiles & new launcher icon. `OfflineV10` (`12.585 s` / `48.275 s`), `OfflineV11` (`18.262 s`), `OfflineV12` (`16.849 s`), `OfflineV8` (`19.622 s` / `24.034 s`). Lone failure was transient input-injection rejection in `ZoomE2eTest#pinchCancelsFingerStrokeAndStylusOnlyOneFingerPans` (`toolType=1 action=2`); solo retest **PASS** (`15.558 s`). |
| `Pixel_Tablet` (API 36, hardware GPU, `9fc0dd3`) | **49/49** (`31.8 s`) | **16/16** (`0.9 s`) | **1/1** (`4.1 s`) | **18/18** (`11.2 s`) | **56/56** (`1,339.8 s`) | Clean single sequential pass (`--max-workers=1`), incl. `OfflineV10` (`15.225 s` / `22.143 s`), `OfflineV11` (`21.329 s`), `OfflineV12` (`20.074 s`). |
| `Api24_Tablet` (API 24, `2560x1600`, `9fc0dd3`) | **48/48** (`26.3 s`) | **16/16** (`0.6 s`) | **1/1** (`2.7 s`) | **18/18** (`9.3 s`) | **53/56** + retest **1/1** (`1,226.6 s`) | `OfflineV8` (`11.504 s` / `24.214 s`), `OfflineV10` (`8.363 s` / `17.176 s`), `OfflineV11` (`17.656 s`), `OfflineV12` (`16.480 s`). 2 known `am kill` skips. Lone failure was known API 24 `StaleObjectException` in `PowerToolsE2eTest#zOrderBringToFrontAndSendToBackSupportUndo`; solo retest **PASS** (`21.667 s`). |

## 3. `StartupBenchmark` (`SM-M526B`, USB, `100%`, `36.5 °C` end temp, **9/9 PASS**)

| Benchmark | `v0.11.0` TTFD | `v0.12.0` TTID | `v0.12.0` TTFD | Delta vs `v0.11.0` | vs `None` baseline |
| --- | ---: | ---: | ---: | ---: | ---: |
| `coldStartupHomeFiftyBoardsProfile` | `365.2 ms` | `246.9 ms` | **`367.8 ms`** | `+2.6 ms` | **`-86.9 ms`** (`454.7 ms`) |
| `coldStartupEmptyBoardProfile` | `541.5 ms` | `314.9 ms` | **`577.4 ms`** | `+35.9 ms` | `+21.9 ms` (`555.5 ms`) |
| `coldStartupSeededBoardProfile` | `547.2 ms` | `310.4 ms` | **`581.9 ms`** | `+34.7 ms` | **`-63.4 ms`** (`645.3 ms`) |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,115.0 ms` | `308.8 ms` | **`1,172.8 ms`** | `+57.8 ms` | **`-72.6 ms`** (`1,245.4 ms`) |
| `coldStartupSeededBoardTimeToInteractive` | `1,129.1 ms` | `312.4 ms` | **`1,173.0 ms`** | `+43.9 ms` | — |

Thermal note: `SM-M526B` finished the back-to-back instrumentation suite + benchmark at `36.5 °C` (vs `31.8–35.9 °C` in `S19-07`), accounting for the `~35–58 ms` thermal offset on board launches while `Home50` stayed flat at `367.8 ms` (`-86.9 ms` vs `None`).

## 4. Final release APK & secret/manifest audit

- `:app:assembleRelease` (with refreshed Baseline Profile + new launcher icon): **`38,866,280 B`** (**`+5,420 B`** / `+5.3 KB` vs `v0.11.0` `38,860,860 B`).
- `android:allowBackup="false"`: **`1`** (`allowBackup="true"`: **`0`**).
- `testpdfprovider`: **`0`**; `BenchmarkSeedProvider`: **`offenders: none`, `status: OK`**.
- Permissions (`release-allowed-permissions.txt`): exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `disallowed: none`, `status: OK`).
- Release cleartext checks: `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`, `network_security_config` entries in release APK: **`[]`**.
- DEX/properties/XML/JSON scan (`AIza…`, `GEMINI_API_KEY`, `JWT_SECRET`, `sk-ant-`, `generativelanguage.googleapis.com`, `com/google/genai`, `sympy`): **`[]` (zero hits)**.

## 5. Open manual & external Play Console items (not fabricated)

- `S12-09`–`S19-08` and `S20-09` manual walkthroughs (`PENDING MANUAL`).
- Play Console owner steps: `1024 × 500` feature graphic, public HTTPS privacy-policy URL, Data safety & IARC forms, phone/tablet store screenshots, and Internal Testing upload of `chalkmate-v0.12.0.aab`.
- Local `backend/agent-gateway/.env` model note: `gemini-helium` timed out in earlier live smoke testing; user has an unstaged `.env.example` edit switching `GEMINI_MODEL` to `gemini-3.5-flash-lite` (kept untouched outside Sprint 20 PRs).
- GitHub issue `#63`: active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
