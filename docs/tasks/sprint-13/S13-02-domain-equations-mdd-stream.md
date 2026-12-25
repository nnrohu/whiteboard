# S13-02: model & domain: `EquationFormatter`, equation use cases, `Checking` state, exception hardening, and PDF stream port

## Goal
Add pure-Kotlin `EquationFormatter` in `core:model` (shared cleanly by `core:ink` and `feature:board`), add `AddEquationUseCase` & `UpdateEquationUseCase` in `core:domain` (reusing existing `Element.Equation` + `TextStyle`), add `HandwritingModelState.Checking`, broaden `RecognizeStrokesToTextUseCase.convertWhenReady` catch to `Exception` (rethrowing `CancellationException`), and add `PdfPageStreamImporter` + streaming `ImportPdfPagesUseCase` support without breaking existing callers.

## Assigned role
A0 Architect

## Paths
- `core/model/`, `core/domain/`, `core/testing/` (update `FakeHandwritingModelManager` / add `FakePdfPageStreamImporter` if needed)

## Acceptance criteria
- [ ] Pure Kotlin (`core:model` and `core:domain` architecture checks pass); zero `canvas-ops` contract bump
- [ ] Unit tests cover `EquationFormatter` (fractions, roots, super/subscripts, Greek, operators, raw-LaTeX fallback), equation add/update bounds & length validation, checked exception fallback on `isModelDownloaded`, and streaming PDF page commit/rollback on failure
- [ ] `./gradlew :core:model:check :core:domain:check :core:testing:check :architecture-tests:test` pass
