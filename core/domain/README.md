# core:domain

**Owner:** A0 Architect · **Layer:** Domain (pure Kotlin)

## Purpose
Use cases (one action each) and the focused domain interfaces other layers implement (`BoardReader`, `BoardSummaryReader`, `BoardDeleter`, `PageRevisionReader`, `OpLogReader`, `OpLogWriter`, `PageDeleter`, `TeacherIdProvider`, `SessionSettingsRepository`, `BoardTitleFormatter`, `IdGenerator`, `DispatcherProvider`). Exposes `core:model` and `kotlinx.coroutines` as `api` dependencies.

## Public API
Types other modules may use live in `com.chalkmate.core.domain.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardSummary`, `BoardSummaryReader` | Payload-free summary records and reactive/suspend queries for listing boards newest-first without decoding op logs (`BH1`, `F9`) |
| `BoardDeleter` | Fun interface for permanently deleting a whole board under ADR 0009 (`BH5`, `SV2`) |
| `PageRevision`, `PageRevisionReader` | Reads a page's latest `lastSeq` revision without decoding payloads, enabling saved-image-first open (`F5`) |
| `BoardReader` | Read-only reactive and suspend queries for known board IDs and reconstructed `Board` state (raises/emits `CorruptOpLogException` on undecodable rows) |
| `OpLogReader` | Read-only reactive and suspend access to a board's append-only `CanvasOp` log (raises/emits `CorruptOpLogException` on undecodable rows) |
| `OpLogWriter`, `InvalidCanvasOpException`, `CorruptOpLogException` | Single validated atomic write path for appending single or grouped `CanvasOp` records (`ADR 0002`, `ADR 0006`, `ADR 0008`, `ADR 0009`), plus corrupt-log error (`Q5`) |
| `PageDeleter` | Fun interface for deleting a non-last page in a single grouped write (`DP1`–`DP4`, `DP8`) |
| `TeacherIdProvider` | Supplies the persistent local teacher `UserId` (`u_<ulid>`) for teacher-authored ops |
| `SessionSettingsRepository`, `SessionSettings`, `DrawingTool`, `ThemeMode` | Reactive persistence and transition rules for active board/page, `lastPageByBoard`, `startOnHome`, `lastPageFor`, `withStartOnHome`, `withoutBoard`, tool, per-tool colour tokens, `stylusOnly`, `themeMode`, `defaultPageBackground`, `penWidthPreset`, and `highlighterWidthPreset` (`SO1`, `BH3`, `N1`, `Q3`, `Q6`, `PP3`) |
| `BoardTitleFormatter` | Formats locale-aware creation-time default board titles (`BH2`) |
| `IdGenerator` | Generates schema-valid typed IDs (`OpId`, `BoardId`, `PageId`, `ElementId`, `GroupId`, `AssetId`, `UserId`, `RunId`) |
| `DispatcherProvider` | Injectable `main`, `io`, and `default` `CoroutineDispatcher` contract (`ARCH-002` pure Kotlin) |
| `OpenOrCreateBoardUseCase` | Opens the requested board ID, or creates a new distinct board when `null` |
| `CreateBoardUseCase`, `RenameBoardUseCase`, `DeleteBoardUseCase`, `ObserveBoardSummariesUseCase` | Board management use cases (`BH1`–`BH6`, ADR 0009): atomic `create_page` + `set_board_title`, trimmed 80-code-point rename (no-op if unchanged), guarded whole-board delete, and newest-first summary stream |
| `StartDestination`, `ResolveStartDestinationUseCase` | Resolves initial app route (`Home` vs `Board`, creating one board on very first launch, `N1`) |
| `AddStrokeUseCase` | Atomically appends `add_element` stroke ops (`1.0` single part; shared `groupId` / `1.1` multi-part) with teacher author |
| `EraseStrokesUseCase` | Atomically appends `remove_element` ops (`1.0` single ID; shared `groupId` / `1.1` multiple distinct IDs) with teacher author |
| `AddPageUseCase` | Inserts a new plain page directly after a given page with teacher author |
| `DeletePageUseCase` | Implements `PageDeleter`; removes elements top-down then `remove_page` in one grouped write (`1.1` if non-empty, `1.0` if empty), allowing system first page deletion when other pages exist |
| `UndoUseCase`, `RedoUseCase` | Appends ADR 0006/0008 inverse op groups via `undoGroup`/`redoGroup` (`invoke` retained as compatibility helper) |
| `ObserveBoardHistoryUseCase` | Incrementally observes a board's reduced scene graph and two-stack group undo/redo state off the main thread |
| `ExportedPdf`, `BoardPdfExporter`, `ExportBoardPdfUseCase` | Pure-Kotlin descriptor, port, and use case for exporting a non-empty board as an offline Notes PDF (`PDF1`–`PDF3`) |
| `SetPageBackgroundUseCase` | Appends teacher-authored `set_page_background` (`1.3`, ADR 0011), suppressing no-op changes |
| `MIME_TYPE_PNG`, `ExportedImage`, `BoardImageExporter`, `ExportPageImageUseCase` | Pure-Kotlin descriptor, port, and use case for exporting a single page as an offline light-paper PNG (`PNG1`–`PNG2`) |
| `SetPageTitleUseCase` | Trims/validates and appends teacher-authored `set_page_title` (`1.4`, ADR 0012), mapping blank to `null` and suppressing no-op changes |
| `MoveElementsUseCase`, `DuplicateElementsUseCase`, `DeleteElementsUseCase`, `ResizeElementsUseCase` | Atomic lasso editing use cases across strokes, shapes, text and images emitting `1.0` single or `1.1` grouped `update_element`, `add_element`, and `remove_element` ops (`LS2`–`LS6`) |
| `LocalImageAssetStore`, `AddShapeUseCase`, `AddTextUseCase`, `UpdateTextUseCase`, `AddEquationUseCase`, `UpdateEquationUseCase`, `DEFAULT_EQUATION_SIZE`, `InsertImageUseCase`, `UpdateImageAltUseCase`, `ReorderPagesUseCase` | Pure-Kotlin local PNG asset store contract and use cases for shapes (`EL1`), text (`EL2`), equations (`EQ1`), images with required `alt` (`EL3`), and undoable page reordering (`1.5`, ADR 0013, `RO1`–`RO2`) |
| `ObserveThemeModeUseCase`, `UpdateThemeModeUseCase`, `UpdateDefaultPageBackgroundUseCase`, `UpdateStylusOnlyUseCase` | Single-action use cases updating persisted Settings preferences (`Q3`, `Q6`) |
| `BoardSortOrder`, `MIME_TYPE_CHALKMATE_BACKUP`, `BACKUP_FILE_EXTENSION`, `ExportedBackup`, `ImportedBoardResult`, `BoardBackupExporter`, `BoardBackupImporter`, `ExportBoardBackupUseCase`, `ImportBoardBackupUseCase`, `DuplicatePageUseCase`, `ClearPageUseCase`, `ReorderElementsUseCase`, `UpdatePenWidthPresetUseCase`, `UpdateHighlighterWidthPresetUseCase` | Pure-Kotlin Sprint 8 power-tools contracts and use cases for duplicate page (`PP1`), clear page (`PP2`), thickness presets (`PP3`), element z-order (`1.6`, ADR 0014, `ZO1`–`ZO2`), Home sort (`HS1`), and `.chalkmate` backup export/import (`BK1`–`BK2`) |
| `BoardTemplate`, `BoardTemplatePageSpec`, `BoardThumbnailProvider`, `CreateBoardFromTemplateUseCase`, `DuplicateBoardUseCase` | Pure-Kotlin Sprint 9 contracts and use cases for starter board templates (`TP1`), full board duplication reusing `AssetId`s safely (`BD1`), and cached Home thumbnail lookup (`HT1`) |
| `MAX_IMPORT_PDF_PAGES`, `DEFAULT_PASTE_OFFSET`, `ImportedPdfResult`, `PdfPageStreamSummary`, `ImportPdfSummary`, `PdfPageImporter`, `PdfPageStreamImporter`, `ImportPdfPagesUseCase`, `ElementClipboardSnapshot`, `ElementClipboard`, `InMemoryElementClipboard`, `PasteElementsUseCase` | Pure-Kotlin contracts and use cases for bounded streaming PDF page import with rollback cleanup (`PI1`, `PI2`) and in-memory cross-page copy/paste reusing `ElementTransform` (`CP1`) |
| `RecognizedShape`, `InkShapeRecognizer`, `DefaultInkShapeRecognizer`, `SnapSelectionToShapeUseCase`, `MAX_TAGS_PER_BOARD`, `MAX_TAG_LENGTH`, `requireValidBoardTag`, `normalizeBoardTags`, `SetBoardTagsUseCase`, `CopyBoardTagsUseCase`, `FilterBoardsByTag` | Pure-Kotlin Sprint 11 geometric Ink-to-Shape snapping (`IS1`, atomic ADR 0008 group) and validated per-board tag persistence/filtering (`HT2`, `SessionSettings.boardTags`) |
| `HandwritingLanguage`, `HandwritingModelState` (incl. `Checking`), `HandwritingModelManager`, `StrokeRecognizer`, `RecognizeStrokesResult`, `UpdateHandwritingLanguageUseCase`, `RecognizeStrokesToTextUseCase`, `SessionSettings.handwritingLanguage` | Pure-Kotlin on-device handwriting recognition ports, `Checking` state (`HR3`), and atomic ADR 0008 stroke-to-text conversion (`HR1`, `HR2`) |
| `PdfExportScope`, `PdfExportOptions`, `BoardPdfOptionsExporter`, `ExportBoardPdfWithOptionsUseCase`, `RotateSelectionUseCase` | Pure-Kotlin Sprint 14 PDF export options port/use case (`PDF4`, open/closed extension of `BoardPdfExporter`) and atomic element rotation/reset use case (`RT1`, zero `canvas-ops` bump) |
| `PageThumbnailProvider` | Read-only cache-only port returning downscaled cached PNG bytes for `(BoardId, PageId)` inside the Board `"Pages"` jump sheet (`PG1`, `S15-02`) |
| `PreviewCacheManager` | Pure-Kotlin port inspecting and clearing disposable dry-page preview caches without touching boards or local images (`ST4`, `S16-02`) |
| `AiProvider`, `AiRunRequest`, `AiBoardSnapshot`, `AiPageSnapshot`, `AiElementSummary`, `TempPageId`, `AiPageTarget`, `AiToolCall`, `pageTargetOrNull`, `AiStreamEvent`, `AiErrorKind`, `AiRunException`, `AiDraft`, `GenerateLessonPlanUseCase`, `AcceptAiDraftUseCase` | Pure-Kotlin Sprint 17–19 Autopilot ports and use cases matching `contracts/agent-tools.schema.json` `1.0`/`1.1`, resolving `tempPageId` draft links, supporting optional `selectedToolCallIds` filtering, and committing contiguous same-page `Author.Ai(runId)` element adds as grouped `1.1` ops atomically only on explicit accept (`S17-02`, `S18-02`, `S19-03`, ADR 0017–0019) |
| `GatewayUrlResult`, `GatewayEndpointRepository`, `GatewayHealthResult`, `GatewayHealthChecker` | Pure-Kotlin optional Autopilot gateway base URL contract validating and persisting HTTPS (or explicit debug loopback) endpoints, plus `/healthz` readiness probe port (`S18-02`, `S21-03`, ADR 0017, ADR 0021) |
| `MAX_MATH_EXPRESSION_LENGTH`, `MathOperation`, `MathSolveRequest`, `MathSolveResult`, `MathSolver` | Pure-Kotlin deterministic symbolic math solver port matching `backend/tools/` (`evaluate`, `simplify`, `factor`, `expand`, `solve`, `differentiate`, `integrate` via `POST /v1/tools/math/solve`, `S20-04`, `S23-05`, ADR 0020) |
| `InsertSolvedStepsUseCase` | Pure-Kotlin use case inserting a solved `Element.Equation` plus optional numbered-steps `Element.Text` block as one atomic undoable `CanvasOp` group clamped to `1600×900` (`S22-04`, ADR 0002, ADR 0020) |
| `DiagramCategory`, `ClassroomDiagramKind`, `InsertClassroomDiagramUseCase` | Pure-Kotlin offline classroom diagram presets (`15` templates across `MATH`, `ORGANIZERS`, and `SCIENCE`) emitted as one atomic undoable group of `add_element` ops under `canvas-ops` `1.6` (`S22-05`, `S24-10`, ADR 0002) |
| `GeometryToolKind`, `RulerState`, `AngleToolState`, `CompassState`, `SetSquarePreset`, `SetSquareState`, `SetSquareMath`, `ArcSamplingSpec`, `GeometryToolboxState`, `GeometryToolboxMath`, `CommitGeometryUseCase` | Pure-Kotlin interactive Geometry Box models, angle/triangle math, and atomic `canvas-ops` `1.6` commit operations for `Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, and `Set Square` (`45°` / `30°–60°`) (`S23-02`, `S24-03`, `S24-04`, `S24-06`, ADR 0002) |
| `FlipAxis`, `canFlipSelection`, `FlipSelectionUseCase` | Pure-Kotlin horizontal/vertical lasso reflection mirroring `Element.Stroke` points or reflecting multi-element positions in one undoable `GroupId` under `canvas-ops` `1.6` without mirroring lone `Text`/`Equation`/`Image`/`Shape` (`S24-07`) |
| `FormulaSubject`, `FormulaCard`, `FormulaLibrary` | Curated offline pure-Kotlin catalog of `110` teacher-verified `Mathematics`, `Physics`, and `Chemistry` formulas searchable by subject and query, with optional allow-listed SymPy pre-fill expressions (`S24-08`) |

## Allowed dependencies
`core:model`. Imports limited to the Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build (`ARCH-002`, `ARCH-004`, `ARCH-005`, `checkModuleDependencies`).

## How to test
- Unit tests: `./gradlew :core:domain:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
