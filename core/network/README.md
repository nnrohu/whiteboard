# core:network

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Client for our backend: auth, requests and streaming (SSE/WebSocket). The only module that touches HTTP. Never calls model providers directly (ADR 0003).

## Public API
Types other modules may use live in `com.chalkmate.core.network.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:network:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
