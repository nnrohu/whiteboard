# S14-02: `core:model` + `core:domain` + `core:testing`: rotation math/use case and PDF export options port

## Goal
Add `ElementRotation` helpers + rotated `LassoHitTest` support in `core:model`, `RotateSelectionUseCase` (atomic `remove` + `add` + z-order-preserving `reorder_elements` op group, zero contract bump) and `PdfExportScope`/`PdfExportOptions`/`BoardPdfOptionsExporter`/`ExportBoardPdfWithOptionsUseCase` in `core:domain`, plus fakes and unit tests in `core:testing`.

## Assigned role
A0 Architect

## Paths
- `core/model/`, `core/domain/`, `core/testing/`

## Acceptance criteria
- [ ] `ElementRotation` normalizes angles (`-180..180`, `0` -> `null`), inverse-rotates hit-test points, and handles null/zero fast paths
- [ ] `RotateSelectionUseCase` rotates any single element atomically with single-step Undo/Redo preserving z-order
- [ ] `PdfExportOptions` / `BoardPdfOptionsExporter` keep existing `BoardPdfExporter` untouched (open/closed)
- [ ] Unit tests green across `core:model`, `core:domain`, and `core:testing`
