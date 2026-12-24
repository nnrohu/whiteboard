# feature:settings

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Settings: account, AI usage, language, theme and privacy choices.

## Public API
Types other modules may use live in `com.chalkmate.feature.settings.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| `SettingsUiState` | Immutable state for theme mode, default new-page background, stylus-only toggle, handwriting recognition language/models, and load status |
| `SettingsViewModel` | Observes `SessionSettingsRepository` and optional `HandwritingModelManager`, persisting changes and explicit model download/delete actions through domain use cases |
| `SettingsRoute` | Hilt-wired entry connecting `SettingsViewModel` to `SettingsScreen` |
| `SettingsScreen` | Stateless Settings screen (Theme, Default background, Stylus only, Handwriting recognition + model manager + privacy disclosure, About and privacy) |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:settings:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
