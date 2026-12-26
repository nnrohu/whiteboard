# ADR 0021: Pre-configured Lightsail beta gateway default, explicit clear sentinel, and `/healthz` check

- **Status:** Accepted (2026-12-26)
- **Date:** 2026-12-26
- **Context:** Sprint 21 (`v0.13.0`), updating the default-endpoint posture from [ADR 0017](0017-autopilot-v1-gemini-gateway-and-agent-tools.md)

## Context

In Sprints 17–20 (`v0.9.0`–`v0.12.0`), no hosted Chalkmate gateway existed, so `DataStoreGatewayEndpointRepository` defaulted to `null` and testers had to type a URL manually in `Settings`. On `2026-12-26`, the Chalkmate agent gateway went live over HTTPS (Let's Encrypt via Caddy) at `https://3.6.120.164.sslip.io` on AWS Lightsail (`ap-south-1`, static IP `3.6.120.164`).

The product owner requested (`b+c` for Sprint 21):
1. Pre-configure `https://3.6.120.164.sslip.io` as the built-in default gateway URL so Autopilot works immediately on fresh installs, while still allowing teachers to override or clear it permanently.
2. Add a **`Test connection`** action in `Settings -> Autopilot AI` calling `GET /healthz`.
3. Harden the Lightsail host with Caddy scanner-path blocking, online SQLite WAL backups, and repeatable deploy/health scripts in `backend/agent-gateway/deploy/`.

## Decision

1. **Built-in default with persistent explicit clear:**
   - Add `GatewayDefaultEndpoint(val baseUrl: String? = null)` in `core:network/api` (mirroring `GatewayLoopbackPolicy`).
   - `app`'s `AppModule` supplies `GatewayDefaultEndpoint(baseUrl = "https://3.6.120.164.sslip.io")` (`minSdk = 24`, HTTPS enforced; release `GatewayLoopbackPolicy` remains strictly `false`).
   - In `DataStoreGatewayEndpointRepository`, an **absent** `gateway_base_url` preference key resolves to the default URL; tapping **`Clear`** writes an empty string sentinel (`""`) so opting out persists across restarts and never silently snaps back to the default.
   - **Privacy boundary unchanged:** zero data leaves the device on launch, drawing, or browsing. Requests occur **only** when the teacher explicitly taps **`Test connection`** in `Settings` or **`Draft lesson`** in `Autopilot`.
2. **Gateway health-check port (`open/closed`):**
   - Add `GatewayHealthStatus` + `GatewayHealthClient` (`KtorGatewayHealthClient` reusing `HttpClientEngine` and `GatewayConfig.validatedBaseUrl()`, `10 s` timeout, `GET /healthz`) in `core:network`.
   - Add pure-Kotlin `GatewayHealthResult` + `GatewayHealthChecker` in `core:domain` and `FakeGatewayHealthChecker` in `core:testing`; wire them in `app` and `@BindsOptionalOf` in `feature:settings`.
3. **Production-readiness note for `sslip.io`:**
   - `https://3.6.120.164.sslip.io` is a beta endpoint tied to one Lightsail static IP. Before public Google Play GA (`1.0.0`), migrate to a custom domain owned by the publisher (e.g. `api.chalkmate.<tld>`) so TLS and endpoint routing survive host changes.

## Consequences

- **Positive:** Fresh beta installs can try Autopilot immediately without typing a URL; teachers retain full opt-out (`Clear`) and override control; `Test connection` gives fast diagnostics before drafting.
- **Negative / trade-off:** Fresh installs no longer show `AI gateway not configured` until a teacher clears the URL; `OfflineV9`–`V12` E2E tests explicitly clear or open `Settings` from the Board toolbar; Play listing / threat model updated transparently.

## Options considered

- **Keep `baseUrl = null` and add a one-tap preset chip:** considered (Option A), but product owner explicitly selected Option B (`b+c`).
- **Return default on `prefs.remove(KEY_BASE_URL)`:** rejected — tapping `Clear` would silently re-enable the default endpoint on the next read or restart.
