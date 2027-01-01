# Lampo Data Engine 0.15 — Kyiv midnight and fallback selection

Scope: Kyiv and Kyiv Oblast. No main merge, VPS deployment or new regional adapters.

- When a validated network response crosses Kyiv midnight, discard the previous date and promote only the explicit, unexpired publication for the new date. Recompute the fact timestamp from the actual day's publication and recheck official operational notices. Never promote an observed or missing tomorrow.
- Prioritize an update just after midnight. On Monday accept an explicit Monday row in a previous-week export if still fresh; do not infer a Monday schedule from a weekly template.
- An expired, explicitly dated tomorrow must not veto a newer valid today. Fresh or undated known tomorrow remains protected.
- Evaluate the alternative licensed Kyiv dataset if the legacy mirror regresses cached publication or lacks full tomorrow. Apply validation, last-good preservation and conflict quarantine; do not merge intervals across mirrors. A rate-limited or emergency-uncertain legacy response still stops fallback.
- Add bounded repeated metadata-only probe with configurable rounds and interval.

## Verification (1 January 2027, Kyiv time)

Previous 0.14: all three CI workflows green. 0.15: 241 local server tests and Python compile, 11 PWA contract tests passed. Calendar regression tests include Sunday–Monday, successful promotion, missing/observed/stale tomorrow, stale-vs-fresh retention, actual collector function crossing midnight, and fallback selection.

Three actual read-only fallback rounds, 30 seconds between rounds, during implementation:
- Kyiv: all 2880/2880 half-hours today in all three rounds; 4.269 / 2.837 / 2.692 seconds. Tomorrow unavailable.
- Kyiv Oblast: 576/576 today and 576/576 tomorrow in all rounds; 6.356 / 2.882 / 2.666 seconds.
- Final separate run after the fallback-ranking changes: Kyiv 2880/2880 in 5.587 s; oblast 576/576 today and tomorrow in 3.679 s.
- Both source timestamps unchanged: Kyiv 31 Dec 20:25, oblast 1 Jan 19:26. The older city publication expires at 20:25 on 1 Jan if no newer data arrives. These are observed timings, not uptime guarantees.

Official probes: city DTEK robots_unavailable, oblast robots_disallowed_or_rate_limited, Telegram official channel robots_http_403. No bypass; direct operator acquisition is not proven. The operator's public guidance (https://grids.dtek.com/media-center/press/grafiki-vidklyuchen-de-znayti-ta-yak-koristuvatis/) recommends its website and official chatbots. No authorized public bulk API verified. Current fallback remains attributed CC BY 4.0 Svitlobot derived data; actual operational status cannot be independently inferred from schedules. No VPS environment or address end-to-end verification.

Run continued read-only probe:
    cd server
    python probe_kyiv15.py --rounds 12 --interval 300

A new workflow dispatch live probe runs three reads; the CI push tests do not call external providers. Production deployment and longer uptime testing remain separate.
