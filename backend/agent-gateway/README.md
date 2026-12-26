# Chalkmate Agent Gateway

**Owner:** A4 AI runtime / A9 Security · **Layer:** Backend (`backend/agent-gateway/`)

FastAPI service that mediates all cloud AI calls for Chalkmate Autopilot ([ADR 0003](../../docs/adr/0003-ai-only-via-backend.md), [ADR 0005](../../docs/adr/0005-python-fastapi-backend.md), [ADR 0017](../../docs/adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)).

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/healthz` | Readiness probe (`status`, `provider`, `schemaVersion`). |
| `POST` | `/v1/auth/beta-token` | Mints a short-lived HS256 JWT scoped to an opaque anonymous `dev_*` device ID (rate-limited). |
| `POST` | `/v1/agent/run` | Streams Server-Sent Events (`run_started`, `status`, `tool_call`, `completed`, `error`) using native FastAPI `EventSourceResponse`. Every `tool_call` is validated against `contracts/agent-tools.schema.json` Draft 2020-12 before leaving the server. |
| `POST` | `/v1/tools/math/solve` | JWT-protected, rate-limited deterministic math solver backed by `backend/tools/` (AST-whitelisted SymPy, `evaluate`/`simplify`/`solve`/`differentiate`/`integrate`, 5 s timeout, zero raw expression logging). |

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
- The gateway emits single-line structured JSON events (`beta_token_issued`, `beta_token_rate_limited`, `beta_token_rejected`, `math_solve_completed`, `math_solve_rejected`, `math_solve_failed`, `agent_run_rejected`, `agent_run_completed`, `agent_run_failed`, `tool_call_dropped`) with hashed device fingerprints (`device_id_hash`) and timings. Prompts, raw math expressions, board snapshots, JWTs, and API keys are never logged.

## Checks

```bash
cd backend/agent-gateway
uv run ruff check .
uv run mypy
uv run pytest
```
