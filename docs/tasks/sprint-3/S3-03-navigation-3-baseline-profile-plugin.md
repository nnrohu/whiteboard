# S3-03: build: Navigation 3 and the Baseline Profile plugin

## Goal
The routes and the Baseline Profile have approved, pinned libraries.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [B4](../../specs/boards-and-fast-open.md#before-builders-start), [N5](../../specs/boards-and-fast-open.md#navigation), [F4](../../specs/boards-and-fast-open.md#opening-fast)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `gradle/libs.versions.toml`, `build-logic/`, `app/build.gradle.kts`, `benchmarks/build.gradle.kts`

## In scope / out of scope
- In: Dependency proposals for `androidx.navigation3` (1.2.2) and the `androidx.baselineprofile` Gradle plugin (released with Benchmark 1.5.0), with the AGENTS.md checks; A0 and A9 approve
- In: Versions only in `gradle/libs.versions.toml`
- In: Apply the Baseline Profile plugin to `:app` (consumer) and `:benchmarks` (producer), so `:app:generateBaselineProfile` works
- Out: Routes and screens (S3-11, S3-12)
- Out: The profile's journeys (S3-15)

## Contracts touched
None

## Acceptance criteria
- [ ] `./gradlew check assembleDebug` passes with no new deprecation warnings
- [ ] `./gradlew :app:generateBaselineProfile` runs on an emulator (an empty profile is fine at this point)

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
