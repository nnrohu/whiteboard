# 0017: Autopilot v1 — Google Gemini gateway, beta JWT auth, and `agent-tools` 1.0

- Status: Accepted
- Date: 2026-12-25
- Deciders: product owner, A0, A4, A9

## Context

Chalkmate has shipped Offline Classroom `v0.1.0`–`v0.8.0` (`canvas-ops` `1.6`, Room schema v2, exact 6 allow-listed release permissions under ADR 0015 and ADR 0016, `android:allowBackup="false"`). ADR 0003 requires every cloud AI call to go through `backend/agent-gateway`, ADR 0004 selects Ktor client (OkHttp engine) in `core:network`, and ADR 0005 selects Python + FastAPI for `backend/agent-gateway`.

Three open product decisions from `docs/architecture.md` remained before starting Autopilot:
1. First cloud model provider behind the gateway's provider interface.
2. Beta authentication and per-teacher cost-cap model.
3. Hosting target for the first vertical slice.

We also need the first versioned tool-call contract (`contracts/agent-tools.schema.json` `1.0`) shared between `backend/agent-gateway` and `core:ai`.

## Decision

1. **First provider:** `backend/agent-gateway` wires **Google Gemini** via the official `google-genai` Python SDK (Apache-2.0; never the deprecated `google-generativeai` package) behind an `LlmProvider` interface, alongside a deterministic `MockLlmProvider` for unit tests, contract tests, and offline local dev.
2. **Beta authentication & quotas:** the gateway exposes `POST /v1/auth/beta-token` to issue short-lived signed JWTs (PyJWT, HS256 with server-side secret from env; no user accounts or student data) scoped to an opaque anonymous device ID, protected by per-device rate limiting and a configurable daily cost cap defaulting to **`$1.00` per teacher/device per UTC day**. The Android app stores the token using Android Keystore AES-GCM + DataStore Preferences (no deprecated `EncryptedSharedPreferences`).
3. **Hosting target (Slice 1):** local development / Docker Compose (`backend/agent-gateway/Dockerfile` and `compose.yaml`) first; cloud deployment (e.g. Cloud Run) follows after the vertical slice is verified.
4. **Tool contract (`contracts/agent-tools.schema.json` `1.0`):** strict Draft 2020-12 JSON Schema (`unevaluatedProperties: false`) covering six additive/safe classroom tools:
   - `create_page`
   - `set_page_background`
   - `set_page_title`
   - `add_text`
   - `add_shape`
   - `add_equation`
   Destructive tools (`remove_element`, `remove_page`), board renames, and raw image bytes are excluded in `1.0`. Every tool call is validated server-side (`jsonschema` Draft 2020-12) and again client-side in `core:ai` before mapping to `Author.Ai(runId)` `CanvasOp`s.
5. **Human-in-the-loop write rule:** Autopilot never writes directly to the board while streaming. It presents a structured draft preview and appends `Author.Ai(runId)` `CanvasOp`s through `OpLogWriter` **only** when the teacher taps **`Accept & apply`**.
6. **Zero secrets & unchanged Android permissions:** zero API keys, Gemini SDKs, or cloud credentials ship inside the APK; Android continues using the exact 6 allow-listed permissions from ADR 0015 and ADR 0016, and offline classrooms stay fully usable with zero login requirement.
7. **Approved dependencies:**
   - Android (`gradle/libs.versions.toml`, `core:network` only per `ARCH-003`): Ktor `3.6.3` (`ktor-client-core`, `ktor-client-okhttp`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-sse`, `ktor-client-websockets`, and `ktor-client-mock` for tests).
   - Backend (`backend/agent-gateway/pyproject.toml`, Python `>=3.12` via `uv`): `fastapi` (native `fastapi.sse.EventSourceResponse`), `uvicorn[standard]`, `pydantic`, `google-genai`, `jsonschema`, `pyjwt`, `httpx`; dev: `pytest`, `pytest-asyncio`, `ruff`, `mypy`.

## Consequences

- Both Kotlin (`:contracts:test`, `core:ai`) and Python (`backend/agent-gateway/tests/`) validate against the same `contracts/agent-tools.schema.json` and `contracts/fixtures/agent-tools/`.
- `contracts/canvas-ops.schema.json` remains `1.6` with zero Room schema migration.
- `threat-model.md`, `teacher-beta-checklist.md`, and `play-store-listing.md` must be updated in Sprint 17 (`S17-07`) to cover the gateway trust boundary, beta JWT, Gemini data disclosure, and cost cap.
- `Author.Ai(runId)` ops are currently non-undoable in `UndoRedoHistory` (`UndoRedoHistory.kt:143,194,224`); explicit draft review + Accept/Discard protects teachers in Slice 1, and group-undo for accepted AI runs may be added in a future ADR.
- A separate `backend` CI job validates Python lint, type checks, and contract/unit tests without slowing down Android-only PRs.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Anthropic Claude first | Valid future provider behind `LlmProvider`, but product owner chose Google Gemini first. |
| Full Google Sign-In / OIDC accounts in Sprint 17 | Adds sign-in friction and privacy/account-deletion surface before verifying the core Autopilot review loop. |
| `EncryptedSharedPreferences` (`security-crypto`) | Deprecated in `1.1.0-alpha07+`; Android Keystore AES-GCM + DataStore avoids deprecated APIs (`-Werror`) and main-thread I/O. |
| Allow destructive AI tools (`remove_page`, `remove_element`) | Higher risk in classrooms for Slice 1; additive lesson drafting + teacher review is safer. |

## References

- [ADR 0003: The app reaches cloud AI models only through our backend](0003-ai-only-via-backend.md)
- [ADR 0004: Ktor client on OkHttp engine](0004-ktor-http-client.md)
- [ADR 0005: Python with FastAPI](0005-python-fastapi-backend.md)
- [Ktor 3.6.3](https://ktor.io/docs/client-create-and-configure.html)
- [FastAPI Server-Sent Events](https://fastapi.tiangolo.com/tutorial/server-sent-events/)
- [Google Gen AI Python SDK](https://github.com/googleapis/python-genai)
- [jsonschema Draft 2020-12](https://python-jsonschema.readthedocs.io/en/stable/)
