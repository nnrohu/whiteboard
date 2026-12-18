# app

**Owner:** A0 Architect · **Layer:** Wiring

## Purpose
Application class (Hilt graph root), the single activity and the navigation host that wires features together.

## Public API
None: nothing depends on `app`.

Week 0: empty scaffold. The owner fills in this table as types are added.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
Everything. See [docs/architecture.md](../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :app:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
