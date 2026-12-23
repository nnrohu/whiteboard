# Sprint 7: teaching elements and page ordering

Tasks for the approved spec [docs/specs/teaching-elements-and-page-order.md](../../specs/teaching-elements-and-page-order.md)
(approved by the product owner on 2026-12-23). A task starts only when everything it depends on is
merged. Roles: A0, A1, A2, A6, A7 and A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first | [S7-01](S7-01-reorder-pages-op-adr-0013.md): contracts: `reorder_pages` op (`canvas-ops` 1.5) and ADR 0013 | A0 Architect | Spec approval |
| 1. Contract first | [S7-02](S7-02-designsystem-elements-tokens-icons.md): designsystem: shape/text/image/reorder icons and resize-handle tokens | A1 Design system | Spec approval |
| 2. Core layers | [S7-03](S7-03-model-reorder-and-element-transform.md): model: `ReorderPages` (`1.5`), mixed lasso hit-test and resize math | A2 Canvas and ink | S7-01 |
| 2. Core layers | [S7-04](S7-04-domain-elements-and-reorder-use-cases.md): domain: shape/text/image/resize/reorder use cases and `LocalImageAssetStore` | A0 Architect | S7-03 |
| 2. Core layers | [S7-05](S7-05-data-local-image-asset-store.md): data: app-private `LocalImageAssetStore` and board-delete cleanup | A6 Data (A9 review) | S7-04 |
| 2. Core layers | [S7-06](S7-06-testing-elements-fakes-fixtures.md): testing: `FakeLocalImageAssetStore` and teaching-element fixtures | A7 QA | S7-04 |
| 2. Core layers | [S7-07](S7-07-ink-element-renderers-and-resize.md): ink: shape/text/image renderers (board/present/PDF/PNG) + resize handles | A2 Canvas and ink | S7-02, S7-03 |
| 3. UI & wiring | [S7-08](S7-08-board-shapes-text-image-reorder.md): board: shape picker, text/alt dialogs, resize handles and reorder buttons | A2 Canvas and ink | S7-04, S7-06, S7-07 |
| 3. UI & wiring | [S7-09](S7-09-app-wire-photo-picker-and-assets.md): app: wire Photo Picker, asset store and image provider across renderers | A0 Architect (A9 review) | S7-05, S7-07, S7-08 |
| 4. Verification | [S7-10](S7-10-e2e-benchmarks-sm-m526b.md): tests: Sprint 7 E2E and `StartupBenchmark` on `SM-M526B` | A7 QA | S7-09 |
| 4. Verification | [S7-11](S7-11-emulator-regression-checks.md): tests: `Api24_Tablet` and `Pixel_Tablet` regression check | A7 QA | S7-09 |
| 4. Verification | [S7-12](S7-12-manual-talkback-walkthroughs.md): manual: TalkBack checklist carry-overs + Sprint 7 flows | A7 QA (manual) | S7-09 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| EL1 | [Shapes (`line`, `arrow`, `rectangle`, `ellipse`, `triangle`)](../../specs/teaching-elements-and-page-order.md#shapes-text-and-local-images-el1el4) | S7-02, S7-04, S7-06, S7-07, S7-08, S7-10 |
| EL2 | [Text (`hand`/`print`, size, colour, UTF-8/Devanagari)](../../specs/teaching-elements-and-page-order.md#shapes-text-and-local-images-el1el4) | S7-02, S7-04, S7-06, S7-07, S7-08, S7-10 |
| EL3 | [Local images (`PickVisualMedia`, `alt` text, `filesDir/assets/`)](../../specs/teaching-elements-and-page-order.md#shapes-text-and-local-images-el1el4) | S7-04, S7-05, S7-07, S7-08, S7-09 |
| EL4 | [Asset cleanup on board delete (undo-safe)](../../specs/teaching-elements-and-page-order.md#shapes-text-and-local-images-el1el4) | S7-05 |
| LS5 | [Cross-kind lasso select, move, duplicate, delete](../../specs/teaching-elements-and-page-order.md#multi-element-lasso--resize-ls5ls6) | S7-03, S7-04, S7-07, S7-08, S7-10 |
| LS6 | [Corner resize handles (aspect-locked for images)](../../specs/teaching-elements-and-page-order.md#multi-element-lasso--resize-ls5ls6) | S7-02, S7-03, S7-04, S7-07, S7-08, S7-10 |
| RO1 | [`reorder_pages` op (`canvas-ops` 1.5, ADR 0013)](../../specs/teaching-elements-and-page-order.md#page-reordering-ro1ro2) | S7-01, S7-03, S7-04, S7-06 |
| RO2 | [Up/Down page reorder buttons in `"Pages"` sheet](../../specs/teaching-elements-and-page-order.md#page-reordering-ro1ro2) | S7-02, S7-08, S7-10 |
| S1 | [Zero `INTERNET`/storage perms, strict `AssetId` validation](../../specs/teaching-elements-and-page-order.md#security-offline--accessibility-s1-x1) | S7-05, S7-09 |
| X1 | [48 dp targets, contrast, TalkBack, light/dark screenshots + a11y](../../specs/teaching-elements-and-page-order.md#security-offline--accessibility-s1-x1) | S7-02, S7-08, S7-12 |
| V1 | [E2E, benchmarks, API 24/36 regression, manual checklist](../../specs/teaching-elements-and-page-order.md#verification-v1) | S7-10, S7-11, S7-12 |

## Rules

- Zero new dependencies; zero `INTERNET` or broad storage permissions.
- Every PR verified with CI green before squash-merge.
- `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S7-11`.
- `#63` remains separate and open.
