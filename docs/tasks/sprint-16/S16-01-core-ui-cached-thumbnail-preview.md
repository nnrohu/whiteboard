# S16-01: `core:ui`: shared `CachedThumbnailPreview`

## Goal
Extract `CachedThumbnailPreview` and `LocalThumbnailDecodeDispatcher` into `com.chalkmate.core.ui.api` with unit/screenshot tests so Home, Board, and Present share one off-main-thread `16:9` thumbnail preview composable.

## Assigned role
A1 Design system

## Paths
- `core/ui/`

## Acceptance criteria
- [ ] Public API in `com.chalkmate.core.ui.api` with zero new dependencies
- [ ] Light/dark placeholder & decoded PNG tests pass; `core/ui/README.md` updated
