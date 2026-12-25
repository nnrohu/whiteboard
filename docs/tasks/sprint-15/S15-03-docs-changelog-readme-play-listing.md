# S15-03: Docs sync (`CHANGELOG.md`, `README.md`, `docs/release/play-store-listing.md`)

## Goal
Sync `CHANGELOG.md` and root `README.md` with shipped `v0.1.0`–`v0.6.0` (incl. `ADR 0015`/`0016` 6-permission posture and `threat-model.md`), and add `docs/release/play-store-listing.md` (descriptions, exact Play Data safety form answers, privacy-policy draft, store-asset checklist).

## Assigned role
A10 Docs keeper / A9 Security reviewer

## Paths
- `CHANGELOG.md`, `README.md`, `docs/release/play-store-listing.md`

## Acceptance criteria
- [ ] Stale `"no INTERNET permission"` claim removed from `CHANGELOG.md`
- [ ] `play-store-listing.md` matches `docs/security/threat-model.md` (ML Kit `19.0.0` diagnostic disclosure, zero student accounts, zero board uploads)
