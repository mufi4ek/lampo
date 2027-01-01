# Lampo Data Engine 0.8 — client event ordering and schema diagnostics

Development branch, no production deployment or store release.

- Android and PWA distinguish the operational event watermark from the schedule publication timestamp. A verified newer event can enter the cache even when the previous schedule has a later publication time. Region, exact source ID, post URL, date, scope and event type are validated. For emergency, the official suspension metadata must match. The same event still uses publication ordering; a superseding official publication cannot be reversed by replay of the same event. Missing event metadata after an accepted event is rejected conservatively; server-side cache rollback/reset may require recovery of the watermark rather than silently dropping it.
- Android applies one ordering rule at network, background preferences, foreground preferences and multi-address refresh. Compact cache preserves the event field. PWA uses the same ordering principle and updates its service-worker shell cache version.
- Operator diagnostics count consecutive explicit structural failures in SQLite (backward-compatible column migration). Three structural failures mark a *suspected* format change. Success or non-structural errors reset the streak. Policy failures, timeouts and absent schedules do not imply a format change. This is detection, not automatic parser repair. The dashboard/JSON show the new diagnostics.
- Telegram preview layout rejection is now classified separately from transport errors. No changes to source access policy, no automatic evasion.

Verification: server unittest suite and PWA Node contract suite, plus five Android Robolectric regression tests (GitHub Actions required for compilation and execution; local environment lacks Android build tooling). Version 0.7's live-source availability limitation remains: a 403 at robots policy is respected; no live DTEK coverage asserted.
