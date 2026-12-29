# Sprint 22 Review — Live SymPy Math Solver & Offline Classroom Tools (`v0.14.0`)

- **Date:** `2026-12-29`
- **Target release:** `v0.14.0` (`versionCode = 13`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#335` (`1e74e52`), `#336` (`3118de8`), `#337` (`2590d32`), `#338` (`1c4964f`), `#339` (`da08bde`), `#340` (`6b2096f`), `#341` (`d76b925`), `#342` (`8db4698`)
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` stays `1.1`, zero Room migrations, zero new Android dependencies, exact 6 allow-listed release permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`.

## 1. Live Lightsail backend (`https://3.6.120.164.sslip.io`)

- `S22-03` (`#337`) deployed bounded 1-turn server-side `verify_math` loop (`MAX_VERIFY_MATH_CALLS = 4`, never forwarded to Android clients, raw expressions never logged) to `sarkariai-worker-prod-mumbai-01` while leaving `sarkariai-worker.service` and `sarkariai-agy-runner.service` untouched and `active`.
- Live HTTPS verification (`2026-12-26`):
  - `GET /healthz` -> **`HTTP/2 200`** (`strict-transport-security`, `x-content-type-options: nosniff`, `{"status":"ok","provider":"gemini","schemaVersion":"1.1"}`).
  - Unauthenticated `POST /v1/tools/math/solve` -> **`401`**.
  - `POST /v1/auth/beta-token` (with `dev_` ID) -> **`200`**.
  - `POST /v1/tools/math/solve`:
    - `solve` (`2*x + 5 = 17`) -> **`200`** `x = 6`
    - `simplify` (`(x**2 - 1)/(x - 1)`) -> **`200`** `x + 1`
    - `differentiate` (`x**3 + 2*x`) -> **`200`** `3*x**2 + 2`
  - `GET /.env` -> **`404`**.
- Live real-device check (**vivo `I2404`**, Android 16 / API 36, over 4G against `https://3.6.120.164.sslip.io`):
  - `Add equation` -> typed `2*x+5=17` -> tapped `Solve with SymPy` -> **`Result: x = 6`** rendered in **`2 s`** with 3 numbered steps and `Insert result & steps` button (screenshot visually inspected in dark mode).

## 2. Three-target instrumentation matrix (`--max-workers=1`)

| Device / AVD | `:core:data` | `:core:ink` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `Pixel_Tablet` (API 36) | **16/16** (`1.0 s`) | **49/49** (`36.5 s`) | **1/1** (`4.4 s`) | **18/18** (`13.5 s`) | **57/57** (`d76b925`; `OfflineV13` `19.076 s`) | Clean single pass (wall time included overnight host sleep). Targeted re-run on `#342`: **2/2** (`reorderPages` `15.815 s`, `OfflineV13` `22.048 s`). |
| `Api24_Tablet` (API 24, `2560x1600`) | **16/16** (`0.6 s`) | **48/48** (`24.9 s`) | **1/1** (`2.8 s`) | **18/18** (`9.5 s`) | **54/57** + fix **2/2** | `2` known `am kill` skips. Caught real API 24 regression in `TeachingElementsE2eTest#reorderPagesPersistsAcrossForceStopAndSupportsUndo` (`Search pages` `OutlinedTextField` autofocused after title dialog closed and swallowed first `Back`). Fixed in `#342` (`PageSearchTrigger` expands on tap); targeted re-run **2/2** (`reorderPages` `12.878 s`, `OfflineV13` `21.653 s`). |
| `vivo I2404` (wireless ADB, Android 16, `1080x2408`, `69% -> 65%`, `28.0 °C -> 25.8 °C`) | **16/16** (`4.9 s`) | **49/49** (`51.6 s`) | _Hung on Play Services/GMS `NullBinder`_ | **17/18** (`35.9 s`) | _Wireless ADB dropped offline mid-`OfflineV13`_ | Live `Solve with SymPy` over 4G **PASS (`2 s`)**. Single `:app` failure: `MainActivityUiConfigurationTest#rotationResizeAndThemeSwitchPreserveBoardToolsColoursAndUndoHistory` hit `10 s` recreation wait timeout on vivo OS theme switch (all 17 others incl. `AppManifestSecurityTest`, `AppPdfPageImporterInstrumentedTest`, `MainActivityProcessDeathTest`, `MainActivitySmokeTest` passed). `:core:recognition` and full `:e2e` were **not** re-run due to wireless link drop / GMS stall; re-verify over USB when `SM-M526B` or a USB device is available. |

## 3. Release APK & secret/manifest audit (`8db4698`)

- `:app:assembleRelease :app:checkReleaseAllowedPermissions :app:checkReleaseNoBenchmarkSeedProvider :app:lintDebug` — **`BUILD SUCCESSFUL in 1m 19s`**.
- APK size: **`38,891,128 B`** (**`+23,504 B`** vs `v0.13.0` `38,867,624 B`).
- `release-allowed-permissions.txt`: exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
- Merged release manifest: `android:allowBackup="false"`, zero `networkSecurityConfig`, zero `usesCleartextTraffic`, zero `testpdfprovider`, zero `BenchmarkSeedProvider`.
- DEX scan: zero API keys (`AIza*`), zero `generativelanguage.googleapis`, zero `sympy`/`mpmath`, zero `chalkmate-gateway`; `3.6.120.164` appears **only** as `https://3.6.120.164.sslip.io`.

## 4. Follow-ups & open manual/external items (not fabricated)

- **USB real-device regression pass:** Re-run `:core:recognition` and full `:e2e` (incl. `OfflineV13` and `MainActivityUiConfigurationTest`) over USB once `SM-M526B` or a USB-cabled Android 16 device is attached.
- **Test-stability follow-up (deferred):** Replace fixed `100 ms` sleeps in `core/ink/.../InkPresentSurfaceTest.kt` (`quickMarkup...` / `laserTrail...`) with bounded polling.
- **Manual walkthroughs:** `S4-18`–`S21-07` and `S22-08` (`PENDING MANUAL`, incl. TalkBack & live Gemini `verify_math` math lesson drafting).
- **Play Store / marketing launch kit:** paused by product owner until requested to resume (`docs/release/play-v1-readiness-checklist.md`).
- **GitHub issue `#63`:** active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
- **Host hygiene (left untouched outside PRs):** unstaged `backend/agent-gateway/.env.example` and idle AWS key pair `chalkmate-gateway-mumbai`.
