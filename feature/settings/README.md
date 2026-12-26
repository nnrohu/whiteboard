# feature:settings

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Settings: account, AI usage, language, theme and privacy choices.

## Public API
Types other modules may use live in `com.chalkmate.feature.settings.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| `SettingsUiState` | Immutable state for theme mode, default new-page background, stylus-only toggle, handwriting recognition language/models, preview cache size/status (`ST4`), and load status |
| `PreviewCacheStatus` | Outcome enum (`CLEARED`, `FAILED`) surfaced in the polite live region after clearing preview cache (`ST4`) |
| `GatewaySaveStatus` | Outcome enum (`SAVED`, `CLEARED`, `ERROR`) surfaced in the polite live region for the optional Autopilot gateway URL editor (`S18-05`) |
| `SettingsViewModel` | Observes `SessionSettingsRepository`, optional `HandwritingModelManager`, optional `PreviewCacheManager`, optional `GatewayEndpointRepository`, and optional `GatewayHealthChecker`, persisting changes and explicit model download/delete, cache-clear, gateway URL save/clear, or `/healthz` test actions through domain interfaces |
| `SettingsRoute` | Hilt-wired entry connecting `SettingsViewModel` and `appVersionLabel` to `SettingsScreen` |
| `SettingsScreen` | Stateless Settings screen (Theme, Default background, Stylus only, Handwriting recognition + model manager + privacy disclosure, Storage preview cache control, Autopilot AI gateway URL editor + `Test connection` health check, About and privacy + version label) |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:settings:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
