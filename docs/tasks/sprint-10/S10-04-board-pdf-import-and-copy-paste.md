# S10-04: board: `Import PDF` in Pages sheet, `Copy` in lasso bar, `Paste` action

## Goal
Wire optional `ImportPdfPagesUseCase`, `ElementClipboard`, and `PasteElementsUseCase` into `feature:board`: add `"Import PDF"` inside the Pages sheet header, `"Copy"` inside `LassoSelectionBar`, and `"Paste"` when clipboard is non-empty, with polite announcements and light/dark screenshots.

## Assigned role
A5 Feature builder / A1 Design system

## Paths
- `feature/board/`

## Acceptance criteria
- [ ] All new controls `>= 48 x 48 dp` on compact phone and tablet
- [ ] Unit, Compose a11y, and Roborazzi screenshot checks pass
- [ ] `:feature:board:check :feature:board:verifyRoborazziDebug :architecture-tests:test :app:lintDebug` pass
