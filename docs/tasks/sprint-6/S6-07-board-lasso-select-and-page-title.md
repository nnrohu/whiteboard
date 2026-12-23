# S6-07: board: lasso tool, selection bar, page-title dialog and Present button

## Goal
Add the Lasso tool (select, move, duplicate, delete), editable page-title dialog in the `"Pages"` sheet and `"Present"` button in the board page bar.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [LS2](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS3](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [LS4](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PT2](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), [X1](../../specs/present-and-canvas-editing.md#accessibility-x1)

## Depends on
[S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-05](S6-05-model-page-title-and-lasso-ops.md), [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md)

## Paths
- `feature/board/src/main/`, `feature/board/src/test/`, `feature/board/README.md`

## In scope / out of scope
- In: `Lasso` option in toolbar selectable group, contextual floating selection bar (`Duplicate`, `Delete`, `Clear selection`, live selection count announcement)
- In: `"Edit title"` button (48 dp) per row in `"Pages"` sheet opening single-line dialog (`Save`, `Clear`, `Cancel`, 80-char counter/validation) calling `SetPageTitleUseCase`
- In: `"Present"` icon button in page bar (defaulted callback `onPresentClick: () -> Unit = {}` for decoupled wiring in `S6-10`)
- In: ViewModel unit tests, light/dark Roborazzi screenshots and Compose a11y checks
- Out: `feature:present` screen (`S6-08`) and `app` navigation wiring (`S6-10`)

## Contracts touched
Uses `SetPageTitleUseCase`, `MoveElementsUseCase`, `DuplicateElementsUseCase` and `DeleteElementsUseCase`.

## Acceptance criteria
- [ ] Move, duplicate and delete commit as single undoable groups; Undo/Redo restores exact state and stacking order
- [ ] Editing or clearing a page title persists immediately and skips no-op writes
- [ ] Screenshot baselines (light + dark) and a11y checks pass
- [ ] `./gradlew :feature:board:check` passes

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Split into 2 PRs (lasso vs page-title/present button) if over ~400 lines.
