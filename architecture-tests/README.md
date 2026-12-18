# architecture-tests

**Owner:** A0 Architect · **Layer:** Test

[Konsist](https://docs.konsist.lemonappdev.com/) tests for the dependency rules in
[docs/architecture.md](../docs/architecture.md#dependency-rules). They read the source of every
module and fail with a rule id, the reason and how to fix it. ARCH-006 is a plain JUnit test that
reads the module build files.

| Rule id | Rule |
| --- | --- |
| ARCH-001 | Features never import other features |
| ARCH-002 | `core:model` and `core:domain` are pure Kotlin |
| ARCH-003 | One module per technology (Room, HTTP, Ink, ML Kit Digital Ink, ML Kit GenAI) |
| ARCH-004 | Other modules are used only through their `api` package |
| ARCH-005 | Each module's code lives in its own package |
| ARCH-006 | Module build files apply only `chalkmate.*` convention plugins (so every module gets the checks below) |

Rule 5 (the Gradle module graph) is checked by `checkModuleDependencies` in `build-logic`.

## How to test
- `./gradlew :architecture-tests:test` (always reruns; also part of `./gradlew check`)
