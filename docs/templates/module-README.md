# <module path, e.g. core:recognition>

<!-- Copy to <module>/README.md. A10 keeps it true after every merged PR. -->

**Owner:** <role, e.g. A3 Recognition> · **Layer:** <Domain | Data | Platform | UI | Test | Wiring>

## Purpose
One or two sentences: what this module is for and what it is not for.

## Public API
Types other modules may use, all in `com.chalkmate.<core|feature>.<module>.api`. A10 adds each type here when
the module owner's PR that adds it merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
From [docs/architecture.md](../../docs/architecture.md#modules): <list>. Anything else fails the build.

## How to test
- Unit tests: `./gradlew :<module path>:test`
- Fakes for this module's interfaces live in `core:testing`.
