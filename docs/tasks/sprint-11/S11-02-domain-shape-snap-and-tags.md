# S11-02: domain: `InkShapeRecognizer`, `SnapSelectionToShapeUseCase`, `boardTags`, `SetBoardTagsUseCase`, `FilterBoardsByTag`

## Goal
Add pure-Kotlin geometric shape snapping (`LINE`, `ARROW`, `RECTANGLE`, `ELLIPSE`, `TRIANGLE` + atomic `remove_element`/`add_element` group op) and validated board-tag management (`SessionSettings.boardTags`, `withoutBoard` pruning, max 5 tags/board, max 24 chars, case-insensitive dedupe).

## Assigned role
A0 Architect

## Paths
- `core/domain/`

## Acceptance criteria
- [ ] Unit tests cover canonical shapes, ambiguous scribbles, atomic group undo, tag validation, pruning, and filtering
- [ ] `:core:domain:check :architecture-tests:test` pass
