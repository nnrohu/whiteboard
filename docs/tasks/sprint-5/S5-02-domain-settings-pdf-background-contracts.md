# S5-02: domain: `ThemeMode`, default background, `BoardPdfExporter` and use cases

## Goal
Add pure-Kotlin domain contracts for theme mode, default new-page background, changing a page's background and offline PDF export.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG3](../../specs/classroom-essentials.md#page-backgrounds), [BG5](../../specs/classroom-essentials.md#page-backgrounds), [PDF2](../../specs/classroom-essentials.md#offline-notes-pdf-export), [ST1](../../specs/classroom-essentials.md#settings)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-01](S5-01-page-background-op-adr-0011.md)

## Paths
- `core/domain/src/main/kotlin/com/chalkmate/core/domain/api/`
- `core/domain/src/test/`

## In scope / out of scope
- In: `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`), extend `SessionSettings` with `themeMode` (default `SYSTEM`) and `defaultPageBackground` (default `PLAIN`) plus `withThemeMode` / `withDefaultPageBackground`
- In: `ExportedPdf` (`fileName`, `pageCount`, `sizeBytes`, `shareHandle`) and `BoardPdfExporter` interface (pure Kotlin, no `android.net.Uri`)
- In: `SetPageBackgroundUseCase` (if Q1 = a), `ExportBoardPdfUseCase` and small Settings helper use cases
- In: `CreateBoard` / `AddPage` default background reads from `SessionSettings.defaultPageBackground` when no explicit background is passed
- Out: DataStore (`S5-06`), `PdfDocument` (`S5-05`), `FileProvider` (`S5-10`)

## Contracts touched
None (pure-Kotlin domain API)

## Acceptance criteria
- [ ] `core:domain` remains pure Kotlin (`:architecture-tests:test` green)
- [ ] Unit tests cover `SessionSettings` defaults/transitions, `SetPageBackgroundUseCase` (no-op when unchanged, rejects corrupt board) and `ExportBoardPdfUseCase`
- [ ] Existing callers keep compiling without forced changes to unrelated modules

## Definition of done
CI green, reviewed by A7, docs updated by A10. Under ~400 changed lines.
