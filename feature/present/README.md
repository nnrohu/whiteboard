# feature:present

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Present mode: full-screen board for projecting to a class.

## Public API
Types other modules may use live in `com.chalkmate.feature.present.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:present:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
