# S18-08: Manual TalkBack & Autopilot v2 (`v0.10.0`) walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini checks additionally require running `backend/agent-gateway/` with a valid server-side `GEMINI_API_KEY`; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.10.0` (`versionCode = 9`)
- **Date:** _(fill in)_

## Sprint 4–17 carry-overs (`S4-18`–`S17-09`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-16/S16-08-results.md](../sprint-16/S16-08-results.md)
- [docs/tasks/sprint-17/S17-09-results.md](../sprint-17/S17-09-results.md) (Autopilot v1 offline notice, privacy disclosure, TalkBack review)

## Settings gateway URL editor & offline default

- [ ] Open `Settings` -> verify `"About and privacy"` displays **`Version 0.10.0 (9)`** in light and dark themes
- [ ] On a fresh install, confirm `"Autopilot AI"` gateway URL field is blank (strictly offline by default) and `Autopilot` shows **`AI gateway not configured`** with a `>= 48 dp` **`Open Settings`** button
- [ ] Tap **`Open Settings`** from `Autopilot` -> enter `http://insecure.example.com` -> tap **`Save URL`** -> verify clear HTTPS rejection error (`"Gateway requires HTTPS…"`) and that `Save URL` / `Clear` are comfortable touch targets in both themes
- [ ] Turn on TalkBack -> confirm `Autopilot AI` heading, `Gateway URL` text field label/error state, polite `"Gateway URL saved"` / `"Gateway URL cleared"` announcements, and `Open Settings` announce clearly without duplicate labels

## AI attribution badge & grouped Undo/Redo (live or local gateway)

- [ ] Start `backend/agent-gateway/` via `docker compose up --build` (first with `LLM_PROVIDER=mock`, then with `LLM_PROVIDER=gemini` and server-side `GEMINI_API_KEY` in `.env` — note: `gemini-3.5-flash-lite` responded in `<10s` end-to-end whereas `gemini-helium` timed out in smoke testing)
- [ ] Save the staging HTTPS URL (or debug loopback `http://127.0.0.1:<port>` on a debug build) in `Settings` -> return to `Autopilot` -> verify unconfigured banner clears immediately without restarting the app
- [ ] Generate a draft adding 2+ elements -> tap **`Accept & apply`** -> confirm subtle **`AI`** badge appears on every AI-added element and does not block selecting, moving, or erasing elements underneath
- [ ] Turn on TalkBack -> confirm each badge announces **`Added by AI`** clearly
- [ ] Tap **`Undo`** once -> confirm the entire AI batch and all its badges disappear in a single step; tap **`Redo`** once -> confirm elements and badges return together
- [ ] Force-stop and relaunch -> confirm accepted elements and **`AI`** badges persist intact
- [ ] Tap **`Clear`** in `Settings` -> confirm polite **`Gateway URL cleared`**, cached JWT cleared, and `Autopilot` returns to offline mode; restart backend container and confirm SQLite rate-limit / daily-cost state persists across restarts (`GATEWAY_STATE_DB`)

## Notes / defects found

_(record physical device notes, TalkBack phrasing, live Gemini prompt quality/latency, and linked issues here)_
