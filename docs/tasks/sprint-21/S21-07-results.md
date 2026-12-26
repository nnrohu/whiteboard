# S21-07: Manual TalkBack, Built-In Beta Gateway Default & `v0.13.0` walkthrough checklist

Status: **PENDING MANUAL** (requires a human tester on a physical device; live Gemini generation spends tiny quota on the Lightsail gateway; Play Console upload requires the publisher account owner; do not fabricate results from automated tests or emulators).

- **Device model:** _(fill in)_
- **Android version:** _(fill in)_
- **App version:** `0.13.0` (`versionCode = 12`)
- **Date:** _(fill in)_

## Sprint 4–20 carry-overs (`S4-18`–`S20-09`)

Complete every item in:
- [docs/tasks/sprint-4/S4-18-results.md](../sprint-4/S4-18-results.md) through [docs/tasks/sprint-19/S19-08-results.md](../sprint-19/S19-08-results.md)
- [docs/tasks/sprint-20/S20-09-results.md](../sprint-20/S20-09-results.md) (Autopilot v4 UX, launcher/monochrome icon, SymPy math endpoint)

## Version & built-in beta gateway default (`ADR 0021`)

- [ ] Install signed `chalkmate-v0.13.0.apk` cleanly (or clear app data) -> open `Settings` -> verify `"About and privacy"` displays **`Version 0.13.0 (12)`** in light and dark themes
- [ ] Under **`Autopilot AI`**, confirm **`Gateway URL`** is pre-filled with **`https://3.6.120.164.sslip.io`** and zero network requests fire on app launch or while drawing
- [ ] Tap **`Test connection`** -> confirm polite status line displays **`Connected · gemini · v1.1`** (already smoke-verified on `SM-M526B` debug build; confirm on signed release build and with TalkBack on)
- [ ] Tap **`Clear`** -> verify **`Gateway URL cleared`**, force-stop and relaunch -> confirm `Settings -> Gateway URL` remains blank and `Autopilot` shows **`AI gateway not configured`** + **`Open Settings`** + disabled **`Draft lesson`**
- [ ] Save **`https://3.6.120.164.sslip.io`** again (or custom HTTPS gateway URL) and verify **`Test connection`** succeeds

## Live Gemini Autopilot draft & TalkBack

- [ ] Open `Autopilot` -> tap **`Math example`** -> confirm prompt pre-fills without sending -> tap **`Draft lesson`** -> confirm live SSE draft streams cleanly from `https://3.6.120.164.sslip.io`
- [ ] Review grouped proposals, uncheck one item, tap **`Accept & apply`** -> confirm direct jump to newly created page, **`AI`** attribution badges, and single-step Undo/Redo
- [ ] Turn on TalkBack -> confirm `Save URL`, `Test connection`, `Clear`, `Gateway URL saved/cleared`, and `Connected · gemini · v1.1` announce politely with no duplicate labels and `>= 48 dp` targets

## Lightsail ops & Play `v1.0.0` readiness

- [ ] Run restore drill on a backup snapshot from `/var/backups/chalkmate-gateway/` (`PRAGMA integrity_check;`)
- [ ] Track remaining GA gates in [docs/release/play-v1-readiness-checklist.md](../../release/play-v1-readiness-checklist.md) (custom domain migration off `sslip.io`, `1024 × 500` feature graphic, public HTTPS privacy policy URL, Data safety & IARC forms, real device screenshots, Internal Testing upload of `chalkmate-v0.13.0.aab`, and `#63`)

## Notes / defects found

_(record physical device notes, TalkBack phrasing, live Gemini draft latency/cost, and linked issues here)_
