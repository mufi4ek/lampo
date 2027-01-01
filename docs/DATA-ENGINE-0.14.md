# Lampo Data Engine 0.14 — Kyiv refresh reliability

Scope: Kyiv city and Kyiv Oblast, branch dev/data-engine-01. No new regions, no main merge or VPS deployment.

- Reserve one regional refresh lane for both Kyiv operators, with two separate lanes for other regions. The global maximum remains three simultaneous regional refreshes, not three HTTP requests.
- Bound the Kyiv official adapter attempts (25 s per Lampo adapter, 20 s per legacy operator adapter) within an overall 105 s refresh budget; leave up to 45 s for fallback. Other regions keep the existing 45 s per-adapter limit.
- Verify the index again after downloading uncached group files. On a concurrent version change retry the entire index/group operation once, reusing only exact-version cache matches. No automatic retry for denied/rate-limited requests.
- Honor Retry-After and shared Kyiv cooldown across the two raw GitHub delivery paths for HTTP 403/429/503. No evasion, no fake sessions. The bounded existing five-way download concurrency and strict publication-time validation remain.
- A newer third-party plan cannot cancel an official notice with unknown emergency scope. Keep last-good slots marked stale until an acceptable official result or official restoration.

## Verification (1 January 2027)

232 server unit tests, Python compilation, 11 PWA contract tests passed locally. Real read-only fallback test following the final changes: Kyiv city 2880/2880 half-hours (60 groups), 3.837 s; Kyiv Oblast 576/576 (12 subgroups), 5.889 s. Both today publications within the 24h threshold at probe time. No tomorrow publication. Source publication times respectively 31 Dec 20:25 and 1 Jan 11:21 Kyiv time. Timings are a single observed run, not guaranteed latency. Older city publication will expire without a source update. 
Previous 0.13 CI passed all three workflows; 0.14 CI pending at publication. Live fallback is CC BY 4.0 Svitlobot derived data, not independently proven first-party DTEK; production collector and address resolution still require deployed-environment verification. No operational claim about physical power availability.

Run: `cd server && python probe_kyiv13.py`.
