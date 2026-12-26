# Google Play Internal Testing Submission Guide (`com.advik.whiteboard`)

Step-by-step checklist for uploading a signed Chalkmate release AAB (starting at `v0.13.0`, `versionCode = 12`) to Google Play Internal Testing. Every step below in Play Console requires the publisher account owner.

## 1. Prerequisites before creating the release

1. **Final branding icon match:** Shipped in `v0.12.0` (`S20-08`); upload [`chalkmate-icon-512.png`](chalkmate-icon-512.png) (matches `app/src/main/res/drawable/ic_launcher_*.xml` and legacy WebP mipmaps).
2. **Feature graphic:** Create a `1024 × 500` PNG/JPEG banner (no alpha).
3. **Screenshots:** Capture phone + 7-inch/10-inch tablet screenshots on real devices or matching emulators using the Roborazzi reference slots in [play-store-assets.md](play-store-assets.md).
4. **Public privacy policy URL:** Host the finalized policy from [play-store-listing.md](play-store-listing.md#3-privacy-policy-draft-host-at-public-https-url-before-play-submission) at a public HTTPS URL with a real publisher support email and effective date.
5. **Signed AAB:** Download `chalkmate-v0.13.0.aab` (and `SHA256SUMS-v0.13.0.txt`) from GitHub Releases and verify checksum (`shasum -a 256 -c SHA256SUMS-v0.13.0.txt`).

## 2. Play Console setup

1. Create app **Chalkmate** with package `com.advik.whiteboard` (matches `app/build.gradle.kts`).
2. **App integrity → Play App Signing:** opt in using the existing upload key alias (`nidhi`). Keep encrypted offline backups of the keystore and passwords.
3. **Policy → App content:**
   - **Privacy policy:** paste the public HTTPS URL.
   - **Ads:** No ads.
   - **Data safety:** copy exact answers from [play-store-listing.md](play-store-listing.md#2-exact-google-play-data-safety-answers) (solely ML Kit `19.0.0` `App info and performance → Diagnostics`, encrypted in transit, zero accounts, local deletion).
   - **Content rating (IARC):** target audience **Teachers / Adults** (not directed at children).
4. **Grow → Store presence → Main store listing:** paste short (`79 chars`) & full description, upload `512 × 512` icon, `1024 × 500` graphic, and phone/tablet screenshots.

## 3. Internal testing rollout

1. **Test and release → Testing → Internal testing → Create new release.**
2. Upload `chalkmate-v0.13.0.aab` (verify `versionCode = 12`, `minSdk = 24`, `targetSdk = 37`).
3. Upload the matching private R8 mapping artifact from the `release.yml` workflow run (`upload-r8-mapping`) so crash traces deobfuscate cleanly.
4. Add tester email list, roll out to Internal Testing, and run the **Pre-launch report** + manual walkthrough (`S12-09`–`S21-07`, `#63`).
5. Confirm airplane-mode launch, zero permission prompts, `Settings -> Test connection`, PDF/PNG/`.chalkmate` export/import, and TalkBack pass before promoting to Closed Testing or Production (see [play-v1-readiness-checklist.md](play-v1-readiness-checklist.md)).
