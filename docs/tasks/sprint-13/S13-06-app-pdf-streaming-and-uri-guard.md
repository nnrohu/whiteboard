# S13-06: app: stream PDF pages one at a time and reject self `FileProvider` authority

## Goal
Close both low-severity PR `#226` A9 hardening findings: implement `PdfPageStreamImporter` in `AppPdfPageImporter` (writing and releasing each page PNG before rendering the next) and reject Chalkmate's own `FileProvider` authority (`${context.packageName}.fileprovider`) via `isAllowedExternalPdfUri`.

## Assigned role
A9 Security reviewer / A6 Data & sync

## Paths
- `app/src/main/kotlin/com/chalkmate/app/pdf/`, `app/src/main/kotlin/com/chalkmate/app/di/`, `app/src/test/`, `app/src/androidTest/`

## Acceptance criteria
- [ ] Only 1 rendered page bitmap/PNG byte array is held in memory at a time during multi-page import
- [ ] Production URI validator rejects `file://`, blank authority, and own `FileProvider` authority
- [ ] Unit + instrumented tests and `./gradlew :app:check :architecture-tests:test` pass
