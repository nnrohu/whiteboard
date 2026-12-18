# 0001: Clean Architecture with a multi-module layout

- Status: Accepted
- Date: 2026-12-18
- Deciders: product owner, A0

## Context

Chalkmate will be built mostly by AI coding agents working in parallel, each owning different
paths. Without hard boundaries, agents take shortcuts (a screen reading the database, a feature
calling another feature) and the codebase drifts. We also need to swap implementations freely: AI
providers, recognisers, fake repositories in tests.

## Decision

1. Follow the [Android guide to app architecture](https://developer.android.com/topic/architecture)
   with three layers (UI, domain, data) and unidirectional data flow: Compose screens observe
   `StateFlow<UiState>` from ViewModels, ViewModels call use cases, use cases call interfaces.
2. Apply the Clean Architecture dependency rule: dependencies point inward to `core:domain` and
   `core:model`, which are pure Kotlin modules with no Android or third-party SDK imports (allowed:
   Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization`, `javax.inject`).
3. Split the app into Gradle modules as listed in [architecture.md](../architecture.md), copying
   the [Now in Android](https://github.com/android/nowinandroid) layout: `core:*`, `feature:*`,
   `app`, and `build-logic/` convention plugins with a single version catalog.
4. Each feature is **one** module (not Now in Android's `api`/`impl` pair). Features never depend on
   each other. A feature exposes its navigation entry from its `api` package and takes lambdas for
   outgoing navigation; `app` wires them together.
5. Domain defines interfaces; data and platform modules implement them; Hilt binds them.
6. CI enforces the rules: Konsist tests for imports and packages, a Gradle check for the module
   graph, and Kotlin warnings (including deprecations) as errors.

## Consequences

- Agents can work on different modules at the same time with few conflicts, and `CODEOWNERS` can
  map each module to one role.
- Domain and use-case tests run on the JVM in seconds, with fakes from `core:testing`.
- More modules mean more build files. Convention plugins keep each module's build file to a few
  lines.
- Cross-feature flows (Home opens a Board) need route wiring in `app` instead of a direct call.
  This is deliberate.
- When a feature needs something another feature has, it moves to `core:domain` or `core:ui`
  instead of being imported.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Single `app` module with MVVM packages | No compile-time boundaries; agents would cross layers freely, and only review could catch it. |
| Now in Android's `feature:x:api` + `feature:x:impl` split | Doubles the feature module count. Lambda-based navigation wired in `app` gives the same isolation for our six features. Revisit if features need to share navigation keys. |
| Kotlin Multiplatform from day one | No iOS or web target is planned. KMP would constrain library choices (Jetpack Ink, ML Kit, Hilt) for no current benefit. |
| Architecture rules in review only | Reviews miss things and do not scale to many agent PRs a day. |

## References

- [Guide to app architecture](https://developer.android.com/topic/architecture)
- [Now in Android](https://github.com/android/nowinandroid) and its
  [build-logic](https://github.com/android/nowinandroid/tree/main/build-logic)
- [Konsist clean architecture snippets](https://docs.konsist.lemonappdev.com/inspiration/starter-test-snippets/clean-architecture-test-snippets)
