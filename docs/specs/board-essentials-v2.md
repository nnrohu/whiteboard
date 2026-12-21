# Board essentials v2

- Status: Approved by the product owner, 2026-12-21, with every open-question proposal (see
  [Open questions](#open-questions))
- Owner: product owner (drafted by A0)
- Sprint: 2 (weeks 3-4)
- Builds on: [Board core](board-core.md) (sprint 1). Everything there still holds unless this spec
  changes it.
- CanvasOp contract: `canvas-ops` 1.1, a minor version that adds one optional field, `groupId`
  (see [Before builders start](#before-builders-start), item 1), recorded in
  [ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md).

## User goal

A teacher already writes, erases, undoes and adds pages. Sprint 1 left four gaps they will hit in
their first real lesson:

1. **Undo works per op, not per action.** Erasing three strokes in one drag takes three undos
   (board-core open question 9). Teachers expect one undo to bring back what one gesture did.
2. **Big boards open slowly.** A 1,000-stroke board takes about 3 s to show on a mid-range phone
   (SM-M526B, PR #57), against the 1 s target board-core proposed.
3. **Pages can't be deleted.** A wrong or extra page stays forever (board-core open question 4).
4. **A resting palm can draw.** On Android 12 and lower the system can't tell a palm that lands
   first from a finger, so it draws (board-core open question 5). Teachers with a stylus want
   fingers to do nothing on the page.

Sprint 2 closes these gaps without adding new kinds of content.

## Screens

The board screen from board-core keeps its layout. Two controls are added, both built with
Material 3 components and `core:designsystem` tokens, with strings in resources.

### Board screen (`feature:board`)

- **Page bar:** a "Delete page" button joins previous, "Page n of m", next and "Add page". Its
  content description names the page, for example "Delete page 3". It is disabled when the board has
  one page.
- **Toolbar:** a "Stylus only" toggle after the tools, before the colours. It shows whether it is on
  by more than colour alone (a filled container, as the selected tool does) and TalkBack announces it
  as a switch that is on or off. Placement is open question 3.

## Acceptance criteria

### Gesture-level undo

- [ ] One teacher gesture is one undo step:
      - one finished stroke is one step: one `add_element` op, or, for a stroke long enough for
        `StrokeSplitter` to split, all its parts' `add_element` ops in one group;
      - one eraser drag is all the `remove_element` ops for the strokes it erased, in one group;
      - one page delete is one group (see [Deleting pages](#deleting-pages)).
- [ ] The ops of a group share a `groupId` (a ULID, new for each group) and are appended to the op
      log in one `appendAll` call, which already runs in one transaction: all of them commit or none
      do. They are next to each other in the log.
- [ ] A `groupId` is used by exactly one run of adjacent ops. An op whose `groupId` already appears
      earlier in the board's log, outside the group being appended, is rejected when written and when
      replayed, so sync and the backend can't merge two groups by accident.
- [ ] An op without a `groupId` is a group of one. Sprint 1 boards, whose ops have no `groupId`,
      open and undo exactly as before, one op per step.
- [ ] The undo and redo stacks hold groups, not ops:
      - **undo** takes the top group from the undo stack and appends the inverse of each of its ops
        in reverse order, each with `revertsOpId` set to the op it reverts, all sharing one new
        `groupId`; the new group goes on the redo stack;
      - **redo** does the same with the top group of the redo stack and puts the new group on the
        undo stack.
- [ ] When the op log is replayed, a group whose ops all have a `revertsOpId` is an undo or a redo
      only if it reverts exactly the ops of the top group of the matching stack, in reverse order.
      Any other group with a `revertsOpId` (a partial revert, a mixed group, a wrong order) is
      rejected when written, as ADR 0006 already does for single ops.
- [ ] Test: draw A, B and C; erase all three in one drag; undo: all three come back in their
      original stacking order; redo: all three are gone; kill the app and reopen: one undo brings all
      three back again.
- [ ] A group never spans pages: an eraser drag stays on the page it started on (unchanged from
      sprint 1), and a page delete is on one page by definition.
- [ ] Undo and redo stay disabled while a group is being written, so a second tap can't revert half
      a group.
- [ ] Every grouped op the app writes is validated against the 1.1 schema in `:contracts:test`, with
      a fixture board that mixes 1.0 and 1.1 ops.

### Deleting pages

- [ ] "Delete page" removes the current page and everything on it in one undo step, with no
      confirmation dialog (open question 2). It writes one group: a `remove_element` for each element
      on the page, from the top of the stacking order down, then `remove_page`.
- [ ] Undo of a page delete brings back the page at its earlier index, with its background and
      title, and every element on it in its original stacking order, and shows that page. This falls
      out of the undo rule above: the inverses, in reverse order, are `create_page` and then each
      `add_element` from the bottom up.
- [ ] A teacher `remove_page` is accepted only for a page with no elements left on it at that point
      in the group. This closes the sprint 1 review finding that a `remove_page` on a non-empty page
      was accepted and then blocked undo.
- [ ] The last remaining page can't be deleted: the button is disabled and the repository rejects
      such an op.
- [ ] After a delete the board shows the page before the deleted one, or the new first page if the
      first page was deleted. "Page n of m" updates.
- [ ] TalkBack announces "Page n deleted. Undo to bring it back." as a polite announcement.
- [ ] Redo of a page delete deletes the page and its elements again and shows the page that a
      delete would show.
- [ ] Deleting the board's first page (the `system` template page) is allowed when other pages
      exist, and undo brings it back like any other page.

### Opening a board in under 1 second

- [ ] Before choosing a fix, A6 profiles opening the 1,000-stroke fixture board on the reference
      device and puts the time split (reading rows, decoding JSON, replaying, building Ink strokes,
      drawing) in the PR. The fix targets the biggest parts.
- [ ] The board's op log is read once when the board opens. Writing an op updates the board state
      and the undo history in memory, without reading or replaying the log again. Today
      `RoomBoardRepository` re-reads and re-decodes the whole log in two places, and both change:
      - on every write, in `appendAll`, to validate the new ops against the history;
      - on every change Room reports to `observeOps`, which decodes every row again.
      Test: a counting fake of the op log store sees one full read for an open followed by 100
      writes.
- [ ] The op log stays the only source of truth. Any cache added to speed up opening (for example a
      snapshot of the scene and the undo stacks) can be rebuilt from the op log: deleting the cache
      and reopening gives the same board and the same undo history (unit test on fixture boards).
- [ ] "Fully drawn" is reported only after Ink has drawn every stroke on the current page, not when
      the data is loaded.
- [ ] The open-board Macrobenchmark (a stretch goal in sprint 1) runs in CI-able form against the
      1,000-stroke fixture (about 150 points per stroke) and reports time to full display.
- [ ] Target: time to full display under 1 s, median of 10 cold starts, on the reference device
      (open question 1). A miss is reported in the sprint review with the profile, not hidden.

### Stylus only

- [ ] A "Stylus only" setting, off by default, saved with the session settings, so it survives a
      restart, a rotation and a theme change.
- [ ] When it is on, only a stylus or a mouse draws or erases on the page, with the selected tool.
      A stylus's eraser end (`TOOL_TYPE_ERASER`) counts as a stylus: it is never a palm, so it passes
      through and behaves exactly as it does with the setting off. Switching to the eraser tool
      automatically when the eraser end is used stays out of scope.
      Touches whose tool type is a finger (or unknown) draw nothing and erase nothing, whether they
      land first or while the stylus is down. Fingers still work everywhere outside the page
      (toolbar, page bar).
- [ ] When it is off, behaviour is exactly as in sprint 1 ("only one pointer draws").
- [ ] The first finger touch on the page while it is on shows a short message, "Stylus only is on",
      once per board open, so a teacher who forgot the setting knows why nothing draws.
- [ ] The pointer filter lives in `core:ink`, behind the existing drawing surface slot; the board
      screen only passes the setting in.
- [ ] Device test: with the setting on, an injected finger gesture on the page writes no op and a
      stylus gesture writes one `add_element`; with it off, both draw.
- [ ] Manual check on a physical stylus device: palm resting first, then writing, draws only the
      stylus line (carries issue #63). It does not block closing sprint 2 (open question 1).

### Carried over from sprint 1 review

- [ ] A DataStore read error (`IOException`) gives default session settings instead of a crash.
- [ ] The board screen's remaining hard-coded sizes move to `core:designsystem` tokens.
- [ ] The benchmark seed provider (`app/src/benchmark/AndroidManifest.xml`) is declared only in the
      `benchmark` build type today. A test or lint check proves it never ends up in the debug or
      release manifest, and A9 decides whether it also needs a signature permission.

### Saving and offline

- [ ] A group commits as a whole: killing the app in the middle of an eraser drag or a page delete
      leaves either the whole group in the log or none of it. Test with a fake store that fails
      after the first op of a group.
- [ ] Sprint 2 adds no network code; the sprint 1 checks (no `INTERNET` permission, no
      `feature:board` to `core:network` edge) still pass.

### Accessibility

- [ ] "Delete page" and "Stylus only" meet the board-core rules: content description, 48 x 48 dp
      target, state announced, 3:1 contrast for the icon and the on-state indicator in both themes.
- [ ] Screenshot tests of the board screen updated for the new controls (light, dark, tablet
      landscape, compact portrait, compact-height landscape), and the Compose accessibility check
      still passes.
- [ ] The "Stylus only is on" message and the page-deleted announcement are read by TalkBack and
      don't steal focus.

## Before builders start

These merge before the A2 and A6 tasks that need them (plan, section 5: contract first).

1. **ADR 0008 and `canvas-ops` 1.1 (A0, A10).** The ADR records the group rules above and
   supersedes ADR 0006 (restating its rules). The schema adds an optional `groupId` (ULID) and accepts `schemaVersion`
   "1.0" or "1.1"; an op with a `groupId` must say "1.1". Fixtures in `contracts/` cover a grouped
   erase, a page delete and their undo and redo, plus the rejected cases (partial revert, mixed
   group, and a `groupId` reused later in the log). The glossary row for undo and redo is updated.
   Open question 4 decides which version ungrouped ops carry.
2. **Domain and model changes (A0).**
   - `UndoRedoHistory` and `validateAppendAll` work on groups.
   - Groups are written with the existing `OpLogWriter.appendAll`, already atomic in
     `RoomBoardRepository`. No new append API is needed.
   - `CanvasOp` in `core:model` today accepts only "1.0" (`requireSchemaVersion`). It must accept
     "1.0" and "1.1", carry `groupId`, and reject a `groupId` on a "1.0" op. Writers use the lowest
     version that describes the op (open question 4). `CanvasOpJson` round-trips both versions.
   - `SessionSettings` gets `stylusOnly`.
   - Fakes in `core:testing` follow (A7).
3. **Profile (A6, A7).** The time split from "Opening a board in under 1 second", before any cache
   is designed. If the fix adds a Room table, it ships with a Room migration and a migration test.
4. **Icons and strings (A1).** "Delete page" and "Stylus only" icons and the on-state token, if the
   existing selection tokens don't fit.

## Out of scope

- Zoom and pan (board-core open question 3), page reordering, page backgrounds other than plain, and
  a page list or direct page jump (board-core open question 11).
- Undoing a page delete after the app has written other ops on top: undo stays linear, as in
  sprint 1.
- Grouping several strokes into one undo step (for example a word written in several strokes).
- Stylus buttons, switching tools from the stylus eraser end, hover, tilt and pressure.
- Partial erasing and erasing by area.
- AI, home, multiple boards, Present, sharing, sync and accounts. When AI ops arrive, their effect
  on the teacher's undo stacks needs its own rule (sprint 1 review finding).
- A settings screen. If one arrives later, "Stylus only" moves there or is mirrored there.

## Open questions

Each had a proposal. On 2026-12-21 the product owner approved the spec, accepted every proposal
and asked A0 to settle the details; the decisions are below.

1. **Reference devices** (board-core question 2). Decided as proposed:
   - The SM-M526B phone is the reference device for the 1 s target this sprint.
   - Emulators only run the correctness tests, never the timing check: the sprint 1 matrix
     (Pixel_Tablet on API 36 and Api24_Tablet on API 24), plus a phone emulator for compact layouts.
   - No stylus tablet is available now. The stylus manual check (#63) runs on a borrowed stylus
     tablet once the sprint's features are done. Until then the device tests with injected stylus
     and finger events cover the logic.
2. **Confirm before deleting a page?** Decided as proposed: no dialog. Undo brings everything back,
   the delete is announced, and a dialog on every delete slows down a teacher in front of a class. If a page
   with many strokes is deleted by mistake, one tap on undo fixes it.
3. **Where does "Stylus only" go?** Decided as proposed. There is no settings screen
   yet, so it is a toggle in the board toolbar, so a teacher sees at a glance why their finger doesn't draw. The alternative, an
   overflow menu, hides the state.
   - **Rail (wide windows):** the toggle sits after the tools.
   - **Compact bars:** these already move the swatches into a popup. The toggle sits after the
     tools and before the colour button, and the bar scrolls horizontally if it still doesn't fit.
     Every control keeps its 48 dp target.
   - **Tests:** the compact screenshot tests show it, and an e2e check reaches it in compact
     portrait and compact-height landscape.
4. **Version of ungrouped ops.** Decided as proposed: an op carries the lowest version that
   describes it, so ungrouped ops stay "1.0" and only grouped ops say "1.1". Readers that only know
   1.0 then fail only on grouped ops. Readers accept a "1.1" op without a `groupId`, and reject a
   `groupId` on a "1.0" op ([ADR 0008](../adr/0008-op-groups-and-canvas-ops-1-1.md)).
5. **An op row that can't be decoded.** Decided as proposed. Today one bad row stops the board
   from opening. From now on the board shows an error message instead of crashing, and nothing is
   written to that board; recovering such a board is a later spec with A9. This doesn't block the sprint and can move out
   if time runs short.
6. **Mouse with "Stylus only" on.** Decided as proposed: a mouse draws, because it can't be a
   resting palm and teachers on Chromebooks or in desktop mode use one.

## References

- [Stylus palm rejection](https://developer.android.com/develop/adaptive-apps/cookbook/stylus-palm-rejection)
- [`MotionEvent.getToolType`](https://developer.android.com/reference/android/view/MotionEvent#getToolType(int))
- [Inspect app startup: time to full display](https://developer.android.com/topic/performance/vitals/launch-time#time-full)
- [ADR 0006: op log replay and undo/redo rules](../adr/0006-op-log-replay-and-undo-redo-rules.md)
- [Board core spec](board-core.md)
