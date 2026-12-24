# S9-02: domain: `BoardTemplate`, `CreateBoardFromTemplateUseCase`, `DuplicateBoardUseCase`, `BoardThumbnailProvider`

## Goal
Add pure-Kotlin starter template definitions, atomic template creation use case, full board duplication use case (reusing `AssetId`s safely), and optional `BoardThumbnailProvider` port in `core:domain`.

## Assigned role
A0 Architect

## Paths
- `core/domain/`

## Acceptance criteria
- [ ] Zero Android/third-party imports in `core:domain`
- [ ] Unit tests cover every template, 80-code-point `"<title> copy"` truncation, empty/missing board guards, and ID remapping
- [ ] `:core:domain:check :architecture-tests:test` pass
