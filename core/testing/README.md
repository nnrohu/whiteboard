# core:testing

**Owner:** A7 QA · **Layer:** Test

## Purpose
Fakes for every `core:domain` interface, test rules and fixture boards. Used only from test source sets.

## Public API
Types other modules may use live in `com.chalkmate.core.testing.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:testing:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
