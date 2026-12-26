# S20-09: Manual TalkBack, Autopilot v4, Icon & Play Beta (`v0.12.0`) walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini and math endpoint checks require running `backend/agent-gateway/` with valid env vars; Play Console upload requires the publisher account owner; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.12.0` (`versionCode = 11`)
- **Date:** _(fill in)_

## Sprint 4–19 carry-overs (`S4-18`–`S19-08`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-18/S18-08-results.md](../sprint-18/S18-08-results.md)
- [docs/tasks/sprint-19/S19-08-results.md](../sprint-19/S19-08-results.md) (Autopilot v3 multi-page `agent-tools` `1.1` preview grouping & checkbox cascade)

## Launcher icon & version check

- [ ] Confirm the new Chalkmate slate/chalk/amber-spark launcher icon displays cleanly on the home screen (plus monochrome themed icon on Android 13+ when enabled)
- [ ] Open `Settings` -> verify `"About and privacy"` displays **`Version 0.12.0 (11)`** in light and dark themes
- [ ] Confirm a fresh install remains strictly offline by default (`AI gateway not configured`, zero API keys / GenAI / SymPy code in the APK)

## Autopilot v4 UX (`feature:autopilot`)

- [ ] Open `Autopilot` -> tap each **`Quick starters`** chip (`Concept explainer`, `Exit quiz`, `Math example`) -> verify it pre-fills the prompt without sending a network request
- [ ] Against a configured gateway (`LLM_PROVIDER=mock` or live Gemini with `GEMINI_MODEL=gemini-3.5-flash-lite`), generate a draft touching a non-active existing page -> verify the preview group header displays **`Page N`** / **`Page N: <title>`** (never raw `p_...`)
- [ ] Tap **`Regenerate`** from preview -> verify the prompt is preserved and a fresh draft returns
- [ ] Trigger an error (or disconnect briefly) -> verify **`Retry`** preserves the prompt and retries cleanly
- [ ] Accept a draft creating a new page -> verify Chalkmate jumps directly to the first newly created page with **`AI`** attribution badges intact and no flash of `Home`
- [ ] Turn on TalkBack -> confirm `Quick starters` chips, `Accept & apply`, `Discard`, `Regenerate`, `Retry`, and human page headings announce clearly without duplicate labels

## `backend/tools/` SymPy math endpoint (optional gateway check)

- [ ] Run `POST /v1/tools/math/solve` with a valid beta JWT and `{"expression":"2*x + 5 = 17","operation":"solve"}` -> verify `200 OK`, `"x = 6"`, LaTeX, and 3 step strings; confirm server logs omit raw expression text
- [ ] Send `{"expression":"__import__('os').system('id')"}` -> verify `422 Unprocessable Entity`

## Play Store Internal Testing handoff

- [ ] Follow [docs/release/play-internal-testing-guide.md](../../release/play-internal-testing-guide.md): create `1024 × 500` feature graphic, host public HTTPS privacy policy URL, capture real device screenshots, fill Data safety & IARC forms, and upload signed `chalkmate-v0.12.0.aab` + private R8 mapping

## Notes / defects found

_(record physical device notes, TalkBack phrasing, themed icon rendering, live Gemini / SymPy results, and linked issues here)_
