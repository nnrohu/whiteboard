# Sprint 24 Review (`v0.16.0`, `versionCode = 15`)

- **Date:** `2026-12-29`
- **Branch base:** `main` (`bbf3a74`)
- **Contracts:** `canvas-ops` `1.6` (unchanged), `agent-tools` `1.1` (unchanged)
- **Room schema:** unchanged (zero migrations)
- **New Android dependencies:** none

## Shipped PRs (`S24-01`–`S24-11`)

| Task | PR | Summary |
| --- | --- | --- |
| `S24-01` | `#355` | Approved spec & task plan (`docs/specs/sprint-24-stem-library-and-geometry.md`) |
| `S24-02` | `#356` | Bounded `15 s` `/healthz` retry loop in `deploy-lightsail.sh` |
| `S24-03a` | `#357` | Parameter objects removing `LongParameterList` suppressions in `core:domain` |
| `S24-03b` | `#358` | Parameter objects removing `LongParameterList` suppressions in `core:ink` |
| `S24-04` | `#359` | Pure-Kotlin `SetSquarePreset`, `SetSquareState`, `SetSquareMath`, and `commitSetSquareTriangle` |
| `S24-05` | `#363` | `SetSquareOverlayMath`, `SetSquareOverlayRenderer`, and unit tests in `core:ink` |
| `S24-06` | `#366` | Wired `SET_SQUARE` end-to-end across `core:domain`, `core:ink`, `app`, and `feature:board` |
| `S24-07a` | `#360` | Pure-Kotlin `FlipAxis`, `canFlipSelection`, and `FlipSelectionUseCase` |
| `S24-07b` | `#365` | `Flip H` / `Flip V` controls in wide lasso bar and compact `Arrange` menu with disabled TalkBack reason |
| `S24-08` | `#361` | Offline 110-card `FormulaLibrary` (`47` Maths, `33` Physics, `30` Chemistry) |
| `S24-09` | `#367` | Searchable `FormulaLibraryDialog` from `EquationElementDialog` (`Insert formula` + non-auto-sending `Solve with SymPy` pre-fill) |
| `S24-10` | `#362` | Expanded `ClassroomDiagramKind` from 3 to 15 templates across `MATH`, `ORGANIZERS`, and `SCIENCE` |
| `S24-11` | `#364` | Categorized `ClassroomDiagramsDialog` launched via `"More diagrams…"` in `Shapes` menu |

## Release APK & Security Audit

- **Command:** `./gradlew --max-workers=1 :app:assembleRelease :app:checkReleaseAllowedPermissions :app:checkReleaseNoBenchmarkSeedProvider :app:lintDebug` — **passed**.
- **Artifact:** `app/build/outputs/apk/release/app-release.apk` — **`38,962,820 B` (`37.16 MiB`)**.
- **Merged `<uses-permission>` (exact 6 allow-listed under ADR 0015 & ADR 0016):** `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- **Manifest hardening:** `android:allowBackup="false"`, `networkSecurityConfig = []`, `usesCleartextTraffic = []`, `testpdfprovider = []`, `BenchmarkSeedProvider = []`.
- **DEX & APK contents:** `AIza = 0`, `GEMINI_API_KEY = 0`, `mpmath = 0`, `testpdfprovider = 0`, `BenchmarkSeedProvider = 0`, `.py`/SymPy archive entries = `0`. Two lowercase `sympy` byte matches in `classes2.dex` are strictly `FormulaCard.toString()` field names (`sympyExpression=`, `sympyOperation=`).

## 3-Target Instrumentation Matrix

Sequential `--max-workers=1` runs after merging all `S24-01`–`S24-11` PRs:

| Target | `:core:data` | `:core:ink` | `:core:recognition` | `:app` | `:e2e` (`OfflineV15StemLibraryAndSetSquareE2eTest`) |
| --- | --- | --- | --- | --- | --- |
| USB `SM-M526B` (`RFCR91BNLAF`, Android 13) | `16/16` | `49/49` | `1/1` | `18/18` | `1/1` |
| `Pixel_Tablet` (API 36) | `16/16` | `49/49` | `1/1` | `18/18` | `1/1` |
| `Api24_Tablet` (API 24) | `16/16` | `48/48` | `1/1` | `18/18` | `1/1` |

*(Zero failures, zero skips across all 3 targets. Only the new `OfflineV15StemLibraryAndSetSquareE2eTest` was executed in `:e2e`; the other 58 pre-existing `:e2e` tests were not re-run in this session.)*

## Manual / TalkBack Status

- **PENDING MANUAL** — see [S24-13-results.md](S24-13-results.md). Automated checks and instrumentation tests passed, and no manual/TalkBack observations were fabricated.
- Pre-existing unstaged edit in `backend/agent-gateway/.env.example` stayed untouched; Lightsail `sarkariai-*` services were not modified.
