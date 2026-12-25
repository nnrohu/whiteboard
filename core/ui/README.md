# core:ui

**Owner:** A1 Design system · **Layer:** UI

## Purpose
Shared composables used by several features: page thumbnails, the AI badge, the mic button.

## Public API
Types other modules may use live in `com.chalkmate.core.ui.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `LocalThumbnailDecodeDispatcher` | `CompositionLocal` supplying the `CoroutineDispatcher` used to decode cached thumbnail PNG bytes off the main thread (`PG2`, `S16-01`) |
| `CachedThumbnailPreview` | Shared bordered thumbnail composable decoded off the main thread from cached dry-page PNG bytes, falling back to a calm placeholder icon on cache miss or decode failure (`PG2`, `S16-01`) |
| `AiAttributionBadge` | Subtle read-only `"AI"` pill badge with `"Added by AI"` TalkBack description marking `Author.Ai` board elements (`S18-06`, ADR 0018) |

## Allowed dependencies
`core:designsystem`, `core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ui:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
