# S14-05: `app`: `AppBoardPdfExporter` options wiring

## Goal
Implement `BoardPdfOptionsExporter` on `AppBoardPdfExporter` (keeping legacy `BoardPdfExporter.export(board)` delegating with default options) and bind it in `AppModule`.

## Assigned role
A6 Data / A9 Security

## Paths
- `app/`

## Acceptance criteria
- [ ] `AppBoardPdfExporter` implements both `BoardPdfOptionsExporter` and `BoardPdfExporter`
- [ ] `AppModule` binds both cleanly; unit tests cover options delegation
