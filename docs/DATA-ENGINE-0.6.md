# Lampo Data Engine 0.6 — Adaptive Core

Development branch only. No production deployment or client release required.

## Collection and quality pipeline

1. Registry: exact approved direct/reference endpoints and operator identity.
2. Transport: robots policy, bounded responses, no redirects, per-host serialization, crawl delay and bounded backoff on 403/429/503. No fabricated cookies or access-control bypass.
3. Decoder: bounded JavaScript assignment scanner for known DTEK JSON variables; no script execution. Conflicting assignments, duplicate object keys and non-finite numbers are rejected. Presets are not actual outage schedules.
4. Validation: region, dates, groups, half-hour values and availability. A confirmed emergency is distinct from an absent schedule.
5. Selection: compare overlapping explicit half-hour values from the same publication version. Conflicting official versions are quarantined; a conflicting mirror cannot overwrite an official publication. Newer revisions may legitimately differ. Existing last-good cache rules still apply.
6. Publication: atomic current snapshot, additive quality diagnostics and stale fallback. A complete official schedule can receive an occasional mirror cross-check, within the refresh deadline.
7. History: local SQLite journal of accepted normalized schedule revisions, deduplicated. Retention 14 days, 96 entries per region, 1200 total, logical payload budget 24 MiB. No raw HTML, credentials, household addresses or tracking IDs. Database overhead is additional.

## Checks

```sh
cd server
python -m py_compile *.py
python -m unittest discover -v
python probe_data_engine.py kyiv kyiv-region mykolaiv-oe
```

The refresh integration tests substitute network, cache and publication functions; they do not deploy or boot the full production application. The network probe is read-only and reports collection outcomes, not guaranteed coverage.

Known limitations: direct Kyiv and Kyiv region DTEK sources may deny or fail robots requests. A denied host is not retried using another adapter. Official emergency messages need separate verified sources; missing schedule is not evidence of an emergency. Automatic adapter repair, full nationwide coverage and a location-to-group map are not yet implemented.
