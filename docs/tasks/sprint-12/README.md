# Sprint 12: On-device Handwriting-to-Text (`EN`/`HI`, `v0.4.0`)

Tasks for the approved spec [docs/specs/handwriting-recognition-v1.md](../specs/handwriting-recognition-v1.md) and
[ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md) (approved by the product owner on 2026-12-24).
Roles: A0, A1, A3, A5, A6, A7, A8, A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Guardrails & ports | [S12-01](S12-01-network-allowlist-and-adr-docs.md): `build-logic` + `app`: permission allow-list (`INTERNET`, `ACCESS_NETWORK_STATE`), `AppManifestSecurityTest`, ADR 0015 acceptance & docs | A0 / A9 | Spec + ADR 0015 + Dep Proposal approval |
| 1. Guardrails & ports | [S12-02](S12-02-designsystem-handwriting-icons.md): designsystem: `HandwritingToText` and model download/delete icons | A1 Design system | Spec approval |
| 1. Guardrails & ports | [S12-03](S12-03-domain-handwriting-ports.md): domain: `HandwritingLanguage`, `ModelState`, `StrokeRecognizer`, `HandwritingModelManager`, `RecognizeStrokesToTextUseCase`, `SessionSettings.handwritingLanguage` | A0 Architect | Spec approval |
| 2. Data, testing & SDK | [S12-04](S12-04-data-testing-handwriting.md): data/testing: persist `handwriting_language_v1` in `SettingsDataStore` + fakes/fixtures | A6 / A7 | S12-03 |
| 2. Data, testing & SDK | [S12-05](S12-05-recognition-mlkit-impl.md): recognition: `digital-ink-recognition:19.0.0`, `MlKitStrokeRecognizer`, `MlKitHandwritingModelManager`, manifest perms, Hilt bindings | A3 / A9 | S12-01, S12-03 |
| 3. Features | [S12-06](S12-06-settings-handwriting-models.md): settings: language selector, explicit `Download (~20 MB)` / `Delete` rows, privacy notice | A5 / A1 | S12-02, S12-03, S12-04 |
| 3. Features | [S12-07](S12-07-board-convert-to-text.md): board: `"Convert to text"` lasso action (pure-stroke selection, missing-model prompt -> Settings, atomic ADR 0008 replacement) | A5 / A1 | S12-02, S12-03, S12-04, S12-05 |
| 4. Security & QA | [S12-08](S12-08-e2e-security-matrix-and-review.md): `HandwritingE2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet`, APK/16 KB audit, **PR `#226` A9 review**, Data safety draft & review | A7 / A9 | S12-06, S12-07 |
| 4. Manual QA | [S12-09](S12-09-manual-talkback-checklist.md): manual TalkBack + real EN/HI handwriting & post-download offline checklist (`PENDING MANUAL`) | A7 QA (manual) | S12-08 |
| 5. Release | [S12-10](S12-10-release-v0-4-0.md): bump to `v0.4.0` (`versionCode = 3`) and publish signed GitHub release (Sprint 11 + Sprint 12) | A8 DevOps | S12-08, S12-09 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| HR0 / S1 | [Permission allow-list & `core:recognition` isolation](../specs/handwriting-recognition-v1.md#guardrails--recognition-core-s1-hr0) | S12-01, S12-05, S12-08 |
| HR1 | [Settings language picker, model management & privacy notice](../specs/handwriting-recognition-v1.md#settings-screen-featuresettings) | S12-02, S12-03, S12-04, S12-05, S12-06, S12-08, S12-09 |
| HR2 | [Board lasso `"Convert to text"` & atomic ADR 0008 undo](../specs/handwriting-recognition-v1.md#board-screen-featureboard) | S12-02, S12-03, S12-04, S12-05, S12-07, S12-08, S12-09 |
| X1 | [48 dp targets, TalkBack, light/dark screenshots + a11y](../specs/handwriting-recognition-v1.md#settings--board-flows-hr1-hr2-x1) | S12-02, S12-06, S12-07, S12-09 |
| V1 / RB2 | [E2E, benchmarks, API 24/36, PR `#226` A9 review, `v0.4.0` release](../specs/handwriting-recognition-v1.md#verification--release-v1-rb2) | S12-08, S12-09, S12-10 |

## Rules

- **Zero `canvas-ops` contract bump** (stays `1.6`); **zero Room schema migrations**.
- **Only** `com.google.mlkit:digital-ink-recognition:19.0.0` is proposed (`A0` + `A9` + PO approval required).
- Release manifest allows **only** `INTERNET`, `ACCESS_NETWORK_STATE`, and `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- Every PR verified with CI green before squash-merge; `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S12-08`.
- `#63` remains separate and open.
