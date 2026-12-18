# core:ink

**Owner:** A2 Canvas and ink · **Layer:** Platform

## Purpose
Wrapper around the Jetpack Ink API: live strokes, rendering and hit-testing. The only module that imports `androidx.ink`.

## Public API
Types other modules may use live in `com.chalkmate.core.ink.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ink:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
