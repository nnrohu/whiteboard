# contracts

JSON Schemas shared by the app and the backend. Owner: **A0 Architect**. Every change needs an ADR
and A0 review; a breaking change bumps the major version.

| File | Version | What it describes |
| --- | --- | --- |
| [canvas-ops.schema.json](canvas-ops.schema.json) | 1.6 | `CanvasOp`: every change to a board ([ADR 0002](../docs/adr/0002-canvas-ops-as-single-write-path.md)); 1.1 adds the optional `groupId` ([ADR 0008](../docs/adr/0008-op-groups-and-canvas-ops-1-1.md)); 1.2 adds the non-undoable board-level `set_board_title` ([ADR 0009](../docs/adr/0009-board-level-ops-and-board-delete.md)); 1.3 adds page-level `set_page_background` ([ADR 0011](../docs/adr/0011-set-page-background-and-canvas-ops-1-3.md)); 1.4 adds page-level `set_page_title` ([ADR 0012](../docs/adr/0012-set-page-title-and-canvas-ops-1-4.md)); 1.5 adds the undoable board-level `reorder_pages` ([ADR 0013](../docs/adr/0013-reorder-pages-and-canvas-ops-1-5.md)); 1.6 adds the undoable page-level `reorder_elements` ([ADR 0014](../docs/adr/0014-reorder-elements-and-canvas-ops-1-6.md)) |
| [agent-tools.schema.json](agent-tools.schema.json) | 1.1 | Untrusted agent tool calls (`create_page`, `set_page_background`, `set_page_title`, `add_text`, `add_shape`, `add_equation`) streamed from `backend/agent-gateway` to `core:ai` ([ADR 0003](../docs/adr/0003-ai-only-via-backend.md), [ADR 0017](../docs/adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)); 1.1 adds optional `tempPageId` on `create_page` and `tmp_...` `pageRef` linking ([ADR 0019](../docs/adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md)). Owned by A4, reviewed by A0. |

## Rules

- Schemas use [JSON Schema 2020-12](https://json-schema.org/specification) and are strict: unknown
  fields are rejected (`unevaluatedProperties: false`).
- Every op carries `schemaVersion`. Minor versions only add optional fields, op types or element
  kinds; anything else is a major version. A writer uses the lowest version that describes the op
  (1.1 only for a page-level op with a `groupId`, 1.2 only for `set_board_title`, 1.3 only for
  `set_page_background`, 1.4 only for `set_page_title`, 1.5 only for `reorder_pages`, 1.6 only for
  `reorder_elements`), and every reader learns a version before any writer sends it.
- Page-level ops need a `pageId`; board-level ops (`set_board_title` since 1.2, `reorder_pages`
  since 1.5) have none and never carry `groupId`. `set_board_title` also forbids `revertsOpId`,
  while `reorder_pages` and `reorder_elements` allow optional `revertsOpId` for undo/redo.
- Rules that span several ops (undo and redo, groups, id reuse) are in ADR 0008; board titles and
  board delete are in ADR 0009; `set_page_background` undo rules are in ADR 0011; `set_page_title`
  title validation and undo rules are in ADR 0012; `reorder_pages` permutation and undo rules are
  in ADR 0013; `reorder_elements` permutation and undo rules are in ADR 0014. JSON Schema checks
  one op at a time, so those rules are tested in `core:model` and `core:data`, not by the fixtures here.
- Colours are design tokens (`ink.primary`), positions are page units (a page is 1600 x 900).
- Images carry an `assetId` and required `alt` text, never inline bytes.

## Fixtures and contract tests

- Static schema fixtures (`CanvasOpsSchemaTest`): `fixtures/canvas-ops/valid/` holds ops that must validate; `fixtures/canvas-ops/invalid/` holds ops that must be rejected, one broken rule per file (the file name says which). When you change the schema, add fixtures for the new rule in both folders.
- App-emitted op validation (`AppCanvasOpsContractTest`, `S1-11`, `S2-14`, `S3-13`, test dependency on `core:testing`): executes the domain use cases (`OpenOrCreateBoardUseCase`, `CreateBoardUseCase`, `RenameBoardUseCase`, `AddStrokeUseCase`, `EraseStrokesUseCase`, `AddPageUseCase`, `DeletePageUseCase`, `UndoUseCase`, `RedoUseCase`), 80-code-point emoji board titles, `StrokeSplitter` >10k split strokes, `FixtureBoards.allNamed()`, `GroupFixtureLogs`, `BoardFixtureLogs.allMultiBoardNamed()`, and `BoardFixtureLogs.fiftyBoardsTwentyStrokesEach()`, asserting every emitted `CanvasOp` validates against `canvas-ops.schema.json` (with `formatAssertionsEnabled = true`) and round-trips through `CanvasOpJson`.

Run the contract tests with `./gradlew :contracts:test` (also part of `./gradlew check`).
