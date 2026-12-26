# Sprint 21 Review — Built-In Beta Gateway Default, Health Check & Lightsail Ops (`v0.13.0`)

- **Date:** `2026-12-26`
- **Target release:** `v0.13.0` (`versionCode = 12`, `applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Merged PRs:** `#328` (`4c17c0b`), `#329` (`6494017`), `#330` (`2d5d1c2`), `#331` (`de03a0d`), `#332` (`f9b6322`), plus `S21-06` (this PR)
- **Contract / Room / Permission invariants:** `canvas-ops` stays `1.6`, `agent-tools` stays `1.1`, zero Room migrations, zero new Android dependencies, exact 6 allow-listed release permissions (`status: OK`), `android:allowBackup="false"`, `testpdfprovider = 0`, `BenchmarkSeedProvider` offenders: `none`, release `networkSecurityConfig = 0`, `usesCleartextTraffic = 0`.

## 1. Live Lightsail backend (`https://3.6.120.164.sslip.io`)

- Co-hosted on `sarkariai-worker-prod-mumbai-01` (`ap-south-1`, static IP `3.6.120.164`, unprivileged `chalkmate` user, `uv` + `systemd`, zero Docker RAM overhead); `sarkariai-worker.service` and `sarkariai-agy-runner.service` left untouched and `active`.
- Repeatable configs committed under `backend/agent-gateway/deploy/` (`Caddyfile.lightsail`, `chalkmate-gateway.service`, `backup-gateway-state.sh`, `healthcheck.sh`, `deploy-lightsail.sh`).
- Live HTTPS verification (`2026-12-26T15:18:50Z`):
  - `GET https://3.6.120.164.sslip.io/healthz` -> **`HTTP/2 200`**, `strict-transport-security: max-age=31536000; includeSubDomains`, `x-content-type-options: nosniff`, `{"status":"ok","provider":"gemini","schemaVersion":"1.1"}`.
  - `GET https://3.6.120.164.sslip.io/.env` -> **`404`** (dropped at Caddy before hitting uvicorn).
- Live `SM-M526B` debug build check (`Settings -> Autopilot AI`, clean install via `pm clear com.advik.whiteboard`):
  - Pre-filled URL: **`https://3.6.120.164.sslip.io`**.
  - All three buttons (`Save URL`, `Test connection`, `Clear`) fit cleanly on a single row with zero clipping.
  - Tapping **`Test connection`** returned **`Connected · gemini · v1.1`**.

## 2. Three-target instrumentation matrix (`--max-workers=1`)

| Device / AVD | `:core:data` | `:core:ink` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `Pixel_Tablet` (API 36, `f9b6322`) | **16/16** (`1.0 s`) | **49/49** (`31.5 s`) | **1/1** (`4.1 s`) | **18/18** (`11.1 s`) | **56/56** (`1,208.5 s`) | Clean single sequential pass. `OfflineV9` (`17.009 s` / `8.103 s`), `OfflineV10` (`15.448 s` / `22.628 s`), `OfflineV11` (`22.392 s`), `OfflineV12` (`20.507 s`). |
| `SM-M526B` (USB, API 33, `100%`, `31.9 °C -> 35.8 °C`, `f9b6322`) | **16/16** (`6.0 s`) | **49/49** (`40.1 s`) | **1/1** (`6.6 s`) | **18/18** (`19.3 s`) | **56/56** (`1,312.5 s`) | Clean single sequential pass, zero retries. `OfflineV9` (`16.533 s` / `13.758 s`), `OfflineV10` (`15.106 s` / `53.266 s`), `OfflineV11` (`22.088 s`), `OfflineV12` (`21.252 s`). |
| `Api24_Tablet` (API 24, `2560x1600`, `f9b6322`) | **16/16** (`2.8 s`) | **47/48** + retest **1/1** (`1.1 s`) | **1/1** (`2.7 s`) | **18/18** (`9.2 s`) | **53/56** + retest **1/1** (`761.7 s`) | All `OfflineV8`–`V12` passed cleanly (`OfflineV8` `7.826 s` / `11.580 s`, `OfflineV9` `4.503 s` / `9.270 s`, `OfflineV10` `5.957 s` / `13.800 s`, `OfflineV11` `13.397 s`, `OfflineV12` `11.779 s`). 2 known `am kill` skips. `InkPresentSurfaceTest#quickMarkupDrawsAndClearsByTokenAndPageChange` hit the tight fixed `100 ms` sleep on API 24 (`InkPresentSurfaceTest.kt:259`; `laserTrail...` also flaked once right after boot), solo retest **PASS** (`1.1 s`). Lone E2E failure was known API 24 `StaleObjectException` in `PowerToolsE2eTest#zOrderBringToFrontAndSendToBackSupportUndo`; solo retest **PASS** (`11.737 s`). |

## 3. Release APK & secret/manifest audit (`f9b6322`)

- `:app:assembleRelease`: **`38,867,624 B`** (**`+1,344 B`** vs `v0.12.0` `38,866,280 B`).
- `release-allowed-permissions.txt`: exact 6 allow-listed (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `disallowed: none`, `status: OK`).
- `release-no-benchmark-seed.txt`: `offenders: none`, `status: OK`.
- Merged release manifest: `android:allowBackup="false"`, zero `networkSecurityConfig`, zero `usesCleartextTraffic`, zero `testpdfprovider`, zero `BenchmarkSeedProvider`, zero `debuggable`.
- DEX/manifest scan: `GEMINI_API_KEY = 0`, `AIza* = 0`, `JWT_SECRET = 0`, `sympy|chalkmate_tools = 0`, `google.genai|generativelanguage = 0`, `testpdfprovider = 0`, `BenchmarkSeedProvider = 0`. `3.6.120.164` appears **only** as `https://3.6.120.164.sslip.io` (`AppModule` binding + `GatewayDefaultEndpoint.toString()`).

## 4. Follow-ups & open manual/external items (not fabricated)

- **Test-stability follow-up:** Replace fixed `100 ms` sleeps in `core/ink/src/androidTest/.../InkPresentSurfaceTest.kt` (`quickMarkupDrawsAndClearsByTokenAndPageChange` and `laserTrail...`) with bounded polling to eliminate API 24 cold-frame flakes.
- **Manual walkthroughs:** `S12-09`–`S20-09` and `S21-07` (`PENDING MANUAL`, incl. TalkBack & live Gemini Autopilot draft verification on physical hardware).
- **Play Console / GA readiness (`docs/release/play-v1-readiness-checklist.md`):** custom domain migration off `3.6.120.164.sslip.io`, dedicated host/distributed rate-limit store before scaling, `1024 × 500` feature graphic, public HTTPS privacy policy URL, Data safety & IARC forms, real device screenshots, and Internal Testing upload.
- **GitHub issue `#63`:** active-stylus tablet (`D1`), projector (`C2`), and reference device selection.
- **Host hygiene (left untouched outside PRs):** unstaged `backend/agent-gateway/.env.example` and idle AWS key pair `chalkmate-gateway-mumbai`.
