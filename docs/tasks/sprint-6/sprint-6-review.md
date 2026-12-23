# Sprint 6 Review: Present Mode and Canvas Editing

Date: `2026-12-23` · Spec: [present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md) · ADR: [0012-set-page-title-and-canvas-ops-1-4.md](../../adr/0012-set-page-title-and-canvas-ops-1-4.md)

## Delivered PRs

All planning and Waves 1–3 implementation PRs are merged on `main` (`6982404`):

- **Planning:** `#164` (`56f3fb0`) spec and task plan (`S6-01`–`S6-13`).
- **Wave 1 (contracts, designsystem):**
  - `S6-01` `#165` (`7e0ab84`): `set_page_title` op (`canvas-ops` `1.4`) and ADR 0012.
  - `S6-03` `#166` (`5cc654e`): laser, lasso, selection, and Present HUD tokens + 7 shared icons.
- **Wave 2 (model, ink, domain, testing, Home entry):**
  - `S6-05` `#167` (`fa8e2dc`): `CanvasOp.SetPageTitle` (`1.4`), `SetPageTitleSerializer`, `LassoHitTest`, and `StrokeTransform`.
  - `S6-06` parts 1 & 3 `#168` (`75d4f3c`): read-only `InkPresentSurface`, fading laser trail (`1,500 ms`), and `InkPngExporter`.
  - `S6-02` `#169` (`af904a7`): `SetPageTitleUseCase`, `MoveElementsUseCase`, `DuplicateElementsUseCase`, `DeleteElementsUseCase`, `BoardImageExporter`, and `ExportPageImageUseCase`.
  - `S6-06` part 2 `#170` (`c7c3165`): draw-phase `LassoOverlay` support on `InkDrawingSurface`.
  - `S6-10` prep `#171` (`9c74f81`): `Present` board-row menu and TalkBack custom action in `feature:home`.
  - `S6-04` `#172` (`c804349`): `FakeBoardImageExporter`, `PageTitleFixtures`, and `LassoFixtures`.
- **Wave 3 (screens & app wiring):**
  - `S6-08` `#173` (`15773a3`): offline full-screen Present screen (`feature:present`).
  - `S6-09` `#174` (`4cb02f8`): `Notes PDF` / `Page image (PNG)` selector and page picker (`feature:share`).
  - `S6-07` `#175` (`47f1de3`): Lasso tool, contextual selection bar, editable page-title dialog, and `Present` button (`feature:board`).
  - `S6-10` `#176` (`6982404`): `Present` route, `PresentInkSurface`, lasso surface mapping, and `AppBoardImageExporter` (`FileProvider` `image/png`) in `app`.
- **Wave 4 (`S6-11`, this PR):** `PresentAndEditingE2eTest`, compact-phone scroll fixes in `BoardE2eHarness.kt`, `ClassroomEssentialsE2eHelpers.kt`, and `MainActivityUiConfigurationTest.kt`, `S6-13-results.md` template, and this review.

## `S6-11`: E2E & `app` verification (`SM-M526B`, Android 13 / API 33)

- `:app:connectedDebugAndroidTest`:
  - `AppBoardImageExporterTest` (3/3), `AppManifestSecurityTest` (1/1), `MainActivityProcessDeathTest` (3/3), `MainActivitySmokeTest` (1/1) — **PASS**.
  - `MainActivityUiConfigurationTest` (1/1) — **PASS** (`19 s`, after adding `performScrollTo()` before toolbar/page-bar actions pushed off-edge by `Lasso`).
- `:core:ink:connectedDebugAndroidTest` (in `#170` on identical `core:ink` code): **42/42 PASS**.
- `:e2e:connectedDebugAndroidTest`: **22/22 PASS, 0 failures** (`6m 21s`).

| Suite | Tests | Result |
| --- | ---: | --- |
| `AppLaunchE2eTest` | 1 | PASS (`8.995 s`) |
| `BoardPersistenceE2eTest` | 2 | PASS (`17.863 s`, `27.801 s`) |
| `BoardSprint2E2eTest` | 4 | PASS (`8.946–19.544 s`) |
| `BoardsNavigationE2eTest` | 3 | PASS (`6.076–50.995 s`) |
| `ClassroomEssentialsE2eTest` | 4 | PASS (`8.931–17.553 s`) |
| `PresentAndEditingE2eTest` *(new)* | 4 | PASS (`7.516–18.438 s`) |
| `ProcessDeathE2eTest` | 1 | PASS (`35.945 s`) |
| `ZoomE2eTest` | 3 | PASS (`8.411–18.629 s`) |

Key test-harness fixes uncovered on `SM-M526B` (`411 dp` phone):
- `BoardE2eHarness.clickAction` / `assertActionEnabled` now probe along each scrollable container's real axis (`DOWN`/`UP` vs `RIGHT`/`LEFT`), because adding `Lasso` pushed `Undo`/`Redo` onto the horizontal scroll overflow on compact phones.
- Both `scrollContainerFor` and `scrollAndProbe` now run `probe()` *after* `container.scroll(...)` even when `scroll(...)` returns `false` (which happens when a single `0.8f` swipe hits the edge and reveals the target button).
- `PresentAndEditingE2eTest.pageTitleEditPersistAndClearAcrossForceStop` removed the redundant `Save` tap after `Clear` (since `Clear` directly saves `null` and closes the dialog).

## `S6-11`: `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked, `100%` battery, `37.3 °C` start / `37.7 °C` end. All runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each.

| Benchmark | Sprint 5 TTFD median (`33.2–33.8 °C`) | Sprint 6 TTID median | Sprint 6 TTFD median (min–max) | Delta vs Sprint 5 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `477.39 ms` | `239.24 ms` | **`494.31 ms`** (`486.05–508.03`) | `+16.92 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `349.88 ms` | `244.26 ms` | **`367.02 ms`** (`355.01–383.24`) | `+17.14 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `517.66 ms` | `244.22 ms` | **`519.91 ms`** (`488.65–1,099.44`) | `+2.25 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,080.35 ms` | `243.80 ms` | **`1,087.38 ms`** (`1,052.58–1,171.25`) | `+7.03 ms` | `~1.1 s` accepted (`F1`) | **PASS** |

All cached cold-start medians remain well under `1,000 ms` and faster than Sprint 4 baselines (`520 ms`, `379 ms`, `535 ms`, `1,118 ms`) despite running ~`4 °C` warmer than Sprint 5.

## `S6-12`: PO-authorized emulator matrix (`S4-17` / `S5-12` carry-over)

Ran sequentially one emulator at a time on `c52dcc9` (with every emulator shut down cleanly after its run; zero emulators left running).

| Emulator | API | `:app` | `:core:ink` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **9/9** | **42/42** | **22/22** | 100% green (`:core:ink` run on `6982404`, identical `core:ink`) |
| `Pixel_10` | 37 | **9/9** | **42/42** | **22/22** | 100% green (`wear.companion` disabled, `stylus_handwriting_enabled=0`) |
| `Api24_Tablet` | 24 | 7/9 | **41/41** | 17/22 | Follow-ups filed: `#178` (`readNBytes`, `stateDescription`, `am kill`), `#179` (`11.8 MB` OOM) |

Updated [docs/tasks/sprint-4/S4-17-results.md](../sprint-4/S4-17-results.md) with all three emulator rows.

## Remaining items

- **`#178` / `#179`:** API 24 test compatibility (`readNBytes`, `stateDescription`, `am kill`) and API 24 low-heap OOM investigation.
- **`S6-13` (`S4-18` / `S5-13` carry-over + Sprint 6 flows):** manual TalkBack walkthroughs using [S6-13-results.md](S6-13-results.md) — **PENDING MANUAL**.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
