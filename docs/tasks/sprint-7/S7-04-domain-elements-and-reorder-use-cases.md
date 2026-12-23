# S7-04: domain: shape/text/image/resize/reorder use cases and `LocalImageAssetStore`

## Goal
Add pure-Kotlin domain contracts and use cases for shapes, text, local images, multi-element move/duplicate/delete/resize and page reordering.

## Assigned role
A0 Architect

## Paths
- `core/domain/src/main/`, `core/domain/src/test/`, `core/domain/README.md`

## Acceptance criteria
- [ ] Defines `LocalImageAssetStore` (pure Kotlin, zero `android.*` types)
- [ ] Adds `AddShapeUseCase`, `AddTextUseCase`, `UpdateTextUseCase`, `InsertImageUseCase`, `UpdateImageAltUseCase`, `ResizeElementsUseCase`, `ReorderPagesUseCase` and updates `Move`/`Duplicate`/`DeleteElementsUseCase` for mixed element kinds
- [ ] `:core:domain:check :architecture-tests:test` pass
