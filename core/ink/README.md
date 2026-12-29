# core:ink

**Owner:** A2 Canvas and ink · **Layer:** Platform

## Purpose
Wrapper around the Jetpack Ink API: live strokes, rendering and hit-testing. The only module that imports `androidx.ink`.

## Public API
Types other modules may use live in `com.chalkmate.core.ink.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `InkBrushes` | Page-unit brush factories (`pen` = 4 default, `highlighter` = 24 default with `SelfOverlap.DISCARD`, wet alpha 0.42) and bidirectional brush mapping preserving configured width presets (`PP3`) |
| `InkPageTransform` | Affine screen-to-page (`1600 x 900`) coordinate mapping and screen dp-to-page tolerance conversion |
| `InkStrokeMapper` | Bidirectional `androidx.ink.strokes.Stroke` <-> `Element.Stroke` mapper preserving pressure, rebasing time to `0`, and splitting at 10,000 points |
| `EraserHitTester` | Whole-stroke eraser hit testing on the active page via Ink `PartitionedMesh.intersects` |
| `InkDrawingSurface`, `InkSurfaceTool`, `InkSurfacePalette`, `InkLassoStyle`, `InkShapeTool`, `InkImageProvider`, `InkPlaceholderColors` | Page-clipped wet/dry Ink surface with configurable `penWidth`/`highlighterWidth` presets (`PP3`), interleaved stroke/non-stroke z-order rendering (`ZO1`–`ZO2`), theme-aware highlighter compositing, shared non-stroke element rendering (`Shape`, `Text` incl. Devanagari, `Equation` via `core:model` `EquationFormatter`, `Image` + missing placeholder), draw-phase shape drag preview (`shapeTool`, `onShapeCreated`), text/image tap hit-testing (`textTapEnabled`, `onPageTap`), pointer/cancel guard (`StrokePointerGuard` input lock while `strokesLoaded` is `false`, `Q6`), `stylusOnly` filtering (`TOOL_TYPE_STYLUS`/`ERASER`/`MOUSE` only) with `onFingerIgnored`, `onDryPageDrawn` drawn-frame signal (`S2-07`, `F5`), off-thread stroke building (`strokeBuildDispatcher`), revision-keyed saved-image-first rendering (`boardId`, `pageRevision`, `strokesLoaded`, `paletteVersion`, `S3-09`), and mixed-element draw-phase lasso overlay with 4 corner resize handles (`lassoEnabled`, `selectedElementIds`, `lassoStyle`, `onSelectionChanged`, `onMoveSelectionCommit`, `onResizeSelectionCommit`, `S6-06`, `S7-07`, `LS1`–`LS6`) |
| `InkPdfExporter`, `PdfExportResult`, `PdfPageLayoutOptions` | Offline multi-page A4 landscape `PdfDocument` exporter reusing page background rendering, `CanvasStrokeRenderer` highlighter compositing, rotated element rendering, optional page filtering, board title header, and page numbers on light paper (`PDF1`, `PDF3`, `PDF4`, `EL1`–`EL3`, `RT1`, Q5) |
| `InkPresentSurface` | Read-only Present-mode Ink surface fitted to `1600 x 900` page units with shared background/highlighter/dry-cache/element rendering, single-tap HUD callback, fading laser trail (`~1.5 s` decay), and optional ephemeral Spotlight (`180` page-unit draggable cutout), top-down draggable Screen Curtain, and Quick Markup ink (`quickMarkupClearToken`, zero `CanvasOp`s, zero idle frame callbacks, cleared on page/toggle change, `PR1`–`PR4`, `PT2`) |
| `InkPngExporter`, `PngExportResult` | Offline single-page `1600 x 900` light-paper `ARGB_8888` PNG exporter sharing `PageExportRenderer` with `InkPdfExporter` (including shapes, text, and images) and atomic `.tmp -> .png` writes (`PNG1`, `EL1`–`EL3`) |
| `findLatestDryPageThumbnail` / `findLatestDryPageThumbnailForPage` | Read-only helpers returning the newest non-empty `.png` in `cacheDir/dry_pages/<BoardId.derivedFilesFolderName()>/` for Home thumbnails (`HT1`, `S9-04`) or per-page `"Pages"` sheet thumbnails via opaque `pg_<hex>_` prefixes (`PG1`, `S15-04`), ignoring `.tmp` files and missing/unreadable folders |
| `GeometryOverlayTool`, `GeometryOverlayState`, `GeometryOverlayStyle`, `InkGeometryOverlay` | Interactive ephemeral Geometry Box overlay (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, `Set Square` `45°` / `30°–60°`) with live readouts (`cm`, `°`, `rad`, `C`, `s`), `Viewport` 1:1 scaling, canonical snapping, and pass-through touches outside the active tool (`S23-03`, `S24-05`, `S24-06`) |


## Dry page caching (internal)

Opening a board draws its saved ("dry") strokes through two internal layers (`S2-18` PRs #73/#88 and `S3-09` PR #102):

- **Saved-image-first (Sprint 3, `F5`–`F8`):** when `pageRevision` is supplied and `strokesLoaded` is `false`, `DryPageImageKey` (`computeRevisionImageKey`) looks up the PNG keyed by `(boardId, pageId, pageRevision, size, palette, paletteVersion)` before the op log finishes decoding, keeps pointer input disabled via `StrokePointerGuard`, and posts `onDryPageDrawn` once that image is drawn. Missing/mismatched files rebuild once `strokesLoaded` turns `true`.
- **Memory:** `DryPageBitmapCache` builds the page's Ink strokes off the main thread and draws them once into a page bitmap. The bitmap is reused until the page's strokes, the surface size or the theme change. From 64 strokes up (`PARALLEL_BUILD_THRESHOLD`), `DryStrokeBatchBuilder` splits stroke building across up to 8 cores (`MAX_BUILD_CHUNKS`). It then draws the strokes one by one in stacking order, so highlighters still composite as [ADR 0007](../../docs/adr/0007-board-ink-route-and-highlighter-compositing.md) requires.
- **Disk:** `DryPageDiskCache` keeps rendered pages of 16 strokes or more (`DISK_CACHE_MIN_STROKES`) as lossless PNG files in the app's private `cacheDir/dry_pages/`.
  - A file is named by a 128-bit fingerprint of everything that affects the pixels (either the full stroke fingerprint or the revision key). A changed page never matches an old file.
  - Each board's files sit in their own folder, `dry_pages/<BoardId.derivedFilesFolderName()>/`, so deleting a board removes only its images (ADR 0009). Files without a board, such as stroke-fingerprint files saved before the page revision is known, go in `dry_pages/shared/`, which every board delete also clears. The 16-file limit counts all folders.
  - Writes go to a `.tmp` file, then a rename. They run after the page is shown, so fully drawn never waits on them.
  - At most 16 pages are kept (`MAX_CACHED_PAGES`); the least recently used file is deleted first. Corrupt or wrong-size files are deleted and the page is drawn from its strokes.
- **Source of truth:** both layers are caches. The op log stays the only source of truth (spec `O3`, `F7`): deleting `dry_pages/`, or Android clearing the cache folder, only makes the next open draw from the strokes again.
- **Privacy:** the PNG files are pictures of board content at rest in app-private storage, named by opaque hash, not by raw board id. A9 review is tracked in `#91`.

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ink:testDebugUnitTest` (includes `DryPageDiskCacheTest` and `DryPageBitmapCacheTest`)
- Instrumented tests (requires Android device/emulator for `libink.so`): `./gradlew :core:ink:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
