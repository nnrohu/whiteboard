# Chalkmate Agent Gateway

**Owner:** A4 AI runtime / A9 Security · **Layer:** Backend (`backend/agent-gateway/`)

FastAPI service that mediates all cloud AI calls for Chalkmate Autopilot ([ADR 0003](../../docs/adr/0003-ai-only-via-backend.md), [ADR 0005](../../docs/adr/0005-python-fastapi-backend.md), [ADR 0017](../../docs/adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)).

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/healthz` | Readiness probe (`status`, `provider`, `schemaVersion`). |
| `POST` | `/v1/auth/beta-token` | Mints a short-lived HS256 JWT scoped to an opaque anonymous `dev_*` device ID (rate-limited). |
| `POST` | `/v1/agent/run` | Streams Server-Sent Events (`run_started`, `status`, `tool_call`, `completed`, `error`) using native FastAPI `EventSourceResponse`. Every `tool_call` is validated against `contracts/agent-tools.schema.json` Draft 2020-12 before leaving the server. |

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

## Checks

```bash
cd backend/agent-gateway
uv run ruff check .
uv run mypy
uv run pytest
```
