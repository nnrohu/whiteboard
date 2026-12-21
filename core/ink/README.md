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

## Allowed dependencies
`core:model`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:ink:testDebugUnitTest`
- Instrumented tests (requires Android device/emulator for `libink.so`): `./gradlew :core:ink:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
