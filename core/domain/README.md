# core:domain

**Owner:** A0 Architect · **Layer:** Domain (pure Kotlin)

## Purpose
Use cases (one action each) and the interfaces other layers implement: `BoardRepository`, `AiProvider`, `StrokeRecognizer`, `MathSolver`. Exposes `core:model` as an `api` dependency.

## Public API
Types other modules may use live in `com.chalkmate.core.domain.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:model`. Imports limited to the Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:domain:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
