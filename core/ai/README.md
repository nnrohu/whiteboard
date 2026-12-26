# core:ai

**Owner:** A4 AI runtime · **Layer:** Data

## Purpose
Agent client: sends a board snapshot to our backend, receives tool calls, validates them against `contracts/` and maps them to `CanvasOp`s. Implements `AiProvider`.

## Public API
Types other modules may use live in `com.chalkmate.core.ai.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `GatewayAiProvider` (internal Hilt binding for `AiProvider`) | Serializes sanitized `AiBoardSnapshot`s (zero raw image bytes), streams SSE via `GatewayClient`, validates every `tool_call` strictly against `contracts/agent-tools.schema.json` `1.0`/`1.1` plus per-run `tempPageId`/existing-`pageId` integrity, and fails closed on contract errors (`S17-05`, `S19-03`, ADR 0003, ADR 0017, ADR 0019) |

## Allowed dependencies
`core:domain`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ai:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
