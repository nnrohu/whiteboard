# S1-19: app: open straight into the board

## Goal
Launching the app opens the board screen with everything wired.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [S4](../../specs/board-core.md#saving-and-offline)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-04](S1-04-test-modules.md), [S1-08](S1-08-testing-fakes.md), [S1-12](S1-12-room-op-log.md), [S1-13](S1-13-teacher-id-and-session-settings.md), [S1-18](S1-18-board-screen-ui.md)

## Paths
- `app/`
- `build-logic/ (the INTERNET check)`

## In scope / out of scope
- In: Hilt setup and app-level bindings (dispatchers, and the id generator unless S1-03 puts its implementation in core:data, in which case S1-13 binds it); data bindings come from core:data's Hilt module (S1-12, S1-13)
- In: Navigation: the app starts on the board screen
- In: A benchmark-build-only hook that seeds a fixture board (the S1-08 JSON, copied into app/src/benchmark/assets) into the op log before launch, for S1-21's stretch benchmark
- In: A Gradle check in build-logic that reads the release variant's merged manifest and fails if android.permission.INTERNET is present, wired into `check`
- In: Wire the Ink surface into the board screen as ADR 0007 decides
- Out: feature:home

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] `./gradlew check assembleDebug` passes
- [ ] The INTERNET check fails when the permission is added (checked once, then removed)
- [ ] The app launches into an empty board with one page on a clean install (instrumented smoke test)

## Definition of done
CI green, reviewed by A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
