# S7-09: app: wire Photo Picker, asset store and image provider across renderers

## Goal
Wire `PickVisualMedia` (zero storage/network permissions), normalized PNG import (`<= 1600 x 900`), `LocalImageAssetStore` Hilt binding and image bitmap resolution into Board, Present, PDF and PNG.

## Assigned role
A0 Architect (mandatory A9 security review)

## Paths
- `app/src/main/`, `app/src/test/`, `app/src/androidTest/`, `app/README.md`

## Acceptance criteria
- [ ] Zero `INTERNET`, `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` permissions (`AppManifestSecurityTest` extended!)
- [ ] Normalizes picked images to `<= 1600 x 900` `ARGB_8888` PNG without retaining EXIF metadata
- [ ] `:app:check :architecture-tests:test :app:connectedDebugAndroidTest` pass
