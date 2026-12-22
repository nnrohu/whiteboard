# Security Policy

## Supported Versions

Chalkmate is currently in pre-1.0 development (`0.1.0`). Security fixes are applied to the latest commit on `main`.

| Version | Supported |
| --- | --- |
| `main` (`0.1.x` pre-release) | Yes |
| Older commits | No |

## Reporting a Vulnerability

**Please do not report security vulnerabilities through public GitHub issues or pull requests.**

Instead, submit a private report through GitHub Security Advisories:

- [Open a private security advisory](https://github.com/nnrohu/whiteboard/security/advisories/new)

Please include as much of the following as you can:

- A clear description of the vulnerability and its potential impact
- Affected module(s), files, or commit hash
- Steps to reproduce or a minimal proof of concept
- Any suggested remediation (optional)

The maintainer will review reports on a best-effort basis and coordinate disclosure and fixes privately via the advisory thread.

## Security Priorities & Scope

Chalkmate is built for teachers and classrooms. Areas of special concern include:

- **Offline-only guarantee:** The Android app must not request `android.permission.INTERNET` or send data off-device until an explicitly approved backend integration ships.
- **Local data & caches:** Room database integrity, DataStore preferences, and on-disk dry-page PNG caches (`cacheDir/dry_pages/`).
- **Secrets & student data:** Never commit API keys, signing credentials, or real student data to the repository.
- **Future AI gateway boundary:** Cloud AI requests must go through a backend gateway; the client app must never embed provider API keys.
- **Test/benchmark components:** Debug or benchmark-only providers (such as `BenchmarkSeedProvider`) must never leak into release manifests.

## Out of Scope

- Automated scanner noise without a concrete impact or reproduction path
- Vulnerabilities requiring physical unlocked access to a rooted device beyond normal Android security boundaries
