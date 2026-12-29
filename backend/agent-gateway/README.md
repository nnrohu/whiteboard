# Chalkmate Agent Gateway

**Owner:** A4 AI runtime / A9 Security · **Layer:** Backend (`backend/agent-gateway/`)

FastAPI service that mediates all cloud AI calls for Chalkmate Autopilot ([ADR 0003](../../docs/adr/0003-ai-only-via-backend.md), [ADR 0005](../../docs/adr/0005-python-fastapi-backend.md), [ADR 0017](../../docs/adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)).

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/healthz` | Readiness probe (`status`, `provider`, `schemaVersion`). |
| `POST` | `/v1/auth/beta-token` | Mints a short-lived HS256 JWT scoped to an opaque anonymous `dev_*` device ID (rate-limited). |
| `POST` | `/v1/agent/run` | Streams Server-Sent Events (`run_started`, `status`, `tool_call`, `completed`, `error`) using native FastAPI `EventSourceResponse`. Every `tool_call` is validated against `contracts/agent-tools.schema.json` Draft 2020-12 before leaving the server. |
| `POST` | `/v1/tools/math/solve` | JWT-protected, rate-limited deterministic math solver backed by `backend/tools/` (AST-whitelisted SymPy, `evaluate`/`simplify`/`factor`/`expand`/`solve`/`differentiate`/`integrate`, 5 s timeout, zero raw expression logging). |

## Local development

```bash
cd backend/agent-gateway
cp .env.example .env
uv sync
uv run uvicorn chalkmate_gateway.main:app --reload --port 8080
```

Default mode uses `LLM_PROVIDER=mock` (deterministic offline lesson outlines, zero external calls). To test live Google Gemini, set `LLM_PROVIDER=gemini` and `GEMINI_API_KEY=...` in `.env` (never commit `.env`).

## Docker Compose

```bash
cd backend/agent-gateway
docker compose up --build
```

## Persistence & logging (`S18-04`)

- Set `GATEWAY_STATE_DB` (default `:memory:` for unit tests; `/data/gateway_state.db` in `compose.yaml` on the `gateway-state` volume) to persist per-device sliding-window rate limits and the `$1.00/UTC day` spend cap across container restarts using SQLite WAL mode.
- Set `GEMINI_REQUEST_TIMEOUT_SECONDS` (default `45`) so stalled upstream model calls emit SSE `error` (`kind="timeout"`) promptly instead of hanging.
- Multi-page `agent-tools` `1.1` drafts link newly created pages via `tempPageId` (`tmp_...`); the gateway checks schema conformance plus per-run declaration order, duplicate IDs, and snapshot `pageId` existence before emitting any `tool_call`.
- `GeminiLlmProvider` runs a bounded 1-turn server-only `verify_math` tool loop (`MAX_VERIFY_MATH_CALLS = 4`, never forwarded to Android clients) backed by `backend/tools/` (`S22-03`, `S23-05`).
- The gateway emits single-line structured JSON events (`beta_token_issued`, `beta_token_rate_limited`, `beta_token_rejected`, `math_solve_completed`, `math_solve_rejected`, `math_solve_failed`, `verify_math_completed`, `verify_math_rejected`, `agent_run_rejected`, `agent_run_completed`, `agent_run_failed`, `tool_call_dropped`) with hashed device fingerprints (`device_id_hash`) and timings. Prompts, raw math expressions, board snapshots, JWTs, and API keys are never logged.

## Checks

```bash
cd backend/agent-gateway
uv run ruff check .
uv run mypy
uv run pytest
```

## Lightsail production beta (`deploy/`)

The beta gateway runs over Let's Encrypt HTTPS at `https://3.6.120.164.sslip.io` (`ap-south-1`, `uv` + hardened `systemd` + Caddy, zero secrets in git; secrets live strictly in `/etc/chalkmate-gateway/gateway.env` with `GEMINI_MODEL=gemini-3.5-flash-lite`).

- [`deploy/Caddyfile.lightsail`](deploy/Caddyfile.lightsail) — unbuffered SSE (`flush_interval -1`), HSTS, `nosniff`, and scanner-path blocking (`/.env*`, `/.ssh*`, `/.git*`, `*.php`, `*.sql`, etc.).
- [`deploy/chalkmate-gateway.service`](deploy/chalkmate-gateway.service) — unprivileged `chalkmate` user, `MemoryMax=384M`, `ProtectSystem=strict`, bound strictly to `127.0.0.1:8080`.
- [`deploy/deploy-lightsail.sh`](deploy/deploy-lightsail.sh) — repeatable code-only redeploy script (leaves `/etc/chalkmate-gateway/gateway.env` untouched).
- [`deploy/backup-gateway-state.sh`](deploy/backup-gateway-state.sh) — online SQLite WAL backup via Python `sqlite3.backup()` with 14-day retention (`cron` daily on host).
- [`deploy/healthcheck.sh`](deploy/healthcheck.sh) — verifies local/public `/healthz`, systemd state, and scanner `404` rule.

> Before public Google Play GA (`1.0.0`), migrate off `sslip.io` to a publisher-owned custom domain (see [docs/release/play-v1-readiness-checklist.md](../../docs/release/play-v1-readiness-checklist.md)).
