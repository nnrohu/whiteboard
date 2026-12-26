# Google Play Store Listing & Data Safety Draft (`v0.13.0`)

- **App name:** Chalkmate
- **Package name (`applicationId`):** `com.advik.whiteboard`
- **Target release:** `0.13.0` (`versionCode = 12`, `minSdk = 24`, `targetSdk = 37`)
- **Source of truth:** [docs/security/threat-model.md](../security/threat-model.md), [ADR 0015](../adr/0015-mlkit-digital-ink-and-network-allowlist.md), [ADR 0016](../adr/0016-mlkit-workmanager-transitive-permissions.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0018](../adr/0018-ai-group-undo-redo-and-attribution.md), [ADR 0019](../adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)

## 1. Store copy

### Short description (<= 80 chars)
`Offline classroom whiteboard for teachers: ink, equations, PDF notes & backups.` (79 chars)

### Full description
Chalkmate is a fast, distraction-free, offline-first whiteboard built for classroom teachers on Android phones and tablets.

**Write naturally & stay organized**
- Responsive pen, highlighter, and eraser with stylus-only palm rejection, thickness presets, light and dark classroom themes, and instant undo/redo.
- Multi-page boards with plain, ruled, grid, and dotted paper, page titles, drag-safe reordering, duplicate/clear page, and fast visual page jumping.
- Home library with board thumbnails, starter templates, search, sorting, custom tags, and one-tap board duplication.

**Rich teaching tools — 100% offline**
- Shapes (line, arrow, rectangle, ellipse, triangle) with optional fill and single-stroke Ink-to-Shape snapping.
- Typed text blocks (Print and Hand styles, including Devanagari/Hindi) and offline LaTeX equations with live preview and quick-insert chips.
- Insert images via the Android Photo Picker (zero storage permission, EXIF/GPS stripped automatically) with required screen-reader descriptions.
- Import PDFs (up to 20 pages), annotate on top, lasso-select to move, resize, rotate, reorder layers, copy/paste across pages, or convert handwritten English/Hindi notes to text after an optional one-time on-device model download.

**Present & share safely**
- Present mode with laser pointer, spotlight, screen curtain, quick markup, and a lesson timer.
- Export Notes PDFs (all pages or current page, optional board title header and page numbers), single-page PNG images, and `.chalkmate` ZIP backups.
- No sign-in required, no student accounts, no ads, and no OS cloud Auto Backup (`allowBackup="false"`).
- Optional **Autopilot** multi-page draft review UI (pre-configured with Chalkmate's HTTPS beta gateway in `v0.13.0` with **zero auto-send** on launch and a persistent **`Clear`** opt-out plus **`Test connection`** check in Settings; teachers pick quick starter prompts, review grouped per-page proposals with human-readable page labels, uncheck unwanted items, regenerate/retry, jump straight to newly created pages, see subtle `"AI"` badges on accepted items, and undo/redo entire AI batches in one tap; backend maths verification uses AST-whitelisted SymPy in `backend/tools/`).

## 2. Exact Google Play Data safety answers

Aligned strictly with [docs/security/threat-model.md](../security/threat-model.md) (update **before** shipping any cloud/AI feature or new SDK):

| Play Console question | Answer | Notes |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **Yes (collected only)** | Solely diagnostic SDK telemetry sent by Google ML Kit Digital Ink `19.0.0`. Chalkmate itself collects **zero** personal or lesson data. |
| **App info and performance -> Diagnostics** | **Collected: Yes · Shared: No** | Purpose: **App functionality / Analytics** (Google ML Kit Digital Ink SDK metrics: device model, OS version, app version, error codes, and model-download events). Ephemeral/required for SDK model delivery. |
| **Personal info / Location / Photos / Files / Audio / Messages / Contacts** | **Not collected, not shared** | Boards, strokes, text, equations, tags, imported PDFs, and Photo Picker images stay strictly on-device. |
| **Is data encrypted in transit?** | **Yes** | ML Kit model downloads, diagnostic metrics, and any configured Autopilot gateway calls enforce TLS/HTTPS. |
| **Do you provide a way for users to request data deletion?** | **Yes (local deletion)** | Zero accounts exist; teachers delete boards directly inside Chalkmate, or clear app storage / uninstall to remove all local data. |
| **Accounts required?** | **No** | Zero login or student accounts. |
| **Ads / Families / Kids policy** | **No ads; designed for teachers** | Do not target children directly in store metadata without reviewing Families policy separately. |

## 3. Privacy policy draft (host at public HTTPS URL before Play submission)

> **Chalkmate Privacy Policy (Draft — update contact email & effective date before publishing)**
>
> Chalkmate (`com.advik.whiteboard`) is a local-first whiteboard app for teachers. We do not require accounts, do not display ads, and do not upload your boards, handwriting strokes, text, equations, tags, images, or imported PDFs to our servers.
>
> - **Local storage:** All lesson content is stored privately on your device inside the app sandbox. Deleting a board removes its history, cached thumbnails, and unreferenced images. Uninstalling or clearing app storage deletes all local data.
> - **Photos & PDFs:** Images are selected via the Android Photo Picker (with EXIF/GPS metadata stripped when saved locally), and PDFs are opened read-only via the system document picker. Chalkmate requests zero storage, camera, microphone, or location permissions.
> - **Optional handwriting recognition:** If you choose to download an English or Hindi handwriting model in Settings, the app uses Google ML Kit Digital Ink (`19.0.0`) to download the language pack and run recognition strictly offline on your device. Google ML Kit collects diagnostic metrics (device model, OS version, app version, error codes, and model-download events) over HTTPS as described in Google's ML Kit terms and privacy documentation.
> - **Optional Autopilot:** Beta builds (`v0.13.0+`) pre-configure Chalkmate's HTTPS gateway (`https://3.6.120.164.sslip.io`), and teachers can override or tap **Clear** in Settings to stay strictly offline. Nothing is sent automatically on launch or drawing — requests occur only when you tap **Test connection** (health check only) or **Draft lesson**, sending only your typed prompt and a sanitized text/bounds summary of the active board (never raw image bytes, asset IDs, or EXIF metadata) over HTTPS to Chalkmate's gateway and Google Gemini to draft lesson suggestions for explicit review.
> - **Sharing & backups:** PDF, PNG, and `.chalkmate` backup exports are created on-device and shared only when you choose an external app via Android's share sheet. OS cloud Auto Backup is disabled (`allowBackup="false"`).
> - **Contact:** `_(replace with publisher support email)_`

## 4. Play Console store-asset checklist

- [ ] App icon: `512 × 512` PNG (32-bit, no transparency outside adaptive mask)
- [ ] Feature graphic: `1024 × 500` PNG/JPEG
- [ ] Phone screenshots (`2–8`, `16:9` or `9:16`): Board drawing, compact `"Insert"` menu, Equation dialog, Lasso/Arrange, Present mode, Share PDF options, Home library
- [ ] 7-inch & 10-inch tablet screenshots (`>= 1` each, landscape light + dark)
- [ ] Content rating questionnaire (IARC) + target audience (`Teachers / Adults`)
- [ ] Public HTTPS URL for the finalized privacy policy
- [ ] Closed testing / internal testing signed `chalkmate-v0.13.0.aab` upload (see [play-internal-testing-guide.md](play-internal-testing-guide.md) and [play-v1-readiness-checklist.md](play-v1-readiness-checklist.md))
