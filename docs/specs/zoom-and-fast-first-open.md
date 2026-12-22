# Zoom and fast first open

- Status: Approved by the product owner, 2026-12-22, with every open-question proposal (see
  [Open questions](#open-questions))
- Owner: product owner (drafted by A0)
- Sprint: 4 (weeks 7-8)
- Builds on: [Board core](board-core.md), [Board essentials v2](board-essentials-v2.md) and
  [Boards and fast open](boards-and-fast-open.md). Everything there still holds unless this spec
  changes it.
- CanvasOp contract: no change. Zoom and pan are view state: they write no ops and change no saved
  board data. [ADR 0010](../adr/0010-viewport-is-view-state.md) records that (see
  [Before builders start](#before-builders-start), item 1).

## User goal

A teacher wants to:

1. **Write small and see detail:** zoom into part of a page to write a fraction, label a diagram or
   fix a word, then go back to the whole page. On a phone in portrait, the page is about
   360 x 200 dp, too small to write on (board-core open questions 3 and 6).
2. **Open any board within a second:** Sprint 3 met the 1 s target for every case except the first
   open of a large board with no saved page image: 1,197 ms on the reference phone
   ([Sprint 3 closeout](../tasks/sprint-3/README.md#sprint-3-closeout-status)). That's the case after
   a reinstall, a cleared cache or a board delete.
3. **Trust what Sprint 3 shipped:** the [carried-over items](../tasks/sprint-3/README.md#carried-over-to-sprint-4)
   close: device runs on every test device, the TalkBack walkthrough, a flaky test and small code fixes.

## Screens

The design export in [docs/design/](../design/README.md) is a reference only and has no zoom control.
Screens use Material 3 components and `core:designsystem` tokens, with strings in resources.

### Board screen (`feature:board`)

- **Zoom control:** three buttons, "Zoom out", "Fit page" and "Zoom in", outside the page (board-core
  open question 3). "Fit page" shows the zoom level as text ("100%", "250%"). They sit in the page bar
  after the page buttons on compact widths, and at the bottom of the toolbar rail on wider ones (open
  question 5).
- **Move buttons:** while the page is zoomed in, four "Move page" buttons (up, down, left, right)
  appear at the edges of the page area, outside the page content's touch path where possible (open
  question 3).
- **The page:** at 100% it fits the window, as today. Zoomed in, it fills the page area and can be
  moved within the page's edges; no empty space shows past an edge.
- Nothing changes on the home screen except its layout rule (see
  [Sprint 3 carry-overs](#sprint-3-carry-overs)).

## Acceptance criteria

### Zoom and pan

- [ ] **Range:** from 100% (the page fits the window, as today) to 400% (open question 1). Zooming
      never goes below 100%.
- [ ] **Pinch:** two fingers zoom around the point between them and move the page as they move.
      Zoom follows the fingers within one frame on the reference phone (see [Performance](#performance)).
- [ ] **Drawing and gestures (open question 2):**
      - one finger draws, as today, unless stylus-only is on; with stylus-only on, one finger moves
        the page;
      - a stylus always draws; while the stylus is down, fingers do nothing (palm);
      - if a second finger lands while one finger is drawing, that stroke is dropped: it is not saved
        and not on the undo stack, and the gesture becomes zoom and pan.
- [ ] **Buttons:** "Zoom in" and "Zoom out" step through 100, 150, 200, 300 and 400%, zooming around
      the centre of what's on screen. "Fit page" returns to 100%. A button that can't act is disabled
      ("Zoom out" and "Fit page" at 100%, "Zoom in" at 400%).
- [ ] **Move buttons:** each moves the page by half the visible area in its direction, and is disabled
      at that edge of the page.
- [ ] **Keyboard and mouse (open question 9):** `Ctrl` + `=` zooms in, `Ctrl` + `-` zooms out and
      `Ctrl` + `0` fits the page; `Ctrl` + mouse wheel zooms around the pointer; the mouse wheel moves the
      page up and down, and `Shift` + wheel left and right.
- [ ] **Where strokes land:** a stroke drawn at any zoom is saved at the page position under the pen,
      and erasing hits what is under the eraser. The eraser keeps its on-screen size (about 12 dp), so
      zoomed-in erasing is finer (open question 8). Pen and highlighter sizes stay in page units, so
      they look bigger when zoomed in.
- [ ] **Sharp ink:** during a pinch the page may look soft. Within 300 ms after the fingers lift, the
      visible part of the page is drawn sharp at the new zoom (open question 6).
- [ ] **What is kept (open question 4):**
      - the zoom level and position survive rotation, resize, theme change and process death;
      - switching pages keeps the zoom level and moves to the top-left of the new page;
      - opening a board, from home or at app start, shows it at 100%;
      - zoom and pan write no ops, never go on the undo stack and are never saved in Room or the
        session settings.
- [ ] **Opening stays fast:** a board always opens at 100%, so the saved page image (Sprint 3, `F5`)
      is still used. Saved page images are only ever of the whole page at 100%.

### Fast first open

Measured as in Sprint 3: `timeToFullDisplayMs` from `StartupBenchmark`, median of 10 cold starts, on
the reference phone (SM-M526B), app compiled with its Baseline Profile.

- [ ] **Target:** first open of the 1,000-stroke board with no saved page image
      (`coldStartupSeededBoardNoPageCache`) under 1,000 ms (Sprint 3: 1,197 ms).
- [ ] **No regressions:** the other three Sprint 3 cases stay under 1,000 ms (reopen, empty board,
      home with 50 boards).
- [ ] **How (open question 7):** when a board opens, the shown page's ops are decoded and drawn first,
      using the page id column from Sprint 3, and the app reports fully drawn when that page is on
      screen. The rest of the log loads afterwards. Saving the page image (PNG encode) happens after
      fully drawn.
- [ ] Page input, undo, redo and page changes still wait for the whole log, as in Sprint 3 (`F8`).
      Time to interactive is reported for the seeded board (Sprint 3: 1,946 ms), not judged.
- [ ] A miss is reported with a fresh trace, as in Sprints 2 and 3.

### Performance

- [ ] **Zoom and pan frames:** a new Macrobenchmark pinches in, pans and pinches out on the
      1,000-stroke page with `FrameTimingMetric`. On the reference phone, `frameOverrunMs` P90 is 0 or
      less (no dropped frames for 9 in 10 frames). The P50, P90 and P99 of `frameDurationCpuMs` are
      reported.
- [ ] Drawing while zoomed in shows wet ink under the pen tip, as at 100%.
- [ ] The Baseline Profile generator also covers pinch zoom, pan and the zoom buttons.

### Saving and offline

- [ ] Nothing in this spec needs the network. Zoom and pan state is not saved data, so a kill loses
      at most the zoom level, never a stroke.

### Accessibility

- [ ] **Single-pointer alternatives:** everything pinch does is possible with the zoom buttons, and
      everything a drag does is possible with the move buttons (WCAG 2.2 2.5.1 and 2.5.7).
- [ ] The zoom and move buttons have content descriptions ("Zoom in", "Zoom out", "Fit page", "Move
      page up" and so on) and 48 x 48 dp targets. "Fit page" has the state description "Zoom 250%".
      TalkBack announces the new zoom level after each change.
- [ ] TalkBack's scroll actions on the page move it when zoomed in.
- [ ] Text meets 4.5:1 and icons meet 3:1 in both themes.
- [ ] **Tests:** screenshot tests of the board at 100% and zoomed in (light and dark; compact portrait,
      compact-height landscape and tablet landscape), and a Compose accessibility check.
- [ ] A TalkBack walkthrough of zoom in, move, zoom out and fit page (manual, recorded), in the same
      session as the Sprint 3 walkthrough below.

### Sprint 3 carry-overs

From the [Sprint 3 carry-over table](../tasks/sprint-3/README.md#carried-over-to-sprint-4).

- [ ] **TalkBack walkthrough (`X5`):** home → open a board → "All boards" → rename and delete with the
      custom actions, recorded with the device model and Android version.
- [ ] **Device runs:** the e2e and app device tests pass on Pixel_Tablet (API 36), Api24_Tablet
      (API 24), a phone emulator and the SM-M526B; the ink device tests on API 24 and 36. Results are
      recorded in the sprint review.
- [ ] **No flaky tests:** `BoardsNavigationE2eTest`'s rotation test passes 10 runs in a row in the full
      suite, and its Home scroll check always runs (today it's skipped if a board isn't found).
- [ ] **Owned background work:** the start-up cleanup in `core:data` runs in an injected application
      scope, not a scope nothing owns (AGENTS.md: no `GlobalScope`).
- [ ] **Home layout (`H3`):** the list or grid choice uses Material 3 window size classes, as decided
      in Sprint 3 (open question 7 there), not a fixed width.
- [ ] **Summary cost:** the time each `appendAll` spends updating the board summary is measured on the
      1,000-stroke board. If the median is over 2 ms on the reference phone, the update becomes
      incremental (open question 10).

## Before builders start

These merge before the tasks that need them (plan, section 5: contract first).

1. **[ADR 0010](../adr/0010-viewport-is-view-state.md): the viewport is view state (A0).** Zoom and pan are held by the board screen as a
   viewport (zoom level and position). They write no ops, have no undo, and are saved only in the
   screen's saved state, never in Room or the session settings. A later Present or Share spec decides
   whether a viewport is ever shared.
2. **Ink surface API (A0 and A2).** `core:ink`'s drawing surface takes the viewport and uses it for
   wet ink (pointer to page), dry ink, erasing and the saved page image check. The viewport maths (clamp
   to the page, zoom around a point, button steps) is pure Kotlin with unit tests.
3. **No new libraries.** Compose foundation's gesture APIs and the Ink API already in
   `gradle/libs.versions.toml` cover this. If a builder finds otherwise, they write a dependency
   proposal (A0 and A9 approve).
4. **Icons and strings (A1, #83).** Zoom in, zoom out, fit page and four move icons. If #83 hasn't
   merged, A2 opens an A1 issue for what's missing.

## Out of scope

- Zooming out below 100% (a page smaller than the window), rotating the page and an infinite canvas.
- Double-tap to zoom (a finger double tap draws two dots today) and a minimap.
- Remembering the zoom per page or per board between opens.
- Sharing the viewport (Present mode), sync, backup and accounts.
- Page reordering, page backgrounds and a page list (board-core questions 4 and 11).
- Accepting strokes before the board's log has loaded (Sprint 3 open question 6).
- The open issues owned by other roles: #83 (A1 tokens and icons), #84 and #91 (A9 reviews) and #63
  (stylus tablet check) continue on their own; the CI emulator job stays with A8.
- The AI assistant, handwriting recognition and Present mode.

## Open questions

Each had a proposal. On 2026-12-22 the product owner approved the spec and accepted every proposal;
the decisions are below.

1. **Zoom range.** Decided as proposed: 100% to 400%. At 400% the 4-unit pen is about as thick on screen as a
   16-unit pen at 100%, and a phone's page is about 1,440 dp wide, which is enough to write small
   labels. Going below 100% would only add empty space around the page.
2. **How do fingers, stylus and gestures share the page?** Decided as proposed: two fingers always zoom and pan;
   one finger draws (or moves the page when stylus-only is on); the stylus always draws and, while it's
   down, fingers do nothing. A finger stroke that turns into a pinch is dropped, because a teacher who
   pinches never wants the mark the first finger started. The alternative, keeping the stroke, leaves a
   stray line to undo after most pinches.
3. **Moving the page without dragging (WCAG 2.2 2.5.7).** Decided as proposed: four "Move page" buttons, shown
   only while zoomed in. The alternatives are keyboard and TalkBack scroll actions only (not enough
   for 2.5.7, which asks for a single-pointer way), or a minimap (more work, out of scope).
4. **What is remembered?** Decided as proposed: the zoom level and position survive rotation and process death,
   switching pages keeps the zoom and moves to the top-left (where a teacher starts writing), and a
   board always opens at 100%. Opening at 100% keeps the fast open path, and a teacher opening a
   board wants to see the whole page first. Remembering the zoom per board needs new saved data and
   would skip the saved page image.
5. **Where do the zoom buttons go?** Decided as proposed: in the page bar after the page buttons on compact
   widths, and at the bottom of the toolbar rail on wider ones, so the toolbar layout from Sprint 1
   doesn't change. An on-page floating control would cover ink.
6. **Sharp ink when zoomed.** Decided as proposed: during a pinch, scale the picture already on screen (fast but
   soft); after the fingers lift, draw only the visible part of the page at screen resolution within
   300 ms. Saved page images stay whole-page at 100%, so the disk cache doesn't grow with zoom.
7. **How to reach 1 s on first open.** Decided as proposed: decode and draw the shown page's ops first (the page
   id column makes that a query), report fully drawn when it's on screen, then load the rest; and
   encode the saved image after fully drawn. The Sprint 3 trace spent about 320 ms decoding the whole
   log and 67 ms encoding before fully drawn. The alternative, tuning the whole-log decode, has less
   room: decoding is already parallel.
8. **Eraser size when zoomed.** Decided as proposed: about 12 dp on screen at every zoom, so zooming in gives
   finer erasing. The alternative, a fixed size in page units, would make the eraser huge at 400%.
9. **Keyboard and mouse.** Decided as proposed: include the shortcuts above. They are cheap, help tablets with
   keyboards and Chromebooks, and follow the usual `Ctrl` shortcuts.
10. **Summary cost.** Decided as proposed: measure first and change the summary update only if its median is over
    2 ms per append on the reference phone. Today it walks the whole board on every append, which is
    fine for small boards.

## References

- [Support user-scalable content](https://developer.android.com/develop/ui/compose/accessibility/scalable-content) (pinch zoom with `Modifier.transformable`)
- [Multitouch gestures](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/multi-touch)
- [Draw a stroke with the Ink API](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-draw-stroke) (`InProgressStrokes` `pointerEventToWorldTransform`)
- [Ink app builder skill: drawing surface](https://github.com/android/skills/tree/main/jetpack-compose/ink/ink-app-builder) (transforms, brush `epsilon` and zoom)
- [Capture Macrobenchmark metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics) (`FrameTimingMetric`)
- [WCAG 2.2](https://www.w3.org/TR/WCAG22/): 2.5.1 Pointer Gestures, 2.5.7 Dragging Movements, 1.4.3 and 1.4.11 Contrast
- [Board core spec](board-core.md) (open questions 3 and 6), [Boards and fast open spec](boards-and-fast-open.md)
- [Sprint 3 closeout and carry-overs](../tasks/sprint-3/README.md)
