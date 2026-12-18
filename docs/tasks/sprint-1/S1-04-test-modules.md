# S1-04: build: add the benchmarks and end-to-end test modules

## Goal
A7 can write Macrobenchmarks and kill-the-app tests against the installed app in modules CI builds.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B6](../../specs/board-core.md#before-builders-start), [F1](../../specs/board-core.md#performance)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-03](S1-03-dependency-proposals.md)

## Paths
- `settings.gradle.kts, build-logic, app/build.gradle.kts (A0)`
- `benchmarks/ and e2e/ (A7)`
- `architecture-tests/ (A0)`
- `docs/architecture.md and CODEOWNERS (A10 approves)`

## In scope / out of scope
- In: `:benchmarks` module (com.android.test) targeting :app, with the build type Macrobenchmark needs
- In: `:e2e` module (com.android.test, self-instrumenting) for UI Automator tests that force-stop and relaunch the app, which a test inside the app's own process cannot do
- In: Add both modules to the module table in architecture.md, ModuleGraph.kt and ARCH-006's conventions (a new chalkmate.android.test convention if needed); add `/e2e/` for A7 to CODEOWNERS
- In: A7 adds one placeholder test in each module that launches the app
- Out: The drawing and board-open benchmarks (S1-21)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] `./gradlew check` passes with the new modules
- [ ] `./gradlew :benchmarks:assemble :e2e:assemble` builds
- [ ] Module graph check and ARCH-006 cover both modules

## Definition of done
CI green, reviewed by A0 and A7 (joint), A8 informed, docs updated by A10. Under ~400 changed lines; split the PR if larger.
