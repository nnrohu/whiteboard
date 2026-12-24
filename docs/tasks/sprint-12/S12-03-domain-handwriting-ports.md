# S12-03: domain: handwriting recognition ports and `RecognizeStrokesToTextUseCase`

## Goal
Define pure-Kotlin `HandwritingLanguage` (`en`, `hi`), `ModelState`, `StrokeRecognizer`, `HandwritingModelManager`, `RecognizeStrokesResult`, `RecognizeStrokesToTextUseCase` (replaces `>= 1` pure-stroke selection with one `Element.Text` under a single ADR 0008 `groupId`, bounds padded & clamped to `1600×900`, `TextFont.HAND`, color inherited, `CancellationException`-safe), and `SessionSettings.handwritingLanguage`.

## Assigned role
A0 Architect

## Paths
- `core/domain/`

## Acceptance criteria
- [ ] Pure Kotlin (`ARCH-002` passes); zero Android/ML Kit imports
- [ ] Unit tests verify `en`/`hi`, pure-stroke validation, missing-model result, blank result, atomic ADR 0008 group & single-step undo
- [ ] `:core:domain:check :architecture-tests:test` pass
