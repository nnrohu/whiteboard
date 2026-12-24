# S10-02: domain: `PdfPageImporter`, `ImportPdfPagesUseCase`, `ElementClipboard`, `PasteElementsUseCase`

## Goal
Add pure-Kotlin ports and use cases in `core:domain` for bounded PDF page import (`MAX_IMPORT_PDF_PAGES = 20`, asset cleanup on failure) and cross-page element copy/paste (clamped page-unit offset, shared `AssetId`, reusing `cloneElementWithNewId`).

## Assigned role
A0 Architect

## Paths
- `core/domain/`

## Acceptance criteria
- [ ] Pure Kotlin (`core:domain` dependency rules clean)
- [ ] Unit tests cover empty/oversized PDF import, rollback cleanup, same-page offset clamping, cross-page paste, and grouped undo
- [ ] `:core:domain:check :architecture-tests:test` pass
