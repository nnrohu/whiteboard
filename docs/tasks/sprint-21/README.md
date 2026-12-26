# Sprint 21: Built-In Beta Gateway Default, Health Check & Lightsail Ops (`v0.13.0`)

Tasks for [docs/specs/sprint-21-default-gateway-and-ops.md](../../specs/sprint-21-default-gateway-and-ops.md) and [ADR 0021](../../adr/0021-default-beta-gateway-and-health-check.md).
Status: **Approved by the product owner, 2026-12-26 (`b+c`).**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S21-01`: `ADR 0021`, Sprint 21 spec, `docs/tasks/sprint-21/README.md`, update `docs/adr/README.md` & `docs/architecture.md` | A0 / A9 | Approved |
| 2 | `S21-02`: Lightsail ops hardening (`backend/agent-gateway/deploy/` Caddyfile scanner blocks, systemd unit, deploy/backup/health scripts, live cron install & verify `sarkariai-*` untouched) | A4 / A8 / A9 | S21-01 |
| 3 | `S21-03`: `GatewayDefaultEndpoint` + `GatewayHealthClient` (`core:network`), `GatewayHealthChecker` (`core:domain`), `FakeGatewayHealthChecker` (`core:testing`), persistent clear sentinel in `DataStoreGatewayEndpointRepository` (`core:data`), `app` binding | A0 / A4 | S21-01 |
| 4 | `S21-04`: `Settings -> Autopilot AI` **`Test connection`** button + status line (`feature:settings`, unit/a11y/light+dark Roborazzi) | A5 / A1 | S21-03 |
| 5 | `S21-05`: Sync `threat-model.md`, `play-store-listing.md`, `teacher-beta-checklist.md`, add `play-v1-readiness-checklist.md`, update `OfflineV9`–`V12` E2E tests | A7 / A9 / A10 | S21-02, S21-04 |
| 6 | `S21-06`: Run `Pixel_Tablet` + `Api24_Tablet` 5-module matrices (plus `SM-M526B` if connected), release APK/manifest/secret/SymPy audit, `sprint-21-review.md` | A0 / A7 / A9 | S21-05 |
| 7 | `S21-07`: `S21-07-results.md` (`PENDING MANUAL`), bump `0.13.0` (`versionCode = 12`), signed GitHub Release `v0.13.0` | A7 / A8 | S21-06 |

## Rules

- `canvas-ops` stays `1.6`; `agent-tools` stays `1.1`; zero Room schema migrations; zero new dependencies.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys/SymPy in APK.
- Leave `sarkariai-*` services untouched and never commit/revert user's unstaged `backend/agent-gateway/.env.example`.
