# S6-02: domain: page title, lasso move/duplicate/delete and PNG exporter contracts

## Goal
Define pure-Kotlin domain interfaces and use cases for editing page titles, moving/duplicating/deleting lasso selections and exporting single-page PNG images.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [LS2](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS3](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PT1](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), [PNG1](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2)

## Depends on
[S6-01](S6-01-set-page-title-op-adr-0012.md)

## Paths
- `core/domain/src/main/`, `core/domain/src/test/`, `core/domain/README.md`

## In scope / out of scope
- In: `SetPageTitleUseCase` (no-op skip when normalized title unchanged), `MoveElementsUseCase`, `DuplicateElementsUseCase`, `DeleteElementsUseCase` (emitting `1.0`/`1.1` op groups via `BoardRepository`), `BoardImageExporter` / `ExportedImage` (`image/png`, pure Kotlin — no `android.net.Uri`) and `ExportPageImageUseCase`
- In: unit tests using fakes from `core:testing`
- Out: Android `Bitmap` / `FileProvider` code (handled by `S6-06` and `S6-10`)

## Contracts touched
Uses `set_page_title` (`1.4`), `update_element` (`1.0`/`1.1`), `add_element` (`1.1`) and `remove_element` (`1.1`).

## Acceptance criteria
- [ ] `core:domain` stays pure Kotlin (ARCH rules green)
- [ ] Use cases cover single-item, multi-item group, clamp-to-page, corrupt-board rejection and no-op suppression
- [ ] `./gradlew :core:domain:check :architecture-tests:test` passes

## Definition of done
CI green, reviewed by A7, docs updated by A10. Under ~400 changed lines.
