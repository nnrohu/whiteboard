# core:designsystem

**Owner:** A1 Design system · **Layer:** UI

## Purpose
Compose theme with light and dark tokens, typography and base components from the design canvas. Feature code takes every colour, size and shape from here.

## Public API
The whole module is public API (exempt from the `api` package rule). Package: `com.chalkmate.core.designsystem`.

| Type | What it does |
| --- | --- |
| `ChalkmateStrokeTokens` | Canonical `ink.*` and `highlight.*` token names, palette order, and non-throwing fallback resolver |
| `ChalkmateDimensions` | Shared touch-target, icon, bar, popup, toggle-border, announcement, error-card, sheet, list-item, and section-spacing `Dp` tokens |
| `ChalkmateIcons` | Shared 24×24 vector icons for board chrome, home, settings, share, page list, and page backgrounds |
| `ChalkmateBoardColors` | Board page, surround, page edge, toolbar surface, selection indicator, swatch outline, pattern line, and pattern dot tokens |
| `ChalkmateColors` | Theme-resolved board and opaque stroke colours with fallback token lookup (`strokeColor`, `penColor`, `highlighterColor`) |
| `LightChalkmateColors` / `DarkChalkmateColors` | Light (`Modulate`) and dark (`Screen`) placeholder colour palettes |
| `LocalChalkmateColors` | `CompositionLocal` supplying `ChalkmateColors` inside `ChalkmateTheme` |
| `ChalkmateTheme` | Material 3 light/dark theme wrapper and `ChalkmateColors` accessor (`ChalkmateTheme.colors`) |

## Allowed dependencies
Nothing app-specific (Compose and Material 3 only). See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:designsystem:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
