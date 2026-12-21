# Boards and fast open

- Status: Approved by the product owner, 2026-12-21, with every open-question proposal (see
  [Open questions](#open-questions))
- Owner: product owner (drafted by A0)
- Sprint: 3 (weeks 5-6)
- Builds on: [Board core](board-core.md) and [Board essentials v2](board-essentials-v2.md). Everything
  there still holds unless this spec changes it.
- CanvasOp contract: `canvas-ops` 1.2, a minor version that adds one op type, `set_board_title`. Deleting a
  board removes its op log, the first time ops are ever removed. Both are recorded in
  [ADR 0009](../adr/0009-board-level-ops-and-board-delete.md) (see
  [Before builders start](#before-builders-start), item 1).

## User goal

A teacher keeps a board per class or per lesson. They want to:

1. **See their boards and pick one:** start a new board for today's lesson, go back to last week's,
   rename a board so they can find it, and delete one they no longer need.
2. **Open a board without waiting:** Sprint 2 cut the open time of a 1,000-stroke board from about
   3 s to 1.0-1.5 s on a mid-range phone, which still misses the 1 s target
   ([sprint 2 closeout](../tasks/sprint-2/README.md#sprint-2-closeout-status)). A teacher in front of a class
   notices every second.

Today the app opens straight into its one board, and a new board can't be made.

## Screens

The design export in [docs/design/](../design/README.md) is a reference only. Screens use Material 3
components and `core:designsystem` tokens, with strings in resources.

### Home screen (`feature:home`, new)

- **Top bar:** the title "Boards" and a "New board" button. A floating "New board" button is fine
  instead, if it doesn't cover the last item.
- **Board list:** every board on the device, most recently changed first. Each item shows:
  - the board's title;
  - its page count ("3 pages");
  - when it was last changed ("Edited today, 10:42", "Edited 14 Dec").
- **Layout:** a single-column list on compact widths, a grid of cards on medium and expanded widths
  (open question 7).
- **Item actions:** tapping an item opens the board. Each item has a "More options" button (48 dp)
  with "Rename" and "Delete".
- **Empty state:** "No boards yet" and a "New board" button. It only appears if every board was
  deleted, because the first start makes a board (see [Navigation](#navigation)).

### Board screen (`feature:board`)

- **"All boards" button:** an "Up" button that goes to the home screen. It sits at the start of the
  page bar on compact widths and at the top of the toolbar rail on wider ones. Its content
  description is "All boards".
- Nothing else changes. The board's title is not shown on the board screen this sprint.

## Acceptance criteria

### Boards on the home screen

- [ ] The home screen lists every board on the device, most recently changed first, with its title,
      page count and when it was last changed.
- [ ] "New board" creates a board with one plain page and opens it. Its title is the date and time it
      was created, in the device's locale and time zone (for example "21 Dec, 10:42"; open
      question 3). The title is written as a `set_board_title` op by the `system` author, in the same
      transaction as the first page.
- [ ] Tapping a board opens it on the page last shown on that board. A board never opened since this
      sprint opens on its first page.
- [ ] **Rename:**
      - opens a dialog with the current title selected in a text field;
      - "Save" writes one `set_board_title` op by the teacher and returns to the list, which shows the
        new title;
      - titles are trimmed, 1 to 80 characters; "Save" is disabled for an empty title, and longer input
        is cut at 80 characters;
      - "Cancel" or back writes nothing.
- [ ] **Delete:**
      - opens a confirmation dialog: "Delete '<title>'? Its <n> pages are removed from this device.
        This can't be undone." with "Delete" and "Cancel" (open question 2). The page count uses a
        plurals resource ("Its 1 page is removed" for one page);
      - "Delete" removes the board's whole op log, its saved page images and its saved session state,
        and the board disappears from the list;
      - if it was the last board opened, the app no longer reopens it (see [Navigation](#navigation)).
- [ ] Renaming a board is not on the board's undo stack: undo on the board screen never changes the
      title.
- [ ] The list stays correct after every change: a stroke on a board moves that board to the top and
      updates "Edited"; adding or deleting a page updates its page count.

### Navigation

- [ ] **App start:**
      - with a board open when the app was last left, the app opens that board on its last page,
        as today (open question 1);
      - otherwise it opens the home screen;
      - on the very first start the app creates one board and opens it, as today, so a teacher can
        write straight away.
- [ ] "All boards" on the board screen and the system back gesture both go to the home screen. Back
      on the home screen leaves the app.
- [ ] Opening a board from home and going back keeps the home list's scroll position.
- [ ] Rotation, window resizing, theme change and process death keep the current screen. On the board
      screen they also keep the board, its page, its tools and its undo history, as in sprint 1.
- [ ] Navigation uses one library added through a dependency proposal (open question 8). `feature:home`
      and `feature:board` don't depend on each other; `app` wires the routes (AGENTS.md).

### Opening fast

The target is board-core's proposed 1 s, measured as in sprint 2: `timeToFullDisplayMs` from the
`StartupBenchmark` Macrobenchmark, median of 10 cold starts, on the reference phone (SM-M526B).

- [ ] **Targets**, each under 1,000 ms with the app compiled with its Baseline Profile (open question
      5):
      - reopen the 1,000-stroke board, with its page image saved (`coldStartupSeededBoard`);
      - first open of the 1,000-stroke board, with no saved image (`coldStartupSeededBoardNoPageCache`);
      - cold start to the home screen with 50 boards of 20 strokes each (new benchmark).
- [ ] The benchmarks also report each case with no compilation (`CompilationMode.None`) for reference.
      Those numbers aren't judged against the target.
- [ ] A miss is reported in the sprint review with a fresh trace, as in sprint 2.
- [ ] **Baseline Profile:**
      - the app ships one covering cold start to the board screen, cold start to home, opening a
        board from home, drawing and erasing a stroke, and switching pages;
      - a generator in the benchmarks build produces it, and the generated file is checked in;
      - a benchmark run with the profile required fails if the profile is missing from the APK.
- [ ] **Saved page image first:**
      - when a board opens, the current page is shown from its saved image if nothing on that page has
        changed since the image was saved;
      - this check reads no op payloads: it doesn't decode the board's log;
      - fully drawn is reported once that image is on screen;
      - when the check fails, or there is no image, the page is drawn from its strokes as in sprint 2.
- [ ] A saved image is used only if it is exactly what drawing the page's strokes would show now. Any
      op on that page, a theme change, a different page size on screen or a change in how colour tokens
      resolve makes it unusable. Test: for every fixture board and both themes, the saved-image path and
      the strokes path give the same pixels.
- [ ] Saved images stay a cache (Sprint 2's `O3`). Deleting them, or Android clearing the cache folder,
      only makes the next open slower.
- [ ] Until the board's log has loaded, touches on the page do nothing and undo, redo and page
      changes are disabled (open question 6). The time from launch until the page accepts a stroke is
      reported in the benchmark ("time to interactive") but isn't judged this sprint.
- [ ] The home list reads board summaries (title, page count, last change), not each board's log.
      Summaries are kept up to date in the same transaction as every op append, and can be rebuilt
      from the op logs. Test: deleting the summaries and reopening gives the same list.

### Saving and offline

- [ ] Creating, renaming and deleting a board work offline. Sprint 3 adds no network code; the
      `INTERNET` permission and module checks still pass.
- [ ] A crash during "Delete" leaves either the whole board or none of it: op log, summary, saved
      images and session state.
- [ ] Killing the app right after "Save" in the rename dialog keeps the new title once "Save" has
      returned.

### Accessibility

- [ ] **Each board item** is one focus stop that TalkBack reads as "<title>, <n> pages, edited
      <when>". Rename and Delete are also custom accessibility actions on the item, so TalkBack users
      don't have to find the "More options" button.
- [ ] Every control has a content description and a 48 x 48 dp target. The dialogs have a title, focus
      their text field or first button, and return focus to the item when closed.
- [ ] Text meets 4.5:1 and icons meet 3:1 in both themes.
- [ ] **Tests:** screenshot tests of the home screen (light and dark; compact portrait, compact-height
      landscape and tablet landscape; empty state, list and grid; both dialogs), and a Compose
      accessibility check.
- [ ] A TalkBack walkthrough of home → open a board → "All boards" → rename → delete (manual,
      recorded).

## Before builders start

These merge before the tasks that need them (plan, section 5: contract first).

1. **ADR 0009 and `canvas-ops` 1.2 (A0, A10).**
   - **Board-level op:** `set_board_title`, with a `title` of 1 to 80 characters. It has no `pageId`, so
     the schema requires `pageId` only on the page-level op types.
   - **Undo:** board-level ops never go on the undo stacks.
   - **Board delete:** removing a board's whole op log at once is the only way ops are ever removed.
     A later sync spec must add a tombstone, so a deleted board doesn't come back from another device.
   - **Fixtures:** valid and invalid fixtures for the new op.
2. **Domain interfaces (A0).**
   - A board summary reader: observe all summaries, ordered by last change.
   - A board deleter.
   - Use cases to create, rename and delete a board.
   - The last page shown per board in the session settings.
   - Fakes in `core:testing` follow (A7).
3. **Room changes (A6, A9 reviews).**
   - A page id column on op rows, so the "nothing on this page changed" check reads no payloads.
     The saved page image records what it was drawn from (the page's last op `seq`, theme, page size
     and colour-token version), so the check compares those values and decodes nothing.
   - The `prevent_canvas_ops_delete` trigger in `ChalkmateDatabase` aborts every delete today. It is
     replaced by one that still aborts any delete except a whole-board delete in progress
     ([ADR 0009](../adr/0009-board-level-ops-and-board-delete.md), Consequences).
   - A board summary table.
   - One migration from schema 1 with a migration test. Existing ops get their page id from their
     payload once, during the migration.
4. **Dependency proposals (A0 and A9 approve).**
   - Navigation 3 (`androidx.navigation3`, stable 1.2.2) for the routes (open question 8).
   - The Baseline Profile Gradle plugin (`androidx.baselineprofile`, released with Benchmark 1.5.0,
     which we already use).
5. **Icons and strings (A1, #83).** "All boards", "New board", "More options", and any new tokens for
   the home screen. If #83 hasn't merged, A5 opens an A1 issue for what's missing.

## Out of scope

- Board thumbnails or previews on the home screen (open question 4).
- Search, sorting options, folders, labels, favourites and duplicating a board.
- A trash or undo for a deleted board.
- Showing or editing the title on the board screen.
- Sync, backup, accounts, sharing, export and import (a deleted board is gone from this device only).
- Zoom and pan, page reordering, page backgrounds, and a page list (board-core questions 3, 4 and 11).
- Accepting strokes before the board's log has loaded (open question 6).
- The AI assistant, handwriting recognition and Present mode.
- The open issues owned by other roles: #84 and #91 (A9 reviews) and #63 (stylus tablet check)
  continue on their own.

## Open questions

Each had a proposal. On 2026-12-21 the product owner approved the spec and accepted every proposal;
the decisions are below.

1. **What opens at app start?** Decided as proposed: the board that was open when the app was last left, on its
   last page, as today; the home screen only when no board was open (after a delete, or when the app
   was left on home). Teachers usually resume the lesson they left. The alternative, always opening
   home, adds a tap to every start.
2. **Confirm before deleting a board?** Decided as proposed: yes, a confirmation dialog, with no undo. Unlike a
   page delete, a board delete has no undo stack to fall back on, and it removes a lesson's work. A
   trash with restore needs its own design and a sync answer, so it's out of scope.
3. **Default title.** Decided as proposed: the creation date and time in the device's locale ("21 Dec, 10:42"),
   so new boards are told apart without renaming. The alternative is "Untitled board" for every new
   board, which all look the same on the list.
4. **Thumbnails.** Decided as proposed: not this sprint. The saved page images are a good source for them later,
   but thumbnails need their own size, privacy (A9, #91) and accessibility rules.
5. **Which compilation counts for the target?** Decided as proposed: the app with its Baseline Profile
   (`CompilationMode.Partial` with the profile required), because that's close to what Play Store
   installs get. Sprint 2's 1,036 ms and 1,511 ms were measured with no compiled code
   (`run-from-apk`). Uncompiled numbers are still reported, for reference.
6. **Can a teacher draw before the board has loaded?** Decided as proposed: no, not this sprint. The page looks
   ready as soon as the saved image is on screen. Strokes drawn before loading finishes would have to
   be held and written in order afterwards, and the eraser needs the strokes, so that's a later
   change once "time to interactive" has been measured.
7. **Home layout.** Decided as proposed: a single-column list on compact widths and a grid of cards (about
   240 dp wide) on medium and expanded widths, using Material 3 window size classes.
8. **Navigation library.** Decided as proposed: Navigation 3, the current Jetpack navigation library for Compose
   (stable 1.2.2). Navigation Compose 2.x is the alternative. The team has no code on either yet, so
   the newer API costs nothing to adopt.

## References

- [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)
- [Create Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile)
- [Capture Macrobenchmark metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics)
- [AndroidX stable releases](https://developer.android.com/jetpack/androidx/versions/stable-channel) (Navigation3 1.2.2, Benchmark 1.5.0)
- [Get started with Navigation 3](https://developer.android.com/guide/navigation/navigation-3/get-started)
- [Board essentials v2 spec](board-essentials-v2.md), [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md)
- PR #88, PR #92 (SM-M526B measurements)
