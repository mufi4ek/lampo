# Android 2.0.0-beta4 (199)
Candidate; do not merge or publish until CI and device verification pass.

- Manual schedule refresh: busy, actual remaining time, offline, success and failure feedback. Automatic refresh stays silent.
- Rate-limit responses use numeric Retry-After if supplied, otherwise a general retry-later message. Existing protections are unchanged.
- Calendar dates update only the detail panel; period duration is visible. Recent changes panel and day scale refined.
- Home tab presents saved addresses; cold launch opens pinned/saved address. Short first-run tour before the existing usage notice.
- Expanded ongoing notification shows time before state; preserves private lockscreen content.
- Background nearest-address notification selection is NOT implemented; no new location permission or server changes.

Verify local UI on physical Android devices (light/dark, large font, reduced motion, first install, address switching, offline, repeated refresh, notifications expanded and lock screen). For signed artifacts and supply-chain checks use the Android workflow. No VPS changes.
