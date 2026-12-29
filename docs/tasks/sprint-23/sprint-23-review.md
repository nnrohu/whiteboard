# Sprint 23 Review — Interactive Geometry Toolbox, Math Solver v2 & Reliability (`v0.15.0`)

- **Date:** `2026-12-29`
- **Target release:** `v0.15.0` (`versionCode = 14`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#345` (`846b239`), `#346` (`8368e43`), `#347` (`991a53d`), `#348` (`b3cb79e`), `#349` (`6d7c522`), `#350` (`0ba5c46`), `#351` (`bd33df5`), `#352` (`f3b3f06`)
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` stays `1.1`, zero Room migrations, zero new Android dependencies, exact 6 allow-listed release permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`.

## 1. Live Lightsail backend (`https://3.6.120.164.sslip.io`)

- Deployed `S23-05` (`6d7c522`) adding AST-whitelisted `factor` (`sympy.factor`) and `expand` (`sympy.expand`) operations to `backend/tools/` (`chalkmate-tools`) and `backend/agent-gateway/` (`POST /v1/tools/math/solve` + server-only `verify_math` declaration) while leaving `sarkariai-worker.service` and `sarkariai-agy-runner.service` untouched and `active`.
- Live HTTPS verification (`2026-12-29`):
  - `chalkmate-gateway.service`, `caddy.service`, `sarkariai-worker.service`, and `sarkariai-agy-runner.service`: all **`active`**.
  - `GET /healthz` -> **`200`** (`{"status":"ok","provider":"gemini","schemaVersion":"1.1"}`).
  - `POST /v1/auth/beta-token` (with `dev_` ID) -> **`200`**.
  - `POST /v1/tools/math/solve`:
    - `factor` (`x^2 - 5*x + 6`) -> **`200`** `'(x - 3)*(x - 2)'`
    - `expand` (`(x + 2)^2`) -> **`200`** `'x**2 + 4*x + 4'`
  - `journalctl -u chalkmate-gateway.service` confirmed zero raw math expressions logged.
- Note for ops: `deploy-lightsail.sh`'s `sleep 3` returned slightly before uvicorn cold-start completed (`~5 s`); service came up cleanly with zero errors.

## 2. Three-target instrumentation matrix (`--max-workers=1`)

| Device / AVD | `:core:data` | `:core:ink` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `SM-M526B` (USB, Android 13) | **16/16** (`15 s`) | **49/49** (`51 s`) | **1/1** (`16 s`) | **18/18** (`65 s`) | **58/58** (`1,391 s`) | **142/142 green** on USB physical device (zero failures, zero skips), including `OfflineV14GeometryToolboxE2eTest`. |
| `Pixel_Tablet` (API 36) | **16/16** (`5 s`) | **49/49** (`35 s`) | **1/1** (`8 s`) | **18/18** (`30 s`) | **58/58** (`908 s`) | **142/142 green** (zero failures, zero skips), including `OfflineV14GeometryToolboxE2eTest`. |
| `Api24_Tablet` (API 24) | **16/16** (`5 s`) | **48/48** (`29 s`) | **1/1** (`8 s`) | **18/18** (`96 s`) | **55/58** (`1,794 s`) + solo **1/1** (`38 s`) | `2` known `am kill` skips; `OfflineV14GeometryToolboxE2eTest` passed (`59.740 s`); `reorderPagesPersistsAcrossForceStopAndSupportsUndo` passed (`19.4 s`). Single transient failure `BoardSprint2E2eTest#stylusOnlyBlocksFingerAllowsStylusAndSurvivesForceStop` (`Expected hint 'Stylus only is on'`) passed **1/1** solo immediately after (`38 s`). |

## 3. Release APK & secret/manifest audit (`f3b3f06`)

- `:app:assembleRelease :app:checkReleaseAllowedPermissions :app:checkReleaseNoBenchmarkSeedProvider :app:lintDebug` — **`BUILD SUCCESSFUL in 1m 7s`**.
- APK size: **`38,931,828 B`** (**`+40,700 B`** vs `v0.14.0` `38,891,128 B`).
- `release-allowed-permissions.txt`: exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
- Merged release manifest: `android:allowBackup="false"`, zero `networkSecurityConfig`, zero `usesCleartextTraffic`, zero `testpdfprovider`, zero `BenchmarkSeedProvider`.
- DEX scan (`3` DEX files): `FORBIDDEN_HITS = {}` (zero `AIza`, `GEMINI_API_KEY`, `generativelanguage`, `sympy`, `mpmath`, `google.genai`); `IP_STRINGS` contains **only** `https://3.6.120.164.sslip.io`.

## 4. Follow-ups & open manual/external items (not fabricated)

- **Manual walkthroughs:** `S4-18`–`S22-08` and `S23-09` (`PENDING MANUAL`, incl. TalkBack on Geometry Box handles/tray, live `Factor`/`Expand` -> `Use as input` -> `Ask Autopilot to explain`, and live Android 16 OEM check).
- **Ops polish:** Increase `deploy-lightsail.sh` health probe wait from `sleep 3` to a bounded retry loop (`15 s`) for uvicorn cold start.
- **Deferred Geometry Box item:** Set Square (`45°/30°–60°`).
- **Play Store / marketing launch kit:** paused by product owner until requested to resume (`docs/release/play-v1-readiness-checklist.md`).
- **GitHub issue `#63`:** active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
- **Host hygiene (left untouched outside PRs):** unstaged `backend/agent-gateway/.env.example`.
