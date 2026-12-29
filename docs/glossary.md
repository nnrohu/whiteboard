# Glossary

Use these words, with these meanings, in code, specs, issues and PRs. If you need a new term, add it
here in the same PR.

## Board content

| Term | Meaning | In code |
| --- | --- | --- |
| **Board** | One teacher's whiteboard document: an ordered list of pages. A lesson usually lives on one board. | `Board`, id prefix `b_` |
| **Page** | One screen-sized canvas inside a board, with a background (plain, ruled, grid, dots). | `Page`, id prefix `p_` |
| **Element** | Anything placed on a page: a stroke, text, shape, equation or image. Has an id, a kind and bounds. | `Element`, id prefix `e_` |
| **Stroke** | Freehand ink: a list of points (position, pressure, time) drawn with a brush. | `Stroke` |
| **Bounds** | An element's axis-aligned box on the page, in page units: `x`, `y`, `w`, `h`. | `Bounds` |
| **Page units** | The page's own coordinate space, independent of screen size and zoom. A page is 1600 x 900 units at 16:9. | |
| **Viewport** | What part of the page is on screen: a zoom level (1 = the page fits the window, up to 4) and the page position at the top-left of the screen. View state only: never an op, never undone, never saved with the board ([ADR 0010](adr/0010-viewport-is-view-state.md)). | `Viewport` |
| **Design token** | A named style value such as `ink.default`, resolved to a real colour by the current theme (light or dark). Elements store tokens, never raw colours. | `core:designsystem` |
| **Scene graph** | The in-memory tree Board → Page → Element that the canvas renders. | `core:model` |

## Changing the board

| Term | Meaning | In code |
| --- | --- | --- |
| **CanvasOp** (canvas operation, op) | One change to a board, such as `add_element` or `update_element`. The only way anything changes a board. Defined in `contracts/canvas-ops.schema.json`. | `CanvasOp` |
| **Op log** | The append-only list of every `CanvasOp` applied to a board. The board's state is the result of replaying it. Ops are removed only when the whole board is deleted ([ADR 0009](adr/0009-board-level-ops-and-board-delete.md)). | `core:data` |
| **Board-level op** | An op about the board as a whole, with no `pageId` or `groupId`. `set_board_title` (`1.2`, [ADR 0009](adr/0009-board-level-ops-and-board-delete.md)) forbids `revertsOpId` and never enters undo/redo; `reorder_pages` (`1.5`, [ADR 0013](adr/0013-reorder-pages-and-canvas-ops-1-5.md)) allows `revertsOpId` and is undoable. | `CanvasOp` |
| **Board title** | The name a teacher sees on the home screen: the latest `set_board_title` in the board's log, 1 to 80 characters on one line. New boards get the date and time they were made. | `set_board_title` |
| **Page background** | The paper pattern drawn in page units behind ink on a page: `plain`, `ruled`, `grid` or `dots`. Chosen on `create_page` or changed on an existing page with `set_page_background` (`canvas-ops` 1.3, [ADR 0011](adr/0011-set-page-background-and-canvas-ops-1-3.md)). | `PageBackground`, `set_page_background` |
| **Page title** | An optional single-line label for a page shown in the page-jump sheet and Present page list: either `null` (untitled) or 1 to 80 Unicode code points, trimmed, with no control chars or line/paragraph separators. Changed or cleared on an existing page with `set_page_title` (`canvas-ops` 1.4, [ADR 0012](adr/0012-set-page-title-and-canvas-ops-1-4.md)). | `set_page_title` |
| **Page order** | The ordered sequence of a board's live pages (`index` `0..n-1`), changed atomically with the undoable board-level `reorder_pages` op carrying a complete permutation of live `pageIds` (`canvas-ops` 1.5, [ADR 0013](adr/0013-reorder-pages-and-canvas-ops-1-5.md)). | `reorder_pages` |
| **Element z-order** | The back-to-front stacking order of a page's live elements (first drawn at the back, last drawn on top), changed atomically with the undoable page-level `reorder_elements` op carrying a complete permutation of live `elementIds` (`canvas-ops` 1.6, [ADR 0014](adr/0014-reorder-elements-and-canvas-ops-1-6.md)). | `reorder_elements` |
| **Diagram preset** | A built-in offline classroom diagram (`15` templates across `Math`, `Organizers`, and `Science`, incl. `Coordinate axes`, `Number line`, `3×3 Table`, `Bohr atom starter`, `Simple circuit frame`) inserted as an atomic undoable group of editable shapes and text via `canvas-ops` 1.6 (`S22-05`, `S24-10`, `S24-11`). | `DiagramCategory`, `ClassroomDiagramKind`, `InsertClassroomDiagramUseCase` |
| **Geometry Box** | Ephemeral interactive drafting overlays (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, `Set Square` `45°` / `30°–60°`) with live measurement readouts (`cm`, `°`, `rad`, `C`, `s`) and snapping; only committed strokes/shapes become `CanvasOp`s (`S23-02`–`S23-04`, `S24-04`–`S24-06`). | `GeometryToolKind`, `SetSquarePreset`, `SetSquareState`, `GeometryToolboxState`, `InkGeometryOverlay` |
| **Lasso flip** | Horizontal or vertical reflection of selected strokes (point mirroring) or multi-element selections (position reflection) in one undoable `GroupId` under `canvas-ops` 1.6, keeping lone `Text`/`Equation`/`Image`/`Shape` upright (`S24-07`). | `FlipAxis`, `canFlipSelection`, `FlipSelectionUseCase` |
| **Formula library** | Curated offline pure-Kotlin catalog (`110` cards across `Mathematics`, `Physics`, `Chemistry`) searchable by title, topic, or LaTeX with `Insert formula` and non-auto-sending `Solve with SymPy` pre-fill (`S24-08`, `S24-09`). | `FormulaSubject`, `FormulaCard`, `FormulaLibrary` |
| **Author** | Who produced an op: a `teacher`, the `ai` (with its run id) or the `system` (migration, import or template). Drives "added by AI" marking. | `Author` |
| **Undo / redo** | Reverting the top op group: appending the inverse of each of its ops in reverse order (undo), or of each op of the undo group (redo), each with `revertsOpId` pointing to the op it reverts; re-adding an element or page restores its original stacking position or page index ([ADR 0008](adr/0008-op-groups-and-canvas-ops-1-1.md)). Undo and redo never delete ops; ops leave the log only when the whole board is deleted ([ADR 0009](adr/0009-board-level-ops-and-board-delete.md)). | `UndoRedoHistory` |
| **Op group** | The ops of one gesture or one undo or redo step (an eraser drag, a split stroke, a page delete), sharing a `groupId` and written together; undo and redo revert a whole group. An op without a `groupId` is a group of one. `canvas-ops` 1.1 ([ADR 0008](adr/0008-op-groups-and-canvas-ops-1-1.md)). | `groupId` |
| **Contract version** | The `schemaVersion` carried by every op (`1.0`). Minor = backwards-compatible addition; major = breaking change with an ADR. | `schemaVersion` |

## AI

| Term | Meaning | In code |
| --- | --- | --- |
| **Agent** | The AI model plus our orchestration in `backend/agent-gateway`, acting on a teacher's request. Not to be confused with an *agent role*. | |
| **Run** | One agent request from start to finish ("explain photosynthesis on page 3"). Every op it produces carries its run id. | `runId`, prefix `run_` |
| **Tool** | A named action the agent may request, such as `add_element`, `create_page`, `insert_equation` or `create_quiz`. Each has a JSON Schema in `contracts/`. | `CanvasTool`, `ToolRegistry` |
| **Tool call** | One request from the agent to use a tool, with arguments. The app validates it against the schema and maps it to one or more ops. | |
| **Board snapshot** | What the agent sees: a rendered image of the page plus a JSON description of its elements. The agent never reads the database. | |
| **AI provider** | Something that runs a model: our backend (cloud models) or on-device Gemini Nano. All implement `AiProvider`. | `AiProvider` |
| **Temp page ID** | A run-scoped placeholder ID (`tmp_...`) emitted by `create_page` under `agent-tools` 1.1 so subsequent draft items can target a new page before it is accepted into the op log ([ADR 0019](adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md)). | `TempPageId`, `AiPageTarget` |
| **Math solver** | Deterministic symbolic maths service backed by AST-whitelisted SymPy in `backend/tools/` (`POST /v1/tools/math/solve`) and a server-only `verify_math` tool in the gateway; never shipped in the APK ([ADR 0020](adr/0020-sympy-math-solver-and-backend-tools.md)). | `MathSolver`, `MathOperation`, `InsertSolvedStepsUseCase` |
| **Autopilot** | The feature where the AI plans and draws a whole lesson for the teacher to review before presenting. | `feature:autopilot` |

## Product

| Term | Meaning |
| --- | --- |
| **Teacher** | The app's user. The MVP has no student accounts. |
| **Present mode** | Full-screen board for projecting to a class, without editing chrome. `feature:present`. |
| **Share** | Exporting a board (PDF, image, link) for students. `feature:share`. |

## How we work

| Term | Meaning |
| --- | --- |
| **Agent role** | One of A0-A10 in [the plan](plan.md#3-agent-team): a fixed job with owned paths (see `CODEOWNERS`). |
| **Spec** | `docs/specs/<feature>.md`: user goal, screens, acceptance criteria, out of scope. Approved by the product owner before any code. |
| **ADR** | Architecture Decision Record in `docs/adr/`: one significant decision, its context and the options we rejected. |
| **Use case** | One domain action in `core:domain`, such as `GenerateLessonUseCase`. Does one thing. |
| **Repository** | A domain interface for reading and writing data (`BoardRepository`), implemented in `core:data`. |
| **Fake** | A simple working implementation of a domain interface for tests, in `core:testing`. Preferred over mocks. |
| **Convention plugin** | A Gradle plugin in `build-logic/` that holds shared build setup, such as `chalkmate.android.feature`. |
