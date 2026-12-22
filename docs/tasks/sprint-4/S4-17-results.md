# S4-17: Device test matrix results

Date: `2026-12-22`

> Emulators were not booted during this run per project standing instruction (use the connected physical `SM-M526B`).

## Summary by device

| Device | OS / API | Suite | Passed | Failed | Skipped | Notes |
| --- | --- | --- | ---: | ---: | ---: | --- |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:app:connectedDebugAndroidTest` | 5 | 0 | 0 | `MainActivityProcessDeathTest` (3/3), `MainActivitySmokeTest` (1/1), `MainActivityUiConfigurationTest` (1/1) — re-run on `0309961` (post-`#143`) |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:e2e:connectedDebugAndroidTest` | 14 | 0 | 0 | `AppLaunch` (1/1), `BoardPersistence` (2/2), `BoardSprint2` (4/4), `BoardsNavigation` (3/3), `ProcessDeath` (1/1), `Zoom` (3/3) — re-run on `0309961` (post-`#143`) |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:e2e` rotation repeat (`BoardsNavigationE2eTest#startRulesRotationOnBothScreensAndHomeScrollPositionPersist`) | 10 | 0 | 0 | 10 consecutive `am instrument` runs (`56.4–58.9 s` each) — `#139` |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:core:ink:connectedDebugAndroidTest` | 31 | 0 | 0 | `InkDrawingSurface` (13/13), `InkPinchPanGesture` (4/4), `InkSavedImageFirst` (4/4), `InkStrokeMappingAndHit` (4/4), `InkStylusOnlyAndDrawn` (3/3), `InkViewportSurface` (3/3) — re-run on `#143` (42 s; includes `#142` fix) |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:core:data:connectedDebugAndroidTest` | passed | 0 | 0 | Includes `S4-06` page-first index test (`#132`), `S4-07` summary update cost measurement (`#133`), and `PreloadedPageOpsStore` (`#141`) |
| `SM-M526B` (`RFCR91BNLAF`) | Android 13 (API 33) | `:benchmarks:connectedBenchmarkAndroidTest` | 10 | 0 | 0 | Full suite on `#141` (`ZoomPanBenchmark` PASS at `P90 -5.67 ms`) + 3 uncached startup tests on `#143` (`NoPageCacheProfile` `1,118.28 ms`, `NoPageCacheNone` `1,200.77 ms`, `TimeToInteractive` `1,102.95 ms`); see [sprint-4-review.md](sprint-4-review.md) |
| `Pixel_Tablet` | API 36 | `:app`, `:e2e`, `:core:ink` | — | — | — | **NOT RUN** (emulator not booted) |
| `Api24_Tablet` | API 24 | `:app`, `:e2e`, `:core:ink` | — | — | — | **NOT RUN** (emulator not booted) |
| Phone emulator | API 36 | `:app`, `:e2e` | — | — | — | **NOT RUN** (emulator not booted) |

## Open matrix items

- Run `:app`, `:e2e`, and `:core:ink` on `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24), and a phone emulator before closing `S4-17`.
