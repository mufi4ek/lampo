# Lampo Data Engine 0.17 — stable fallback while awaiting operator access

Scope: Kyiv city and Kyiv Oblast, development branch only. No new external data provider, application to DTEK, main merge or VPS deployment. Authorized partner feed and OVA notices remain disabled by default.

## Changes
- Cold-start preview: when there is no cached plan for today and no operational notice/watermark, a complete, explicitly dated Svіtlobot same-day snapshot can be displayed up to 48 hours after its source publication. The ordinary 24-hour freshness limit is unchanged. Older snapshots are rejected. The preview never sets a current mode or a successful checked timestamp; it is persisted as stale, without tomorrow and without any emergency claim. No existing same-day last-good snapshot can be replaced by this mechanism.
- An uninterrupted fresh source still takes precedence; when fresh data arrives, normal publication automatically replaces the stale preview. Missing/uncertain/denied upstream operational status does not get turned into a normal schedule.
- Short bounded recovery cadence for Kyiv and oblast on unsuccessful refresh: 60, 120, 240 seconds (plus jitter), then normal interval. Existing provider cooldowns and circuit breakers still apply.
- A collector timeout marks an unchanged last-good snapshot stale, not a newer snapshot published during that refresh.
- Fixed the 0.16 secret scan finding (a static source identifier assignment, not a credential). Removed the misleading assignment rather than suppressing scanning.

## Verification, 1 January 2027 Kyiv time
0.16 server and Development tests passed, secret scan failed with generic-api-key on the static `key=partner16.KEY` assignment. 0.17 local: 260 server tests, Python compilation, 12 PWA contract tests. New CI pending.

Actual read-only network check crossed the 20:25 city publication expiry: before expiry both regions usable; afterward the former strict fallback returned unavailable for Kyiv, while oblast remained usable. Repeated live checks with the new stale preview option:
- Kyiv 2880/2880 today as **stale**, three rounds (6.919, 3.443, 2.763 s). No fresh publication since 31 Dec 20:25 and no tomorrow graph at test time.
- Kyiv Oblast 576/576 today and 576/576 tomorrow, **current**, three rounds (5.035, 3.413, 2.765 s). Actual publication 1 Jan 19:26.
- Cold-start and recovery after an expired publication exercised in collector regression tests. Repeated live checks are not an uptime guarantee or a deployed production collector test.

Run the metadata-only test:
    cd server
    python probe_kyiv15.py --rounds 3 --interval 30 --allow-stale

Stale preview indicates dated plan information only, not actual household power availability or confirmation of the operating mode. Without a newer upstream publication the plan cannot become current. Production VPS is unchanged.
