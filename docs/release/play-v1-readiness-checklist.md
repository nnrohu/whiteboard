# Google Play Closed Testing & `v1.0.0` Readiness Checklist

Remaining human, infrastructure, and store-compliance gates separating Chalkmate beta (`v0.13.0`, `versionCode = 12`) from public Google Play GA (`v1.0.0`). Related docs: [play-internal-testing-guide.md](play-internal-testing-guide.md), [play-store-listing.md](play-store-listing.md), [teacher-beta-checklist.md](teacher-beta-checklist.md), [docs/security/threat-model.md](../security/threat-model.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md).

## 1. Backend & domain migration (before public GA)

- [ ] **Move off `3.6.120.164.sslip.io`:** Acquire and point a publisher-owned domain (e.g. `api.chalkmate.<tld>`) at the agent gateway so HTTPS certificates and app traffic survive server replacement or IP rotation.
- [ ] **Dedicated host or autoscaled service:** Separate Chalkmate's gateway from co-hosted `sarkariai-*` services before onboarding larger teacher cohorts; add distributed rate-limit/cost storage if scaling beyond one uvicorn instance.
- [ ] **Backup restore drill:** Restore a snapshot from `/var/backups/chalkmate-gateway/` (`03:17 UTC` cron, 14-day retention) into a scratch SQLite file and verify `PRAGMA integrity_check;`.
- [ ] **Secret rotation & monitoring:** Document `JWT_SECRET` / `GEMINI_API_KEY` rotation runbook and wire external uptime alerting to `GET /healthz`.

## 2. Google Play Console assets & disclosures

- [ ] `512 × 512` icon uploaded ([`chalkmate-icon-512.png`](chalkmate-icon-512.png), matches shipped `v0.12.0` launcher icon).
- [ ] `1024 × 500` feature graphic PNG/JPEG (no alpha) designed and uploaded.
- [ ] Real-device phone + 7-inch/10-inch tablet screenshots captured (light + dark, matching [play-store-assets.md](play-store-assets.md)).
- [ ] Public HTTPS privacy policy URL live with real support email, effective date, ML Kit `19.0.0` diagnostics disclosure, and optional Autopilot (`Test connection` / `Draft lesson`) disclosure.
- [ ] Data safety form filled strictly from [play-store-listing.md](play-store-listing.md#2-exact-google-play-data-safety-answers) (including encrypted-in-transit and local deletion answers).
- [ ] IARC content rating questionnaire completed; target audience set to **Teachers / Adults**.
- [ ] Play App Signing opted in with existing upload key alias (`nidhi`) and offline encrypted keystore backup verified.
- [ ] Private R8 mapping file from `release.yml` (`upload-r8-mapping`) attached to every release.

## 3. Human QA & hardware gates (never mark from emulators)

- [ ] Manual walkthroughs & TalkBack sign-off across `S12-09`–`S21-07` (including airplane-mode first launch, persistent `Clear` in `Settings`, `Test connection` against live HTTPS gateway, and live Gemini multi-page Autopilot review).
- [ ] Active-stylus tablet palm-rejection & latency check (`D1`), optional projector contrast check (`C2`), and reference device selection (`#63`).
- [ ] Play Pre-launch report reviewed clean (zero crashes, ANRs, or new manifest permissions beyond the 6 allow-listed in ADR 0015 & ADR 0016).
- [ ] Closed Testing minimum opt-in window completed if required by Google Play account type before requesting Production access.
