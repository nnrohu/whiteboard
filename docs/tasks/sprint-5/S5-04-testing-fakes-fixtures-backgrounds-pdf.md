# S5-04: testing: fakes and fixtures for backgrounds, settings and PDF export

## Goal
Supply shared fakes and fixture boards so `core:data`, `core:ink`, `feature:board`, `feature:settings` and `feature:share` test cleanly without mocks.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG3](../../specs/classroom-essentials.md#page-backgrounds), [PDF2](../../specs/classroom-essentials.md#offline-notes-pdf-export), [ST1](../../specs/classroom-essentials.md#settings)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-01](S5-01-page-background-op-adr-0011.md), [S5-02](S5-02-domain-settings-pdf-background-contracts.md)

## Paths
- `core/testing/src/main/kotlin/com/chalkmate/core/testing/api/`

## In scope / out of scope
- In: `FakeBoardPdfExporter` (configurable success, delay, failure, records exported `BoardId`)
- In: fixture boards and op logs containing `plain`, `ruled`, `grid` and `dots` pages plus `set_page_background` (and undo/redo) ops
- In: verify `FakeSessionSettingsRepository` handles `themeMode` and `defaultPageBackground`
- Out: module-specific tests (written in each builder task)

## Contracts touched
None

## Acceptance criteria
- [ ] No mocks introduced; fakes support deterministic error and cancellation testing
- [ ] Fixtures validate against `CanvasOpJson` and `UndoRedoHistory`
- [ ] `./gradlew :core:testing:check` passes

## Definition of done
CI green, reviewed by A0, docs updated by A10. Under ~400 changed lines.
