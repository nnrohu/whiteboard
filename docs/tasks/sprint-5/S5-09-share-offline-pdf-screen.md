# S5-09: share: offline Notes PDF export screen

## Goal
Build the offline Notes PDF export screen (`feature:share`) showing board metadata, progress, retryable errors and handing off to Android's share sheet via callback.

## Assigned role
A5 Feature builder (`feature:share`)

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [PDF2](../../specs/classroom-essentials.md#offline-notes-pdf-export), [PDF3](../../specs/classroom-essentials.md#offline-notes-pdf-export), [X1](../../specs/classroom-essentials.md#accessibility)
- Design: [docs/design/screens/share-phone-light.png](../../design/screens/share-phone-light.png) (reference only; Sprint 5 ships Notes PDF only, no AI outputs)

## Depends on
[S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md)

## Paths
- `feature/share/src/main/`, `feature/share/src/test/`

## In scope / out of scope
- In: `ShareRoute`, `ShareScreen` (stateless), `ShareViewModel` (`StateFlow<ShareUiState>`): loads board summary (title/fallback, page count, paper summary `"A4 landscape · light paper"`), `"Export & share PDF"` button calling `ExportBoardPdfUseCase`, loading/progress state, retryable error state (including corrupt op log and I/O failure), Back button, `onSharePdf: (ExportedPdf) -> Unit` event
- Out: `PdfDocument` (`S5-05`), `FileProvider` authority or `Intent.ACTION_SEND` (`S5-10`), AI quiz/homework/parent summary, page-range picker

## Contracts touched
None

## Acceptance criteria
- [ ] ViewModel tests cover ready -> exporting -> share event emitted, retry after error, corrupt board error and cancellation
- [ ] Screenshot tests (light + dark) for ready, exporting and error states, plus Compose accessibility check
- [ ] Zero imports from `core:ink`, `core:data`, `FileProvider` or other `feature:*` modules

## Definition of done
CI green, reviewed by A0, A1 and A7, docs updated by A10. Under ~400 changed lines.
