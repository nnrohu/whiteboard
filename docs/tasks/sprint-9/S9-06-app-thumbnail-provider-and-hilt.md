# S9-06: app: LRU `AppBoardThumbnailProvider` (`<= 320 x 180`) and Hilt binding

## Goal
Implement `AppBoardThumbnailProvider` reading from `core:ink`'s read-only cache helper, downscaling to `<= 320 x 180` inside an `onTrimMemory`-cleared LRU cache, and bind it in `AppModule`.

## Assigned role
A0 Architect (mandatory A9 review)

## Paths
- `app/`

## Acceptance criteria
- [ ] Zero new permissions; `AppManifestSecurityTest` passes
- [ ] Downscaling and LRU eviction verified by unit/instrumented tests
- [ ] `:app:check :architecture-tests:test :app:connectedDebugAndroidTest` pass
