# core:ink

**Owner:** A2 Canvas and ink · **Layer:** Platform

## Purpose
Wrapper around the Jetpack Ink API: live strokes, rendering and hit-testing. The only module that imports `androidx.ink`.

## Public API
Types other modules may use live in `com.chalkmate.core.ink.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `InkBrushes` | Page-unit brush factories (`pen` = 4, `highlighter` = 24 with `SelfOverlap.DISCARD`, wet alpha 0.42) and bidirectional brush mapping |
| `InkPageTransform` | Affine screen-to-page (`1600 x 900`) coordinate mapping and screen dp-to-page tolerance conversion |
| `InkStrokeMapper` | Bidirectional `androidx.ink.strokes.Stroke` <-> `Element.Stroke` mapper preserving pressure, rebasing time to `0`, and splitting at 10,000 points |
| `EraserHitTester` | Whole-stroke eraser hit testing on the active page via Ink `PartitionedMesh.intersects` |
| `InkDrawingSurface`, `InkSurfaceTool`, `InkSurfacePalette` | Page-clipped wet/dry Ink surface with theme-aware highlighter compositing, pointer/cancel guard, `stylusOnly` filtering (`TOOL_TYPE_STYLUS`/`ERASER`/`MOUSE` only) with `onFingerIgnored`, `onDryPageDrawn` drawn-frame signal (`S2-07`), off-thread stroke building (`strokeBuildDispatcher`), and `DryPageBitmapCache` dry-layer caching (`S2-18`) |


## Dry page caching (internal)

Opening a board draws its saved ("dry") strokes through two internal layers (`S2-18`, PR #73 and PR #88):

- **Memory:** `DryPageBitmapCache` builds the page's Ink strokes off the main thread and draws them once into a page bitmap. The bitmap is reused until the page's strokes, the surface size or the theme change. From 64 strokes up (`PARALLEL_BUILD_THRESHOLD`), `DryStrokeBatchBuilder` splits stroke building across up to 8 cores (`MAX_BUILD_CHUNKS`). It then draws the strokes one by one in stacking order, so highlighters still composite as [ADR 0007](../../docs/adr/0007-board-ink-route-and-highlighter-compositing.md) requires.
- **Disk:** `DryPageDiskCache` keeps rendered pages of 16 strokes or more (`DISK_CACHE_MIN_STROKES`) as lossless PNG files in the app's private `cacheDir/dry_pages/`.
  - A file is named by a 128-bit fingerprint of everything that affects the pixels: size, theme, page colour, and each stroke's id, order, brush, resolved colour and points. A changed page never matches an old file.
  - Writes go to a `.tmp` file, then a rename. They run after the page is shown, so fully drawn never waits on them.
  - At most 16 pages are kept (`MAX_CACHED_PAGES`); the least recently used file is deleted first. Corrupt or wrong-size files are deleted and the page is drawn from its strokes.
- **Source of truth:** both layers are caches. The op log stays the only source of truth (spec `O3`): deleting `dry_pages/`, or Android clearing the cache folder, only makes the next open draw from the strokes again.
- **Privacy:** the PNG files are pictures of board content at rest in app-private storage, named by fingerprint, not by board id. A9 review is pending (see the Sprint 2 closeout follow-ups).

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ink:testDebugUnitTest` (includes `DryPageDiskCacheTest` and `DryPageBitmapCacheTest`)
- Instrumented tests (requires Android device/emulator for `libink.so`): `./gradlew :core:ink:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
