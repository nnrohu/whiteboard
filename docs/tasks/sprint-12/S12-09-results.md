# S12-09: Manual TalkBack, real EN/HI handwriting & offline walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester with TalkBack enabled on a physical device; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.4.0` (`versionCode = 3`)
- **Date:** _(fill in)_

## Sprint 4–11 carry-overs (`S4-18`–`S11-09`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) (`C1` boards & navigation, `X6` zoom & pan)
- [docs/tasks/sprint-5/S5-13-results.md](../sprint-5/S5-13-results.md) (page backgrounds, page jump, Settings, Notes PDF share)
- [docs/tasks/sprint-6/S6-13-results.md](../sprint-6/S6-13-results.md) (Present mode, lasso editing, editable page titles, single-page PNG share)
- [docs/tasks/sprint-7/S7-12-results.md](../sprint-7/S7-12-results.md) (Shapes, Text incl. Devanagari, Image import + `alt`, mixed lasso + resize handles, page reordering)
- [docs/tasks/sprint-8/S8-12-results.md](../sprint-8/S8-12-results.md) (Duplicate/Clear page, thickness presets, z-order, Home search & sort, `.chalkmate` backup export/import)
- [docs/tasks/sprint-9/S9-10-results.md](../sprint-9/S9-10-results.md) (Home 16:9 thumbnails, starter `Templates` sheet, `Duplicate` board)
- [docs/tasks/sprint-10/S10-09-results.md](../sprint-10/S10-09-results.md) (PDF import/annotate, cross-page Copy/Paste, Present lesson timer)
- [docs/tasks/sprint-11/S11-09-results.md](../sprint-11/S11-09-results.md) (Ink-to-Shape snap, Present Focus tools, Home tags)

## Settings handwriting recognition & model management (`HR1`, `X1`)

- [ ] Open `Settings` -> scroll to `Handwriting recognition`: confirm `Default language` (`English`, `Hindi (Devanagari)`), `Offline language packs` (`English (~20 MB)`, `Hindi (Devanagari) (~20 MB)`), and privacy disclosure are readable with TalkBack and zero clipping on compact phone (`360 dp`) and tablet
- [ ] Confirm launching the app and switching between `English` and `Hindi (Devanagari)` triggers **zero** automatic model downloads (check status remains `Not downloaded`)
- [ ] Confirm every Download / Delete action button is `>= 48 × 48 dp` with clear TalkBack labels (`Download English model`, `Delete English model`, etc.)
- [ ] With Wi-Fi/mobile data off, tap Download on `English (~20 MB)` -> confirm status updates to `Download failed — retry` cleanly without crashing
- [ ] With internet enabled, tap Download on `English (~20 MB)` -> confirm `Downloading…` indicator appears and settles at `Ready offline`
- [ ] Repeat Download for `Hindi (Devanagari) (~20 MB)` -> confirm `Ready offline`
- [ ] Read both the Handwriting privacy disclosure and `About and privacy` offline note with TalkBack and confirm both clearly explain on-device recognition plus ML Kit SDK diagnostic metrics sent to Google

## Board `"Convert to text"` & missing-model prompt (`HR2`, `X1`)

- [ ] Before downloading a language pack, draw freehand strokes, select them with `Lasso`, and confirm `"Convert to text"` (`>= 48 × 48 dp`) appears inside the lasso selection bar
- [ ] Select a mix of a stroke and a shape (or a single non-stroke element) -> confirm `"Convert to text"` is hidden
- [ ] Tap `"Convert to text"` with no model downloaded -> confirm strokes stay untouched, polite prompt `"Download English model in Settings"` (or `Hindi`) appears with a `>= 48 × 48 dp` `"Settings"` button, and tapping `"Settings"` opens `feature:settings`
- [ ] On a fresh board **after downloading `English (~20 MB)`**, enable **airplane mode** (Wi-Fi and mobile data off), write a clear English word/phrase (e.g. `Hello class`), lasso-select the strokes, tap `"Convert to text"` -> confirm replacement with editable `Element.Text` (`Hand` font, inheriting first stroke color), polite `"Converted to text"` announcement, and accurate recognition offline
- [ ] Tap `Undo` once -> confirm the exact original freehand strokes are restored in one step; tap `Redo` -> confirm converted text returns
- [ ] Switch `Default language` to `Hindi (Devanagari)`, stay in **airplane mode**, write a clear Devanagari word (e.g. `नमस्ते`), lasso-select the strokes, tap `"Convert to text"` -> confirm accurate Devanagari recognition offline and single-step `Undo`
- [ ] Draw an unreadable scribble, lasso-select it, tap `"Convert to text"` -> confirm strokes stay untouched and polite `"Couldn't recognize handwriting"` announcement plays
- [ ] Delete one model pack in `Settings` -> confirm status returns to `Not downloaded`, and converting again shows the missing-model prompt without crashing

## Notes / defects found

_(record real recognition accuracy observations, latency, TalkBack phrasing issues, and linked issues here)_
