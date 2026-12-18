# Board core

- Status: Approved by the product owner, 2026-12-18
- Owner: product owner (drafted by A0)
- Sprint: 1 (weeks 1-2)
- CanvasOp contract: no schema change. Uses `canvas-ops` 1.0
  ([ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md)), plus one new rule for reading the op
  log that needs an ADR (see [Before builders start](#before-builders-start), item 4).

## User goal

A teacher opens Chalkmate on a tablet or phone and writes on it like a classroom whiteboard: draws
and writes with a stylus or a finger, erases mistakes, undoes and redoes, and adds pages as the
lesson goes on. Work is saved as they go, with no save button and no network: a crash or a closed
app never loses a finished stroke.

This is the foundation every later feature builds on: the AI, Present and Share all read and change
the same board through the same ops.

## Screens

The design canvas has no artboards for these screens yet (open question 1). Until it does, the
screens use Material 3 components and placeholder design tokens, and the layout below is the
reference.

### Board screen (`feature:board`)

- **Page area:** the current page, a 1600 x 900 page-unit surface (16:9), scaled to fit the window
  and centred. The rest of the window is the surface colour.
- **Toolbar:** pen, highlighter, eraser; a colour palette; undo; redo.
- **Page bar:** "Page 2 of 5", previous page, next page, add page.

On first launch the app opens straight into a new, empty board with one page. A list of boards
(`feature:home`) comes later (out of scope).

## Acceptance criteria

Every criterion is checked by an automated test unless it says "manual". "Op" means a `CanvasOp`
that validates against `contracts/canvas-ops.schema.json`. "Killing the app" means ending the
process (for example `am force-stop`) and launching it again; recreating the activity is not enough.
Criteria marked **(stretch)** may move to sprint 2 without failing the sprint.

### Drawing

- [ ] A stylus draws a pressure-sensitive stroke. Wet ink follows the pen while drawing, and the
      finished (dry) stroke replaces it with no visible flicker or jump (manual, on a stylus device).
- [ ] A finger also draws, with the same tools.
- [ ] Only one pointer draws at a time. Other pointers that touch down during a stroke draw nothing
      and produce no op (instrumented test with two injected pointers). A2 confirms in its first task
      that the Ink API allows this; if it does not, this comes back to the product owner.
- [ ] Each finished stroke produces one `add_element` op (one per part when split, below) with an
      element of kind `stroke`, the
      current `pageId`, points in page units, and the author described under "Teacher id".
- [ ] The pen and highlighter map to brush families `pen` and `highlighter`, each with one fixed
      nominal size in page units (open question 7). The pen's width follows pressure.
- [ ] Strokes start only on the page. The parts of a stroke that leave the page are not shown.
- [ ] A stroke with more than 10,000 points (the schema limit) is saved as consecutive `stroke`
      elements of at most 10,000 points each, with the same brush, each part's times starting at 0,
      and neighbouring parts sharing their boundary point so no gap shows. Each part is its own
      element: one `add_element` per part, erased and undone separately until open question 9 is
      decided (unit test with a 25,000-point stroke).
- [ ] A gesture the system cancels with `ACTION_CANCEL` (every Android version) produces no stroke
      and no op.
- [ ] On Android 13 (API 33) and higher, a pointer that goes up with `ACTION_POINTER_UP` and
      `FLAG_CANCELED` produces no stroke and no op. If that pointer was the one drawing, its wet ink
      is removed and nothing draws until every pointer is lifted. If the stylus touched down first
      and is drawing, its stroke is kept (instrumented tests with injected `MotionEvent`s, one per
      pointer order).

### Teacher id

- [ ] On first launch the app creates one local teacher id (`u_` plus a ULID), stored on the
      device and not tied to any account. Every teacher op uses it as `author.userId`, and it stays
      the same after the app is killed and reopened.

### Colours

- [ ] The pen palette offers a small fixed set of colours (open question 7), stored as design tokens
      (for example `ink.primary`), never raw colour values. At full opacity each pen colour has at
      least 3:1 contrast against the page in light and dark themes (WCAG 2.2 1.4.11).
- [ ] The highlighter has its own colours (tokens such as `highlight.yellow`). In both themes every
      pen colour, under every highlighter colour, keeps at least 3:1 contrast against the highlighter
      over the page (unit test on the token values, composited as the renderer draws them, light and
      dark).
- [ ] Switching between light and dark theme re-colours existing strokes through their tokens.

### Erasing

- [ ] With the eraser, touching or dragging across a stroke removes the whole stroke: one
      `remove_element` op per removed stroke. Strokes on other pages are never removed.

### Undo and redo

- [ ] One undo reverts one op. Erasing three strokes in one drag therefore takes three undos
      (gesture-level undo is open question 9).
- [ ] Undo and redo ops have the same teacher author as the ops they revert.
- [ ] Undo and redo follow two stacks of teacher ops:
      - a new teacher op (no `revertsOpId`) goes on the undo stack and clears the redo stack;
      - **undo** takes the top op from the undo stack, appends its inverse with `revertsOpId` set to
        that op's `opId`, and puts the new op on the redo stack;
      - **redo** takes the top op from the redo stack (an undo op), appends its inverse with
        `revertsOpId` set to that undo op's `opId`, and puts the new op on the undo stack.
- [ ] The inverses are: `add_element` -> `remove_element` of the same element;
      `remove_element` -> `add_element` of the full removed element, with the same id;
      `create_page` -> `remove_page` of the same page; `remove_page` -> `create_page` of the same
      page id with its earlier index and background.
- [ ] The undo and redo history is rebuilt from the op log alone by replaying the stack rules: an op
      whose `revertsOpId` matches the top of the undo stack is an undo, one that matches the top of
      the redo stack is a redo. Any other `revertsOpId` is rejected when written. Test: draw A,
      draw B, undo, undo, redo, kill the app, reopen: B can still be redone and A undone.
- [ ] After undo or redo the board looks exactly as before that op, including stacking order: an
      element added back by undo or redo returns to the position of its first `add_element`, not on
      top, and a page added back returns to its earlier index (replay test: pen stroke A, highlighter
      B over it, erase A, undo: A is under B again).
- [ ] If the op being undone or redone is on another page, the board first shows that page, then
      applies the change. Undoing "add page" shows the page just before it. Redoing "add page"
      applies it and then shows the new page, as "Add page" does.
- [ ] `remove_page` exists only as the inverse of "add page", with no button of its own. Because undo
      is linear, the page is always empty when this happens.
- [ ] The first page of a new board (author `system`, reason `template`) cannot be undone.
- [ ] Undo and redo buttons are disabled when there is nothing to undo or redo.

### Pages

- [ ] A new board starts with one empty page with a plain background.
- [ ] "Add page" inserts a new page after the current one and shows it: one `create_page` op.
- [ ] Previous and next move between pages, and the page bar shows "Page n of m". Previous is
      disabled on the first page and next on the last.
- [ ] Switching pages is not an op and is not undoable.

### Saving and offline

- [ ] A finished stroke's `add_element` op is appended to the op log as soon as the Ink API hands the
      stroke over. Once that append has committed, killing the app does not lose the stroke.
- [ ] Killing the app and reopening it shows the same board, on the page last shown, with the same
      tool and colour selected.
- [ ] Rotating the device, resizing the window or switching between light and dark theme keeps the
      board, the page, the selected tool and colour, and the undo history.
- [ ] Sprint 1 adds no network code: the merged app manifest has no `INTERNET` permission, and the
      module graph check keeps `feature:board` away from `core:network`.
- [ ] Replaying a board's op log from the start always produces the same board (unit test on the
      scene graph, with fixture boards in `core:testing`).
- [ ] Every op type the app writes (the first page, stroke, erase, undo, redo, add page and the
      inverse `remove_page`) is built and serialised by the domain code and validated against the
      schema in `:contracts:test`, which may use `core:testing` like every module's tests.

### Accessibility

- [ ] Every toolbar and page-bar control has a content description and a touch target of at least
      48 x 48 dp, and tells TalkBack whether it is selected or disabled. Colour swatches are
      announced by colour name.
- [ ] The selected tool and colour are shown by more than colour alone (for example a ring or a
      check mark), and the indicator has at least 3:1 contrast against what is next to it.
- [ ] The page area announces "Page n of m, k items".
- [ ] Enabled text has at least 4.5:1 contrast (WCAG 2.2 1.4.3). Enabled icons and the other visual
      information needed to identify a control have at least 3:1 (1.4.11). Disabled controls are
      exempt.
- [ ] Screenshot tests of the board screen in light and dark (and compact portrait, if open
      question 6 is approved), and one Compose accessibility check (AGENTS.md, "Tests").
- [ ] TalkBack walkthrough of the board screen: a sensible focus order, and the page area does not
      trap focus (manual, recorded).

### Performance

- [ ] A `benchmarks` module with a Macrobenchmark that draws strokes on a page and reports frame
      timing.
- [ ] **(stretch)** A Macrobenchmark of opening a board: from cold start until every stroke on the
      current page is drawn (time to full display), with a fixture of 1,000 strokes of about 150
      points each.
- [ ] The drawing tests pass on an emulator at our minimum SDK: 24, unless an ADR raises it under
      open question 8.

Proposed targets, to agree once the reference devices are known (they do not decide whether
sprint 1 is done): while drawing, 95% of frames within the display's frame time (16.7 ms at
60 Hz); the 1,000-stroke board fully drawn in under 1 second on the reference tablet.

## Before builders start

The plan's "contract first" step (plan, section 5): these must merge before the A2 and A6 tasks that
need them.

1. **Board screen to Ink route (A0).** Only `core:ink` may import the Ink API, and today
   `feature:board` may not depend on `core:ink`. A0 decides the route and merges it, with an ADR if a
   dependency rule changes. Options: `app` passes the `core:ink` drawing surface into the board
   screen, or `feature:board` is allowed to depend on `core:ink`.
2. **Domain interfaces (A0).** The `core:domain` interfaces for the board, the op log, the teacher id
   and the session settings (last page shown, selected tool and colour), with fakes in
   `core:testing` (A7). A6 chooses where the teacher id and session settings are stored.
3. **Placeholder colour tokens (A1).** The `ink.*` and `highlight.*` tokens with light and dark
   values in `core:designsystem`, which A1 owns. The board screen resolves tokens to colours and
   passes them to the drawing surface.
4. **Op log rules (A0, A10).** An ADR records two rules every reader of the op log (app, backend,
   sync, Present) must follow: redo appends the inverse of an undo op; and an `add_element` or
   `create_page` that reuses an earlier id restores that element's stacking position or that page's
   index. The schema's `revertsOpId` description and the glossary row for undo and redo are updated
   to match. No schema structure changes.
5. **Dependency proposals (A0 and A9 approve).** Jetpack Ink, Room, the screenshot test library,
   Macrobenchmark and, if A6 uses it for item 2, DataStore, each through a "Dependency proposal"
   (AGENTS.md).
6. **Benchmarks module (A0, A7).** The `benchmarks` module in `settings.gradle.kts` and the module
   graph check.

## Out of scope

- Text, shapes, equations and images, and their tools (the schema already supports them).
- Selecting, moving or resizing elements (lasso).
- Partial erasing (cutting through a stroke) and erasing by area.
- Zoom and pan (open question 3).
- Page backgrounds other than plain, reordering pages, and deleting pages (open question 4).
- More than one board, the board list (`feature:home`), and renaming boards.
- Handwriting recognition, the AI assistant and "added by AI" marking.
- Present mode, sharing and export, sync, backup and accounts.
- Stylus buttons, hover and tilt.
- Guaranteed survival of a sudden power loss (a crash or a killed app is covered).

## Open questions

Each has a proposal. The product owner approved all proposals with the spec. Question 2 still needs the device models.

1. **Design.** There is no design canvas for the board screen, and the A1 design tokens are not done.
   Proposal: build with Material 3 and placeholder tokens; A1 replaces the values later without
   changing feature code, and the screenshot baselines are refreshed then.
2. **Reference devices.** The Day-1 checklist asks for a low-cost tablet, a budget phone and a
   stylus tablet. Which models? The performance targets and the manual checks need them.
3. **Zoom and pan.** Proposal: out of sprint 1. The page fits the window.
4. **Deleting pages.** Proposal: out of sprint 1. Undoing a page delete must restore everything on
   the page, which needs its own design.
5. **Palm touches before Android 13.** On Android 12 and lower the system does not mark a palm that
   lands while the pen or another finger is already down, so apps cannot tell it from a finger
   ([Android docs](https://developer.android.com/develop/adaptive-apps/cookbook/stylus-palm-rejection)).
   With "only one pointer draws", such a palm draws nothing, but a palm that lands first still does.
   Proposal: add a "draw with stylus only" setting in a later sprint.
6. **Phones in portrait.** A 16:9 page fitted to a portrait phone is small (about 360 x 200 dp).
   Proposal: allow portrait with the page fitted to the width, and add a compact-portrait screenshot
   test. Writing is meant for landscape or tablets until zoom arrives.
7. **Colours and sizes.** Proposal: 6 pen colours (black or white by theme, blue, red, green,
   orange) and 3 highlighter colours (yellow, green, pink). Pen 4 and highlighter 24 page units.
   Eraser hit tolerance about 12 dp on screen. All tuned on the reference devices.
8. **Minimum SDK for Jetpack Ink.** The Ink 1.0.0 libraries declare minimum SDK 23, but the official
   Ink agent skill says the Ink API requires 26. Our app's minimum is 24. Proposal: keep 24 and run
   the drawing tests on an API 24 emulator; if Ink misbehaves there, raise the minimum SDK with an
   ADR.
9. **Gesture-level undo.** Teachers will expect one undo to bring back everything one eraser drag
   removed. That needs a way to group ops, such as an optional group id in `canvas-ops` 1.1 (minor
   version, with an ADR). Proposal: sprint 2.
10. **Teacher id and accounts.** When accounts arrive, the local teacher id in existing ops must map
    to the account without rewriting ops. Proposal: A9 reviews the local id now, and the account
    spec decides the mapping.

## References

- [Add inking to your app with the Ink API](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/about-ink-api)
- [Ink API setup](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-setup)
- [Ink app builder skill](https://github.com/android/skills/tree/main/jetpack-compose/ink/ink-app-builder) (wet and dry ink hand-over, minimum SDK)
- [Stylus palm rejection](https://developer.android.com/develop/adaptive-apps/cookbook/stylus-palm-rejection)
- [WCAG 2.2](https://www.w3.org/TR/WCAG22/): 1.4.3 Contrast (Minimum), 1.4.11 Non-text Contrast
- [ADR 0002: Canvas operations are the single write path](../adr/0002-canvas-ops-as-single-write-path.md)
- [Glossary](../glossary.md)
