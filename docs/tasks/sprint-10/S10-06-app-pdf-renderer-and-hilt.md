# S10-06: app: `AppPdfPageImporter` (`PdfRenderer`, `OpenDocument`) and Hilt bindings

## Goal
Implement `AppPdfPageImporter` using built-in `PdfRenderer` (strict `content://` + authority check, white canvas `<= 1600 x 900` PNG output, safe `finally` cleanup, handles corrupt/encrypted/empty PDFs), wire `OpenDocument("application/pdf")` in `ChalkmateNavHost`, and bind `PdfPageImporter` and singleton `InMemoryElementClipboard` in `AppModule`.

## Assigned role
A0 Architect (mandatory A9 review)

## Paths
- `app/`

## Acceptance criteria
- [ ] Zero new permissions; `AppManifestSecurityTest` passes
- [ ] Unit/instrumented tests cover valid PDF rendering, `> 20` page cap, invalid URI rejection, and corrupt PDF failure
- [ ] `:app:check :architecture-tests:test :app:checkReleaseNoInternetPermission :app:connectedDebugAndroidTest` pass
