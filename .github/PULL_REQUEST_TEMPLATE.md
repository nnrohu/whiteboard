<!--
Title: single-scope Conventional Commit, e.g. feat(board): lasso select (no comma-separated scopes)
Keep it under ~400 changed non-generated lines and one concern. Never commit secrets, API keys or real student data.
Write "None" in a section rather than deleting headings (PR Hygiene checks them).
-->

## What changed
Closes # <!-- or "Sprint task: S<n>-<id>" for maintainer sprint PRs -->

## Architecture impact
<!-- Modules touched, new dependencies between modules, contract changes (with ADR link), new public API. -->

## References
<!-- Public official HTTPS doc pages, changelogs and release notes you used (never private kb:// URIs). Internal ADRs/specs may also be listed. -->
-

## Skills updated
<!-- Skills you updated to a newer version during this task, or "None (checked)". -->

## Dependency proposal
<!-- Only for a new library. Otherwise "None". -->
| Check | Result |
| --- | --- |
| Library and version | |
| Alternatives checked (Jetpack / Kotlin standard first) | |
| Licence (Apache-2.0, MIT or BSD) | |
| Last release (within 6 months) | |
| Adoption | |
| Min SDK / Kotlin / Compose compatible | |
| Open high-severity advisories | |
| APK size impact | |

## How I tested
<!-- Commands run (at least ./gradlew check), tests added, devices used. -->

## Screenshots
<!-- UI changes only: light and dark. -->

## Checklist
- [ ] `./gradlew check` passes locally
- [ ] Tests added (fakes from core:testing; a failing test first for bug fixes)
- [ ] Only paths my role owns in CODEOWNERS (or an issue opened for the owner)
- [ ] Docs updated (module README, AGENTS.md, glossary) if public API or rules changed
- [ ] No new warnings
