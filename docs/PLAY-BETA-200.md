# Android 2.0.0-beta5 (200)
Candidate. No merge, publish or VPS deployment.

- Tall bottom sheets expand as a window on first upward swipe before content scrolls. Check on device with keyboard, gesture navigation, large fonts.
- Single complete cancellation uses the cancellation setting/channel, preserving the snapshot event key for push/local deduplication. Tomorrow messages include known on/off totals, unknown/possible time and up to three outage ranges. Mixed revisions remain combined. Operator notices are not inferred causes.
- Server source migration: for non-DTEK regions prefer the existing direct operator adapter only if the current day covers configured groups with known slots. Use existing mirrors if coverage is incomplete; keep DTEK mirror-first pending group mapping verification. The direct adapter still uses ua_outages; not a first-party parser yet. Device-side fallback remains for reliability.
- Server source and notification changes require later deployment by the maintainer. Existing FCM payloads remain accepted; old server may still deliver short tomorrow notifications.
- Nearest-address background selection is still pending. No new location permissions.
- Next: build first-party adapters per operator from verified official endpoints, compare against current feed in shadow mode, record parity and timestamps, then retire mirrors per operator. Do not bypass access restrictions or invent schedules.
