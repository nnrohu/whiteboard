# S14-03: Security threat model (`docs/security/threat-model.md`)

## Goal
Create `docs/security/threat-model.md` covering the shipped `v0.5.0`/`v0.6.0` trust boundaries, ML Kit `19.0.0` (`ADR 0015`/`0016`), `v1`/`v2` backup validation, streaming PDF import + self-`FileProvider` rejection, EXIF-stripped image store, and DPDP/Play Data safety alignment.

## Assigned role
A9 Security reviewer

## Paths
- `docs/security/threat-model.md`

## Acceptance criteria
- [ ] Every threat has concrete mitigation linked to real code/ADRs and honest residual risk notes
- [ ] Matches exact 6 allow-listed release permissions and zero-account privacy posture
