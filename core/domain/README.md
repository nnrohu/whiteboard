# core:domain

**Owner:** A2 Canvas and ink · **Layer:** Domain (pure Kotlin)

## Purpose
Use cases (one action each) and the interfaces other layers implement: `BoardRepository`, `AiProvider`, `StrokeRecognizer`, `MathSolver`. Exposes `core:model` as an `api` dependency.

## Public API
Types other modules may use live in `com.chalkmate.core.domain.api`. Everything else is `internal`.

Week 0: empty scaffold. The owner fills in this table as types are added.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:model`. Imports limited to the Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:domain:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
