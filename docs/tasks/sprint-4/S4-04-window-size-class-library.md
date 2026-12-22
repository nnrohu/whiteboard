# S4-04: build: window size class library

## Goal
Home can choose list or grid with Material 3 window size classes, as Sprint 3 decided.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [C5](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs), [B3](../../specs/zoom-and-fast-first-open.md#before-builders-start)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `gradle/libs.versions.toml`, `feature/home/build.gradle.kts`

## In scope / out of scope
- In: Dependency proposal for the Material 3 adaptive library that provides window size classes (stable release, our min SDK), with the AGENTS.md checks; A0 and A9 approve
- In: Version only in `gradle/libs.versions.toml`
- Out: Using it (S4-14)

## Contracts touched
None

## Acceptance criteria
- [ ] `./gradlew check assembleDebug` passes with no new deprecation warnings
- [ ] The proposal lists the official docs and release notes used

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
