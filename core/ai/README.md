# core:ai

**Owner:** A4 AI runtime · **Layer:** Data

## Purpose
Agent client: sends a board snapshot to our backend, receives tool calls, validates them against `contracts/` and maps them to `CanvasOp`s. Implements `AiProvider`.

## Public API
Types other modules may use live in `com.chalkmate.core.ai.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ai:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
