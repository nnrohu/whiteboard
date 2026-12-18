# S1-03: build: approve and add the sprint-1 libraries

## Goal
Every library sprint 1 needs is approved and in the version catalog, so builders never add versions themselves.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B5](../../specs/board-core.md#before-builders-start)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
None

## Paths
- `gradle/libs.versions.toml`
- `build-logic/ (convention support, e.g. KSP for Room, kotlinx.serialization plugin)`
- `renovate.json (A8 approves)`

## In scope / out of scope
- In: One Dependency proposal per library (AGENTS.md, 'Libraries first'): kotlinx.serialization, Jetpack Ink 1.0.0 and androidx.input motion prediction, Room, the screenshot test library (Roborazzi or Paparazzi), Compose UI test with accessibility checks, Macrobenchmark, and DataStore if A6 chooses it for S1-13
- In: Decide how ULIDs are generated. Whatever is chosen must pass ARCH-002: either kotlin.* only in core:model (kotlin.random plus kotlin.time, behind an injectable clock and random source), or a library-backed generator behind a core:domain interface implemented outside core:model
- In: Test infrastructure the sprint-1 tests need: androidx.test runner, core, ext-junit and rules; UI Automator; the Room Gradle plugin (schema export); Robolectric and JUnit 4 with the vintage engine only if the chosen screenshot library needs them (with the build-logic change to run both engines); hilt-android-testing if used; a navigation library only if S1-19 needs one
- In: Before this task closes, A6 records the storage choice for the teacher id and session settings (Room or DataStore) here:
  - **Storage decision (`S1-13`):** Preferences DataStore (`androidx.datastore:datastore-preferences:1.3.0`) in `core:data` (`SettingsModule`), keeping local teacher ID and session UI preferences decoupled from the Room op log schema.
  - **ULID decision (`S1-06`):** Pure Kotlin (`kotlin.time.Clock` + `kotlin.random.Random` + Crockford Base32 encoding) in `core:model` behind an injectable clock and random source. Both `Clock` and `Instant` are stable in `kotlin-stdlib:2.4.21` (`@SinceKotlin("2.3")`). Passes `ARCH-002` with no third-party dependency (`aallam/ulid-kotlin` had no release in the last 6 months); in `S1-19`, `:app` should bind `java.security.SecureRandom().asKotlinRandom()` to the random source for device-persistent teacher IDs (`S1-13`).
- In: Every version must work with the pinned toolchain in gradle/libs.versions.toml and ChalkmateSdk (AGP, Kotlin, compileSdk, minSdk 24) as it is on main when the PR opens; check AAR metadata and the Kotlin metadata version
- In: May be split into one PR per library
- Out: Using the libraries in feature code

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Each library has an approved Dependency proposal (A0 and A9) in its PR
- [ ] Versions only in gradle/libs.versions.toml; renovate.json holds any pin the toolchain needs
- [ ] `./gradlew check assembleDebug` passes with no new warnings

## Definition of done
CI green, reviewed by A0 and A9 approve, A8 approves renovate.json changes, docs updated by A10. Under ~400 changed lines; split the PR if larger.
