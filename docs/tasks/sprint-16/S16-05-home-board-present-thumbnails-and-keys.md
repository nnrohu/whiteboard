# S16-05: `feature:home`, `feature:board`, `feature:present`: shared thumbnails & clicker keys

## Goal
Migrate `feature:home` and `feature:board` to `core:ui`'s `CachedThumbnailPreview`, add demand-loaded cache-only `16:9` thumbnails to `PresentPageListSheet` (`PG2`), and add Present hardware-key/clicker navigation (`PR4`).

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/home/`, `feature/board/`, `feature/present/`

## Acceptance criteria
- [ ] Duplicate thumbnail decoders removed from Home and Board
- [ ] Present `"Pages"` renders cached `16:9` thumbnails and calm placeholders with zero op-log decode
- [ ] `ArrowRight`/`PageDown`/`Space`/`Enter`, `ArrowLeft`/`PageUp`, `Esc`, `L` work cleanly without hijacking open sheets
- [ ] Unit, Compose a11y, and light/dark Roborazzi tests pass
