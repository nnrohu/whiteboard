# 0005: The backend is written in Python with FastAPI

- Status: Accepted
- Date: 2026-12-18
- Deciders: product owner, A0, A4, A9

## Context

ADR 0003 puts every cloud model call behind our backend: `backend/agent-gateway` (auth, quotas,
prompts, tool registry, safety filters) and `backend/tools` (maths solver, curriculum lookup, PDF
export). The plan left its language open: Kotlin with Ktor, or Python with FastAPI.

The backend must:

- call model providers (the first provider is still an open decision),
- check worked maths answers; the plan names SymPy for the solver,
- validate every tool call against the JSON Schemas in `contracts/` (ADR 0002),
- stream agent output to the app over SSE or WebSockets (ADR 0004).

## Decision

1. `backend/agent-gateway` and `backend/tools` are Python services built with
   [FastAPI](https://fastapi.tiangolo.com/).
2. Request and response models are Pydantic models. FastAPI validates them and publishes an OpenAPI
   description.
3. The JSON Schemas in `contracts/` stay the source of truth shared with the app. The backend
   validates against them with the `jsonschema` library (Draft 2020-12), not against hand-copied
   models.
4. Streaming uses FastAPI's `EventSourceResponse` for SSE and its WebSocket routes.
5. Provider calls use each provider's own Python SDK, behind one interface in the gateway, so the
   provider can change without touching the app (ADR 0003).

## Consequences

- The maths solver uses SymPy directly, in the same language as the gateway. The candidate
  providers (Anthropic, Google Gen AI) both publish Python SDKs.
- The app and the backend share no code. They share only the schemas in `contracts/`, which both
  sides test against the same fixtures. A backend contract test suite must reuse
  `contracts/fixtures/` when the backend is scaffolded.
- The repository now has two toolchains: Gradle for the app and Python tooling for `backend/`. A8
  must add Python lint, type checks and tests to CI when `backend/` gets its first code. The Python
  tool choices need their own dependency proposals.
- Agents working on `backend/` follow the same "official docs first" rule, using the FastAPI,
  Pydantic and SDK docs.
- A9 reviews the gateway's auth, quotas and provider calls, as ADR 0003 requires.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Kotlin with Ktor server | Would share Kotlin types and tooling with the app. But SymPy, which the plan names for the maths solver, is a Python library, so `backend/tools` would need Python anyway. The app and backend already share contracts as JSON Schema, so sharing Kotlin types adds little. |

## References

- [FastAPI features](https://fastapi.tiangolo.com/features/) (Pydantic validation, OpenAPI and JSON Schema, async)
- [FastAPI: Server-Sent Events](https://fastapi.tiangolo.com/tutorial/server-sent-events/) and [WebSockets](https://fastapi.tiangolo.com/advanced/websockets/)
- [FastAPI licence (MIT)](https://github.com/fastapi/fastapi)
- [SymPy](https://github.com/sympy/sympy) (symbolic maths in Python, BSD licence)
- [jsonschema for Python](https://python-jsonschema.readthedocs.io/en/stable/) (Draft 2020-12 support)
- [Anthropic Python SDK](https://github.com/anthropics/anthropic-sdk-python) and [Google Gen AI Python SDK](https://github.com/googleapis/python-genai)
