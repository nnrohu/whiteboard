# Sprint 21 — Built-In Beta Gateway Default, Health Check & Lightsail Ops Hardening (`v0.13.0`)

- Status: **Approved by the product owner, 2026-12-26 (`b+c`)**
- Owner: product owner (drafted by A0 / A4 / A5 / A7 / A8 / A9 / A10)
- Sprint: 21 (targeting signed **`v0.13.0`**, `versionCode = 12`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0019](../adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New dependencies: **none**.

## User goal

1. **Zero-setup beta Autopilot (B):** Ship `https://3.6.120.164.sslip.io` as the built-in default gateway URL (with persistent **`Clear`** opt-out and full custom URL override), plus a **`Test connection`** button in `Settings -> Autopilot AI` hitting `GET /healthz`.
2. **Lightsail backend ops hardening & `v1.0` readiness (C):** Drop internet vulnerability scanners at Caddy before hitting uvicorn, schedule safe online SQLite WAL backups (`gateway_state.db`, 14-day retention), commit repeatable deploy/health/backup configs under `backend/agent-gateway/deploy/` (zero secrets), and add a Play Closed Testing / `v1.0` readiness checklist.

## Acceptance criteria

- [ ] `backend/agent-gateway/deploy/` contains `Caddyfile.lightsail`, `chalkmate-gateway.service`, `deploy-lightsail.sh`, `backup-gateway-state.sh`, and `healthcheck.sh`; live Lightsail host `3.6.120.164` drops scanner paths (`/.env*`, `/.ssh*`, `*.php`, `*.sql`, etc.) at Caddy with `404`, runs online SQLite backup cron, passes `healthcheck.sh`, and leaves `sarkariai-*` services `active`.
- [ ] `DataStoreGatewayEndpointRepository` resolves absent `gateway_base_url` to `GatewayDefaultEndpoint.baseUrl` (`https://3.6.120.164.sslip.io` from `app`), while `setBaseUrl(null)` writes `""` so **`Clear`** persists across restarts.
- [ ] `KtorGatewayHealthClient` (`core:network`) + `GatewayHealthChecker` (`core:domain`) + `FakeGatewayHealthChecker` (`core:testing`) call `GET /healthz` with `10 s` timeout and HTTPS enforcement, wired into `Settings -> Autopilot AI` **`Test connection`** (`>= 48 dp` target, polite live-region feedback, light/dark Roborazzi + a11y checks).
- [ ] `OfflineV9`–`V12` E2E tests pass with the new built-in default (verifying default URL pre-fill, persistent **`Clear`** returning `Autopilot` to offline mode, and existing loopback/multi-page/polish flows).
- [ ] `docs/security/threat-model.md`, `docs/release/play-store-listing.md`, `docs/release/teacher-beta-checklist.md`, and `docs/release/play-v1-readiness-checklist.md` accurately reflect the built-in beta default and remaining human/GA gates.
- [ ] `Pixel_Tablet` & `Api24_Tablet` 5-module matrices pass (`SM-M526B` once connected, or recorded honestly if disconnected), release APK/manifest/secret/SymPy audit passes, and signed `v0.13.0` (`versionCode = 12`) is published on GitHub Releases.

## Out of scope

- Modifying or interrupting `sarkariai-worker.service` / `sarkariai-agy-runner.service`.
- Purchasing/configuring a custom domain (tracked in `play-v1-readiness-checklist.md` prior to public GA).
- `S12-09`–`S20-09` manual walkthroughs, Play Console forms/graphics, and `#63` hardware checks.
