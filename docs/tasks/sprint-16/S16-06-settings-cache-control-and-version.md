# S16-06: `feature:settings` + `app/`: storage cache clear & version row

## Goal
Wire optional `PreviewCacheManager` and version label into `SettingsRoute`/`SettingsScreen`, displaying formatted dry-page cache size, `>= 48 dp` `"Clear preview cache"` button with polite confirmation, and app version row.

## Assigned role
A5 Feature builder

## Paths
- `feature/settings/`, `app/` (`ChalkmateNavHost.kt`, `MainActivity.kt` if needed)

## Acceptance criteria
- [ ] `"Clear preview cache"` disabled at `0 B`, clears only preview cache, and announces `"Preview cache cleared"`
- [ ] Version row reads real version/code with `buildConfig = false`
- [ ] Unit, Compose a11y, and light/dark Roborazzi tests pass
