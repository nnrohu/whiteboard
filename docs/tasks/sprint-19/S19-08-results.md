# S19-08: Manual TalkBack & Autopilot v3 (`v0.11.0`) walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini checks additionally require running `backend/agent-gateway/` with a valid server-side `GEMINI_API_KEY`; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.11.0` (`versionCode = 10`)
- **Date:** _(fill in)_

## Sprint 4–18 carry-overs (`S4-18`–`S18-08`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-17/S17-09-results.md](../sprint-17/S17-09-results.md)
- [docs/tasks/sprint-18/S18-08-results.md](../sprint-18/S18-08-results.md) (Autopilot v2 Settings gateway URL editor, `"AI"` badge overlay, grouped Undo/Redo)

## Version label & offline default

- [ ] Open `Settings` -> verify `"About and privacy"` displays **`Version 0.11.0 (10)`** in light and dark themes
- [ ] Confirm a fresh install remains strictly offline by default (`AI gateway not configured`, zero API keys or GenAI SDKs bundled)

## Multi-page draft grouping & per-item review (`agent-tools` `1.1`)

- [ ] Start `backend/agent-gateway/` (`LLM_PROVIDER=mock`, then `LLM_PROVIDER=gemini` with server-side `GEMINI_API_KEY` in `.env` — note: `gemini-3.5-flash-lite` responded in `<10s` end-to-end whereas `gemini-helium` timed out in earlier smoke testing)
- [ ] Request a multi-page lesson draft (e.g., adding items to the current page and creating a new page such as `"Practice"`) -> confirm preview groups items into separate rounded cards: **`Current page`** and **`New page: <title>`** in both light and dark themes
- [ ] Confirm every proposed row has a comfortable `>= 48 dp` checkbox touch target; uncheck a single element on either page -> verify header updates to **`Proposed changes (N of M selected)`** and **`Accept & apply`** applies only the checked items
- [ ] Uncheck a **`create_page`** row -> verify its dependent child items on that new page automatically uncheck and stay blocked from re-checking until the parent `create_page` row is re-checked
- [ ] Uncheck every item -> verify **`Accept & apply`** is disabled cleanly (no crash or empty write)
- [ ] Re-check items and tap **`Accept & apply`** -> verify all selected pages and elements are created cleanly with **`AI`** attribution badges and persist across force-stop and relaunch
- [ ] Turn on TalkBack -> confirm page group headings, checkbox roles/checked states, disabled dependent rows, `"Proposed changes (N of M selected)"`, and **`Accept & apply`** announce clearly without duplicate labels

## Provider timeout UX

- [ ] Verify a slow/timed-out gateway SSE `"timeout"` event surfaces a calm timeout message (not a crash or partial board write) and keeps existing board content untouched

## Notes / defects found

_(record physical device notes, TalkBack phrasing, live Gemini multi-page draft quality/latency, and linked issues here)_
