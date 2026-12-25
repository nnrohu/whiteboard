# S17-09: Manual TalkBack & Autopilot v1 (`v0.9.0`) walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini checks additionally require running `backend/agent-gateway/` with a valid server-side `GEMINI_API_KEY`; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.9.0` (`versionCode = 8`)
- **Date:** _(fill in)_

## Sprint 4–16 carry-overs (`S4-18`–`S16-08`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-15/S15-08-results.md](../sprint-15/S15-08-results.md)
- [docs/tasks/sprint-16/S16-08-results.md](../sprint-16/S16-08-results.md) (shared thumbnails `PG2`, Present keyboard/clicker keys `PR4`, Settings preview cache clear & version label `ST4`, backup hardening `DOC2`)

## Offline Autopilot UX (default unconfigured build)

- [ ] Open a board with drawings -> tap the sparkle **`Autopilot`** button in the page bar -> verify **`AI gateway not configured`** notice, privacy disclosure (`Photos and raw image bytes never leave your device`), and disabled **`Draft lesson`** button
- [ ] Turn on TalkBack -> confirm back arrow (`Back to board`), section headings, notice text, privacy note, and disabled button announce clearly without duplicate labels
- [ ] Return to the board -> confirm all strokes and elements remain unchanged
- [ ] Open `Settings` -> confirm `"About and privacy"` displays **`Version 0.9.0 (8)`** in light and dark themes

## Local / live Google Gemini gateway walkthrough (optional beta setup)

- [ ] Start `backend/agent-gateway/` via `docker compose up --build` (first with `LLM_PROVIDER=mock`, then with `LLM_PROVIDER=gemini` and server-side `GEMINI_API_KEY` in `.env` — never committed)
- [ ] On a configured debug build targeting loopback or HTTPS staging URL, run a prompt (e.g. `"Explain linear equations to grade 8"`) -> confirm streaming progress status appears and **zero** board changes happen before review
- [ ] Tap **`Discard`** -> confirm preview clears with zero board writes
- [ ] Run again and tap **`Accept & apply`** -> confirm proposed pages, text, shapes, and equations land cleanly on the board and persist after force-stop
- [ ] Verify rate-limit (`429`) and `$1.00/device/UTC day` cap return clear, calm error banners without crashing

## Notes / defects found

_(record physical device notes, TalkBack phrasing, live Gemini prompt quality, latency, and linked issues here)_
