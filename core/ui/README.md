# core:ui

**Owner:** A1 Design system · **Layer:** UI

## Purpose
Shared composables used by several features: page thumbnails, the AI badge, the mic button.

## Public API
Types other modules may use live in `com.chalkmate.core.ui.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:designsystem`, `core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ui:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
