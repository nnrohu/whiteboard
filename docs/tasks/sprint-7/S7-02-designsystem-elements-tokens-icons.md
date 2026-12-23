# S7-02: designsystem: shape/text/image/reorder icons and resize-handle tokens

## Goal
Add light/dark tokens for resize handles and missing-image placeholders plus shared icons for shapes, text, image insert and page reorder.

## Assigned role
A1 Design system

## Paths
- `core/designsystem/src/main/`, `core/designsystem/src/test/`, `core/designsystem/README.md`

## Acceptance criteria
- [ ] Tokens added in light + dark with >= 3:1 non-text contrast tests passing
- [ ] Shared icons (`Shapes`, `ShapeLine`, `ShapeArrow`, `ShapeRectangle`, `ShapeEllipse`, `ShapeTriangle`, `TextTool`, `InsertImage`, `MoveUp`, `MoveDown`, `Edit`) added with zero hard-coded tints/sizes
- [ ] `:core:designsystem:check :architecture-tests:test` passes
