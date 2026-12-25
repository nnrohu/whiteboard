# core:testing

**Owner:** A7 QA · **Layer:** Test

## Purpose
Fakes for every `core:domain` interface, test rules and fixture boards. Used only from test source sets.

## Public API
Types other modules may use live in `com.chalkmate.core.testing.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `FakeBoardReader` | Snapshot-backed `BoardReader` fake for UI/rendering tests without an op log |
| `FakeBoardRepository` | In-memory append-only fake implementing `BoardReader`, `OpLogReader`, `OpLogWriter`, `BoardSummaryReader`, `BoardDeleter`, and `PageRevisionReader`, with `failNextAppendAfter`, `fullReadCount`, `observeEmissionCount`, `writeCount`, and `resetReadCounts` (`S2-04`, `S3-05`) |
| `FakeTeacherIdProvider` | Lazy deterministic `TeacherIdProvider` fake without disk persistence |
| `FakeSessionSettingsRepository` | Reactive atomic `SessionSettingsRepository` fake with failure injection and reset |
| `FakeClock`, `FakeIdGenerator`, `FakeBoardTitleFormatter` | Controllable `kotlin.time.Clock`, deterministic ULID-backed `IdGenerator`, and deterministic `BoardTitleFormatter` (`S3-05`) |
| `FakeDispatcherProvider` | Single-scheduler `TestDispatcher`-backed `DispatcherProvider` for unit tests |
| `FixtureBoards` | Deterministic fixture op lists (`empty`, `onePageOfStrokes`, `severalPages`, `thousandStrokeBoard`), `fixtures/benchmark-1000-strokes.json` export, and Sprint 2 aliases `allGroupNamed()` / `allRejectedGroupLogs()` |
| `GroupFixtureLogs`, `RejectedFixtureLog` | Valid and rejected ADR 0008 group and page-delete fixture logs (`S2-04`) |
| `BoardFixtureLogs` | Sprint 3 multi-board and `canvas-ops` 1.2 fixtures (`titledBoard`, `renamedBoard`, `untitledSprint2Board`, `fiftyBoardsTwentyStrokesEach`, `allMultiBoardNamed`, `S3-05`) |
| `FakeBoardPdfExporter` | Configurable in-memory `BoardPdfExporter` fake supporting delay, one-shot failure injection, and export recording (`S5-04`) |
| `PageBackgroundFixtures` | Deterministic Sprint 5 fixture board exercising `plain`, `ruled`, `grid`, `dots`, and `set_page_background` (`1.3`) with undo/redo (`S5-04`) |
| `FakeBoardImageExporter` | In-memory `BoardImageExporter` fake recording `(BoardId, PageId)` calls with success/failure overrides, `delayMs`, and a `hold`/`release` gate (`S6-04`) |
| `PageTitleFixtures` | Deterministic Sprint 6 `set_page_title` (`1.4`, ADR 0012) fixture logs covering set, rename, clear (`null`), undo, and redo (`S6-04`) |
| `LassoFixtures` | Deterministic Sprint 6 multi-stroke page, lasso polygon, and grouped (`1.1`) move, duplicate, and delete fixture logs (`S6-04`) |
| `FakeLocalImageAssetStore` | In-memory `LocalImageAssetStore` fake supporting put/get/delete, orphan cleanup, failure injection, and reset without disk I/O (`S7-06`) |
| `TeachingElementsFixtures` | Deterministic Sprint 7 fixture logs covering all 5 shapes, UTF-8/Devanagari text, image with required `alt`, grouped mixed resize (`1.1`), and `reorder_pages` (`1.5`) undo/redo (`S7-06`) |
| `FakeBoardBackupExporter`, `FakeBoardBackupImporter`, `PowerToolsFixtures` | In-memory backup fakes with failure injection/hold gates and deterministic Sprint 8 fixtures for `reorder_elements` (`1.6`), grouped duplicate/clear page (`1.1`), and corrupt ZIP bytes (`S8-06`) |
| `FakeBoardThumbnailProvider`, `BetaPolishFixtures` | In-memory thumbnail provider fake (per-board PNG bytes, call tracking, failure injection, hold/release gate) and deterministic Sprint 9 fixtures for starter templates (`TP1`) and cross-board duplication sharing `AssetId` (`BD1`) (`S9-03`) |
| `FakePdfPageImporter`, `FakePdfPageStreamImporter`, `FakeElementClipboard` | In-memory PDF page importer fakes (buffered and sequential streaming with partial failure injection, call tracking, truncation/failure overrides, hold/release gate) and call-tracking `ElementClipboard` fake (`S10-03`, `S13-02`, `PI1`, `PI2`, `CP1`) |
| `FakeInkShapeRecognizer`, `ClassroomV3Fixtures` | Call-tracking `InkShapeRecognizer` fake and deterministic Sprint 11 rectangle/ellipse/scribble strokes plus Unicode/overflow `boardTags` fixtures (`S11-03`, `IS1`, `HT2`) |
| `FakeStrokeRecognizer`, `FakeHandwritingModelManager`, `HandwritingFixtures` | Call-tracking `StrokeRecognizer` and `HandwritingModelManager` fakes plus deterministic English/Hindi stroke fixtures for Sprint 12 tests (`S12-04`, `HR1`, `HR2`) |
| `FakeBoardPdfOptionsExporter` | Call-tracking `BoardPdfOptionsExporter` fake recording `(Board, PdfExportOptions)` with failure injection and delay (`S14-02`, `PDF4`) |
| `FakePageThumbnailProvider` | In-memory cache-only `PageThumbnailProvider` fake recording `(BoardId, PageId)` calls with defensive byte copies and one-shot failure injection (`S15-02`, `PG1`) |
| `FakePreviewCacheManager` | In-memory `PreviewCacheManager` fake tracking call counts with one-shot failure injection and reset (`S16-02`, `ST4`) |
| `FakeAiProvider` | Deterministic in-memory `AiProvider` fake recording `AiRunRequest`s and emitting scripted `AiStreamEvent`s with optional delay (`S17-02`, ADR 0017) |
| `FakeGatewayEndpointRepository` | In-memory `GatewayEndpointRepository` fake validating HTTPS/optional loopback URLs and counting token clears (`S18-02`) |

## Allowed dependencies
`core:domain`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:testing:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
