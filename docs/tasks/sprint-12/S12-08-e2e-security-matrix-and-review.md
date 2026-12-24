# S12-08: E2E, `SM-M526B` + `StartupBenchmark`, API 24/36 matrix, A9 reviews & Sprint 12 review

## Goal
Add `HandwritingE2eTest.kt` (Settings language picker, model rows, privacy notice, Board `"Convert to text"` missing-model prompt), run `:core:ink`, `:core:data`, `:core:recognition`, `:app`, `:e2e`, and `StartupBenchmark` on `SM-M526B` plus `Pixel_Tablet` / `Api24_Tablet` matrix, audit release APK size delta + 16 KB alignment + allowed permissions, update `docs/release/teacher-beta-checklist.md` (Play Data safety note for ML Kit metrics), close out **PR `#226` `AppPdfPageImporter` A9 review**, and write `docs/tasks/sprint-12/sprint-12-review.md`.

## Assigned role
A7 QA / A9 Security reviewer

## Paths
- `e2e/`, `docs/tasks/sprint-12/sprint-12-review.md`, `docs/release/teacher-beta-checklist.md`, `docs/security/` (if A9 note added)

## Acceptance criteria
- [ ] All device/emulator suites green (`Api24_Tablet` with 2 known `am kill` skips); zero emulators left running
- [ ] Cached `StartupBenchmark` medians `< 1,000 ms`
- [ ] Release permission allow-list verified (`INTERNET`, `ACCESS_NETWORK_STATE`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` only)
- [ ] PR `#226` A9 review completed and documented
