# S1-18: board: board screen UI with toolbar, palette and page bar

## Goal
Teachers see and use the board screen, accessibly, in light and dark themes, on tablets and phones.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [C3](../../specs/board-core.md#colours), [L1](../../specs/board-core.md#board-screen-featureboard), [L2](../../specs/board-core.md#board-screen-featureboard), [L3](../../specs/board-core.md#board-screen-featureboard), [L4](../../specs/board-core.md#board-screen-featureboard), [X1](../../specs/board-core.md#accessibility), [X2](../../specs/board-core.md#accessibility), [X3](../../specs/board-core.md#accessibility), [X4](../../specs/board-core.md#accessibility), [X5](../../specs/board-core.md#accessibility), [X7](../../specs/board-core.md#accessibility)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-05](S1-05-colour-tokens.md), [S1-15](S1-15-ink-drawing-surface.md), [S1-17](S1-17-board-viewmodel.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: Stateless composables inside feature:board (not core:ui until a second feature needs them): page area as a slot for the S1-15 surface (per ADR 0007), toolbar (pen, highlighter, eraser, palette, undo, redo, in that order), page bar
- In: Layout from the board area's constraints (BoxWithConstraints; no new adaptive library): toolbar as a start-edge column when wider than tall, else a bottom bar; page bar in a top bar on medium and expanded windows, below the page on compact width, and as an end-edge column with no top bar on compact height; the page fits the space left and is centred on the surround with a visible edge
- In: Palette inline when all five pen colours fit at 48 dp in the layout, else a current-colour button ('Colour: <name>') opening a focusable popup; decided per layout, never per tool
- In: Selection: Material 3 filled icon toggle style for the selected tool; ring with a surface-coloured gap of at least 2 dp around the selected swatch; swatch outline token; no AI colour
- In: Add page beside 'Page n of m' with the description 'Add page after page n'; tools and swatches as two selectable groups; focus order page bar, toolbar, page area; `ink.default` named 'Black' in light and 'White' in dark
- In: WindowInsets.safeDrawing padding on every bar; no fixed heights on bars that hold text
- In: Resolve stroke tokens to colours for the current theme and pass them to the surface
- In: Report fully drawn (ReportDrawnWhen) once the current page's strokes are drawn, for S1-21
- In: Semantics: content descriptions, selected and disabled states, colour names, 'Page n of m, k items'
- In: Strings in resources, sizes and colours from core:designsystem
- Out: Zoom and a zoom control, other tools, title, back button, status line, page chips (spec, Out of scope)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Screenshot tests light and dark in tablet landscape and compact portrait (open question 6). JVM screenshot tools cannot render Ink, so the page-area slot gets a stand-in that draws model strokes as Compose paths in the resolved colours
- [ ] One Compose accessibility check (touch targets, contrast, labels)
- [ ] Compose UI test: the selected tool and colour report Selected; undo and redo report Disabled when there is nothing to do; swatches are labelled with colour names; the page area's description is 'Page n of m, k items'
- [ ] Screenshot tests also cover compact-height landscape (light and dark) and one large font scale; the page edge, the swatch gap and the palette form are visible in them
- [ ] Compose UI test: the toolbar and page bar switch placement when the window changes shape, keeping tool, colours and page
- [ ] Selection is shown by more than colour (screenshot) using the S1-05 indicator token
- [ ] Unit test: the token-to-colour map passed to the surface differs between light and dark (theme switch re-colours strokes); real ink is checked in S1-22

## Definition of done
CI green, reviewed by A0, A7, A1 (visuals), docs updated by A10. Under ~400 changed lines; split the PR if larger.
