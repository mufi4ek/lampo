# Lampo Data Engine 0.13 — Kyiv priority

Kyiv city and Kyiv Oblast only. No new other-region adapters, main merge, VPS deployment or app build.

## Why the existing mirror failed

On 1 January 2027 the existing outage-data-ua public JSON contained 60 city groups and 12 oblast subgroups, but both had null fact.update and meta.fallback=true. Its documentation says lastUpdated is the successful processing time, not necessarily source publication. Lampo still refuses to manufacture a publication timestamp from lastUpdated. The upstream fallback producer is not identified in the JSON.

## Licensed alternate schedule dataset

https://github.com/Svitlobot-official/timetables is explicitly available under CC BY 4.0; attribution is included in the API source label and structured sourceAttribution. Source terms: https://svitlobot.in.ua/api. Only the published GitHub timetable files are requested, never the restricted map API. The dataset documents outage-data-ua as the DTEK upstream, so it is an alternate format and delivery path, NOT an independent second operator source. The upstream's current fallback producer is not independently proven; no direct YASNO endpoint is called, and explicitly identified YASNO provenance is rejected. No claim is made that upstream intermediaries never use YASNO.

The collector prefers validated direct DTEK/official results, then its existing usable complete legacy mirror; when that mirror fails or is partial, Lampo reads the licensed dataset. Strictly validates region, group registry, current week, exact file/version, source_updated_at, all 24 hourly states and independently represented outage intervals. Requires all 60/12 groups for today; incomplete tomorrow omitted. Source timestamp uses the oldest group source timestamp, not the download time. Unchanged group files cached by exact index version and target date. At most five concurrent raw requests; per-file limits and no redirects. No addresses, maps or ad text collected.

An official emergency notice or unresolved transition blocks the mirror. If the existing mirror explicitly signals emergency/partial/disruption or uncertain emergency state, do not fall through to an otherwise normal-looking timetable. Third-party plans are not evidence of actual physical power or official normal operating status. A stale publication is rejected.

## Verification

Local live direct dataset probe: Kyiv city 2880/2880, Kyiv Oblast 576/576; oldest source timestamps respectively 31 Dec 20:25 and 1 Jan 11:21 Kyiv time. Tomorrow not published at that probe. City publication was close to the 24h expiry threshold; it will not remain 'current' indefinitely without a newer source timestamp.

222 server unit tests (14 additional), Python compile, 11 PWA tests. CI 0.12 all three jobs green. New CI checks pending.

Run metadata-only actual fallback route:
    cd server
    python probe_kyiv13.py

The production collector is not running in this workspace because the external ua_outages runtime package is unavailable locally. End-to-end network fallback and structural validation are tested; the VPS has not been modified.
