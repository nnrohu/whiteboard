# Chalkmate Threat Model (MASVS & DPDP Baseline)

- **Applies to:** `v0.9.0` (`applicationId = com.advik.whiteboard`, `minSdk = 24`)
- **Owner:** A9 Security and privacy reviewer
- **Last reviewed:** `2026-12-25` (`S14-03`, `S16-03`, `S17-07`, `SEC1`, `DOC2`)
- **Related ADRs:** [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md), [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md)

## 1. Product posture & assets

Chalkmate is a local-first Android whiteboard for classroom teachers with **zero user accounts, zero student rosters, zero cloud board sync, and zero ad/crash SDKs**. Default builds ship with `GatewayConfig(baseUrl = null)` so offline classrooms never contact the Autopilot gateway. When a gateway URL is explicitly configured (ADR 0017), optional Autopilot drafts run exclusively through `backend/agent-gateway/` (Google Gemini behind `LlmProvider`, short-lived beta JWT, `$1.00/device/UTC day` cap) with zero API keys inside the APK.

| Asset | Sensitivity | Storage location |
| --- | --- | --- |
| Board op logs (`CanvasOp`, titles, text, equations, strokes) | Medium (teacher lesson content; may hold notes entered in class) | App-private Room database (`core:data`) |
| Board images (PNG) | Medium (photos selected via Photo Picker or imported PDF slides) | App-private `filesDir` via `FileLocalImageAssetStore` (`<= 16 MiB` PNG, EXIF/GPS stripped) |
| Home tags & preferences (`SessionSettings`) | Low | App-private DataStore (`SettingsDataStore`) |
| Dry-page PNG cache / Home, Board & Present thumbnails | Low | App-private `cacheDir/dry_pages/<board_hash>/pg_<16-hex>_rev_*.png` (opaque hashed folders & per-page prefixes; cleared on `onTrimMemory`, board delete, and `Settings -> Clear preview cache` via `PreviewCacheManager`) |
| Exported PDFs, PNGs, `.chalkmate` ZIPs | Medium (temporarily shared via `ACTION_SEND`) | App-private `cacheDir/exports/` (SHA-256 filenames; stale files pruned; scoped `<cache-path name="exports" path="exports/" />`) |
| Optional EN/HI ML Kit Digital Ink packs (`~20 MB` each) | Low (public pretrained models) | ML Kit / Play services managed storage (downloaded **only** after explicit teacher tap) |
| Anonymous gateway device ID & short-lived beta JWT | Medium (rate-limit/quota bearer credential) | App-private DataStore encrypted via Android Keystore AES-256-GCM (`KeystoreTokenStore`, zero deprecated `EncryptedSharedPreferences`) |
| `GEMINI_API_KEY` & `JWT_SECRET` | Critical | Server-side environment variables in `backend/agent-gateway/` **only** (never in repo, APK, or client preferences) |
| Release signing keystore | Critical | Stored **outside** repo; decoded into `$RUNNER_TEMP/upload.jks` only during `release.yml` and deleted with `if: always()` |

## 2. Trust boundaries

1. **Teacher / Device OS -> App UI:** Intents, touch/stylus input, Activity Result pickers (`PickVisualMedia`, `OpenDocument`).
2. **External files / ContentProviders -> App importers:** untrusted `.chalkmate` ZIP archives (`ZipBoardBackupService`) and untrusted `content://` PDFs (`AppPdfPageImporter`) or images (`LocalImageNormalizer`).
3. **App -> Other apps (share chooser):** read-only `FileProvider` `content://` URIs handed to user-chosen share targets.
4. **Device -> Google ML Kit servers:** optional explicit model-pack downloads and ML Kit SDK diagnostic metrics (`INTERNET`, `ACCESS_NETWORK_STATE`).
5. **Device -> `backend/agent-gateway` -> Google Gemini (`ADR 0003`, `ADR 0017`):** optional Autopilot requests over HTTPS (debug loopback `localhost`/`127.0.0.1`/`10.0.2.2` only when explicitly enabled), carrying sanitized text/structure snapshots (zero raw image bytes, asset IDs, or EXIF) and short-lived HS256 beta JWTs.
6. **Repo / CI -> Release artifacts:** signing secrets, R8 full-mode shrinking, manifest allow-list checks, Python gateway CI checks (`ruff`, `mypy`, `pytest`).

## 3. Threats, mitigations & residual risks

| ID | Threat / MASVS area | Mitigation in code | Residual risk / notes |
| --- | --- | --- | --- |
| T1 | **Over-privileged manifest / silent data exfiltration** (MASVS-PLATFORM, MASVS-PRIVACY) | `app:checkReleaseAllowedPermissions` and `AppManifestSecurityTest` enforce exact 6 allow-listed permissions (`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`). Zero storage, camera, mic, or location permissions. | ML Kit `19.0.0` sends SDK diagnostic metrics (device, OS, app version, errors, model-download events); disclosed in Settings, `About and privacy`, and [teacher-beta-checklist.md](../release/teacher-beta-checklist.md). |
| T2 | **Malicious `.chalkmate` ZIP (zip-slip, zip bomb, spoofed manifest/assets, bad ops)** (MASVS-STORAGE, MASVS-CODE) | `BoardBackupHelpers.kt`: rejects unsafe paths (`..`, `.`, leading `/`, `\`, `:`, `\u0000`), caps entries (`200`), total uncompressed bytes (`50 MiB`), per-asset bytes (`16 MiB`), manifest bytes (`4,096`), ops count (`50,000`), verifies PNG magic signature (`89 50 4E 47 ...`), validates strict `kotlinx.serialization` `BackupManifest` (`ignoreUnknownKeys = false`, `v1` forbids tags, `v2` validates `1..5` normalized tags via `BoardTags`), decodes every op via `CanvasOpJson`, and remaps all IDs cleanly before importing as a new board. | Imported text/equation content is rendered via native `StaticLayout` (no WebView / HTML execution). |
| T3 | **Untrusted / hostile PDF import or self-`FileProvider` loop** (MASVS-PLATFORM) | `AppPdfPageImporter`: uses `OpenDocument` (`application/pdf`), rejects non-`content://`, blank authority, and own `${packageName}.fileprovider` authority (case-insensitive, `PI2`), opens read-only `ParcelFileDescriptor("r")`, caps at `20` pages, streams 1 `<= 1600×900` PNG (`<= 16 MiB`) at a time, closes native handles in `use`/`finally`, rethrows `CancellationException`. | Android's system `PdfRenderer` parses PDFs inside the app process; keep OS security patches current. |
| T4 | **Image EXIF/GPS metadata leakage or oversized decode OOM** (MASVS-PRIVACY, MASVS-CODE) | `LocalImageNormalizer` uses `PickVisualMedia(ImageOnly)`, rejects non-`content://`, applies EXIF orientation, samples down to `<= 1600×900`, redraws onto a fresh `ARGB_8888` bitmap, and re-encodes PNG so EXIF/GPS metadata never survives. | None beyond platform bitmap decoders. |
| T5 | **Board data injection / corruption across UI or AI** (MASVS-CODE) | `ADR 0002` + `ADR 0018`: every mutation is a validated `CanvasOp` (`contracts/canvas-ops.schema.json` `1.6`) through `OpLogWriter` and `UndoRedoHistory.validateAppendAll`. Corrupt logs fail closed (`CorruptOpLogException`) and disable export/mutation. Accepted `Author.Ai(runId)` element runs share a `groupId` (`1.1`) and are undoable/redoable by the teacher in one step (`Author.System` stays non-undoable; non-teacher ops reject `revertsOpId`). | None. |
| T11 | **Prompt injection, malicious AI tool calls, quota abuse, or plaintext token theft** (MASVS-NETWORK, MASVS-STORAGE, MASVS-CODE) | `ADR 0003` + `ADR 0017` + `ADR 0018`: `core:network` enforces HTTPS outside explicit debug loopback (`GatewayLoopbackPolicy` bound strictly to `ApplicationInfo.FLAG_DEBUGGABLE`, never `true` in release; debug `network_security_config.xml` permits cleartext only for `localhost`/`127.0.0.1`/`10.0.2.2`), rejects embedded credentials/queries/fragments, encrypts JWTs via `AndroidKeyStore` AES-GCM + DataStore, clears cached JWTs on endpoint change/clear, and maps `401`/`413`/`429`. `backend/agent-gateway` authenticates with short-lived HS256 JWTs, persists per-device rate limits and `$1.00/day` UTC cost caps in SQLite WAL (`GATEWAY_STATE_DB`), emits structured JSON logs with hashed `device_id_hash` (never prompts/snapshots/tokens/keys), disables Gemini automatic function calling, and validates every tool call against `contracts/agent-tools.schema.json` Draft 2020-12 (`unevaluatedProperties: false`, zero destructive tools, `1600×900` bounds, design-token colors). `core:ai` re-validates every incoming `tool_call` and fails closed on violations. Zero raw image bytes, asset IDs, or API keys leave the device or ship in the APK. | Live Cloud Run deployment requires distributed rate-limit/cost storage and TLS ingress before public rollout. |
| T6 | **Export file exposure / raw ID leakage** (MASVS-STORAGE, MASVS-PLATFORM) | `FileProvider` is non-exported and restricted strictly to `<cache-path name="exports" path="exports/" />`. Exported filenames use SHA-256 prefixes (no raw board titles or IDs). `ACTION_SEND` grants temporary `FLAG_GRANT_READ_URI_PERMISSION` only. | Shared copies leave Chalkmate's control once handed to the teacher's chosen external app. |
| T7 | **Test/benchmark component leakage into release** (MASVS-RESILIENCE) | `BenchmarkSeedProvider` lives only in `app/src/benchmark/` and `checkReleaseNoBenchmarkSeedProvider` fails CI/release on any leak. `TestPdfFileProvider` (`exported="false"`) lives only in `app/src/debug/`; verified absent from merged release manifest. | None. |
| T8 | **Supply-chain / outdated dependency risk** (MASVS-CODE) | Versions pinned solely in `gradle/libs.versions.toml`; `AGENTS.md` enforces Apache-2.0/MIT/BSD licence review, recent release checks, and A0/A9 approval. | ML Kit `19.0.0` carries a PO-approved maintenance-age waiver (Aug 2025 release); monitor for updates. |
| T9 | **Secret leakage / signing compromise** (MASVS-STORAGE) | Zero API keys in app or repo; `.gitignore` excludes `*.jks`, `*.keystore`, `keystore.properties`, `secrets.properties`, `*.apk`, `*.aab`; `release.yml` decodes keystore ephemerally and deletes it with `if: always()`. | Physical/encrypted offline backup of upload keystore remains product owner's responsibility. |
| T10 | **Silent OS cloud backup of local lesson data** (MASVS-STORAGE, DPDP) | `S16-04` sets `android:allowBackup="false"` in `AndroidManifest.xml` and replaces template `TODO`s in `data_extraction_rules.xml` and `backup_rules.xml` with explicit exclude rules across all domains, so lesson data leaves the device only via explicit teacher `.chalkmate` export. | Teachers switching devices export/import `.chalkmate` backups manually. |

## 4. DPDP Act 2023 & Google Play Data safety posture

- **No student accounts, no names, no profiles, no location, no contacts, no audio/camera.**
- **Processing locality:** boards, strokes, equations, tags, images, PDF imports, and handwriting recognition inference stay strictly **on-device**. In default unconfigured builds (`gateway_base_url = null`), Autopilot sends **no** data. When a teacher configures a gateway URL in Settings and explicitly taps **Draft lesson**, only the typed prompt and a sanitized text/bounds snapshot (zero raw image bytes, asset IDs, or EXIF) are sent over HTTPS to Chalkmate's gateway and Google Gemini. Accepted AI elements carry a visible `"AI"` attribution badge derived from `CanvasOp.author`.
- **Third-party SDK disclosure:** Google ML Kit Digital Ink `19.0.0` transmits diagnostic/performance telemetry (`device`, `OS`, `app version`, `error codes`, `model-download events`) to Google. Play Console Data safety form must declare this under **App info and performance → Diagnostics**.
- **Data deletion:** deleting a board removes its op log, hashed dry-page thumbnail cache, and unreferenced image assets (protecting assets still referenced by duplicated boards). Clearing app storage or uninstalling deletes all local data.

## 5. Future triggers requiring threat-model update

Update this document (and run A9 review) before shipping:
- Public cloud deployment of `backend/agent-gateway/` (TLS ingress, persistent distributed rate-limit/cost store, secret rotation)
- Any new permission, exported component, or third-party SDK
- Any change to `.chalkmate` backup schema beyond `v2`, `contracts/canvas-ops.schema.json`, or `contracts/agent-tools.schema.json`
