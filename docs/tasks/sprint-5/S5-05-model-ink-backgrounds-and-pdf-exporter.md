# S5-05: model, ink: `SetPageBackground`, pattern drawing, cache key and `InkPdfExporter`

## Goal
Support `set_page_background` in `core:model`, draw `plain`/`ruled`/`grid`/`dots` consistently in `core:ink` (folding background into all page image caches), and export multi-page light-paper PDFs with `android.graphics.pdf.PdfDocument`.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [BG1](../../specs/classroom-essentials.md#page-backgrounds), [BG2](../../specs/classroom-essentials.md#page-backgrounds), [BG3](../../specs/classroom-essentials.md#page-backgrounds), [BG4](../../specs/classroom-essentials.md#page-backgrounds), [PDF1](../../specs/classroom-essentials.md#offline-notes-pdf-export), [PDF3](../../specs/classroom-essentials.md#offline-notes-pdf-export)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-01](S5-01-page-background-op-adr-0011.md), [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md)

## Paths
- `core/model/src/main/`, `core/model/src/test/`
- `core/ink/src/main/`, `core/ink/src/test/`, `core/ink/src/androidTest/`

## In scope / out of scope
- Split into 3 focused PRs (~400 lines each):
  1. **`core:model`:** `CanvasOp.SetPageBackground` (`schemaVersion = "1.3"`), `CanvasOpJson`, `BoardReducer`, `InverseSpec` and `UndoRedoHistory` (keep `FastStrokeOpDecoder` strictly on canonical `1.0` stroke ops)
  2. **`core:ink` backgrounds & cache invalidation:** shared `PageBackground` renderer in page units (`1600 x 900`, Q8 spacing), optional `pageBackground: PageBackground = PageBackground.PLAIN` on `InkDrawingSurface`, `patternLineColor` / `patternDotColor` on `InkSurfacePalette`, and fold `PageBackground` into `DryPageImageKey`, `computeDryPageFingerprint`, `DryPageCacheKey` and zoomed layer keys
  3. **`core:ink` `InkPdfExporter`:** public API in `com.chalkmate.core.ink.api` rendering every `Page` of a `Board` to `android.graphics.pdf.PdfDocument` (A4 landscape `842 x 595 pt`, `24 pt` margin, light-paper palette per Q5), reusing `CanvasStrokeRenderer`, `InkStrokeMapper` and the shared `PageBackground` renderer
- Out: `FileProvider` and `BoardPdfExporter` Hilt binding (`S5-10`), `feature:board` UI (`S5-07`)

## Contracts touched
Implements `canvas-ops` `1.3` from `S5-01` (no schema edit here)

## Acceptance criteria
- [ ] `core:model` tests cover JSON round-trip, `schemaVersion = "1.3"` validation, reducer replay and undo/redo for `SetPageBackground`
- [ ] `core:ink` unit tests verify `DryPageImageKey`, `computeDryPageFingerprint` and `DryPageCacheKey` miss when `PageBackground` changes
- [ ] `core:ink` instrumented tests on `SM-M526B` verify rendered `plain`/`ruled`/`grid`/`dots` pixels at 100% and zoomed in, plus PDF generation producing a non-empty valid PDF with expected page count (light paper even if caller passes dark UI)
- [ ] No new library added; zero `INTERNET` permission

## Definition of done
CI green, `:core:ink:connectedDebugAndroidTest` green on `SM-M526B`, reviewed by A0 and A7, docs updated by A10. Split into small PRs under ~400 changed lines.
