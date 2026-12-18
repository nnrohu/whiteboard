# core:designsystem

**Owner:** A1 Design system · **Layer:** UI

## Purpose
Compose theme with light and dark tokens, typography and base components from the design canvas. Feature code takes every colour, size and shape from here.

## Public API
The whole module is public API (exempt from the `api` package rule). Package: `com.chalkmate.core.designsystem`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
Nothing app-specific (Compose and Material 3 only). See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:designsystem:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
