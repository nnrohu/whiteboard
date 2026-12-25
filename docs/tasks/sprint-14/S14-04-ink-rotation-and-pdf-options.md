# S14-04: `core:ink`: rotated rendering and PDF export options

## Goal
Render `element.rotation` around each element's bounds centre identically across Board, Present, PDF, and PNG exports in `core:ink`, and add `InkPdfExporter.export(board, options)` supporting `CURRENT_PAGE`/`ALL_PAGES`, board title header, and page number footer using theme tokens.

## Assigned role
A2 Canvas & ink

## Paths
- `core/ink/`

## Acceptance criteria
- [ ] Rotation applies identically to strokes and non-stroke elements across live/dry, Present, PDF, and PNG rendering
- [ ] `InkPdfExporter.export(board, options)` respects scope, header, and footer toggles without clipping ink
- [ ] Unit tests cover rotation transforms and PDF option filtering/layout
