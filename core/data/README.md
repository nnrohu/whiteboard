# core:data

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Room database, the append-only op log, repository implementations and the sync worker. The only module that touches Room.

## Public API
Types other modules may use live in `com.chalkmate.core.data.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`, `core:model`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:data:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
