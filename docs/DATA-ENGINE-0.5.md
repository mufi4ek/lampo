# Lampo Data Engine 0.5 — source quality and regional expansion

## Observed live on 30 December 2026, Kyiv time
- Mykolaiv: official public API, permitted robots policy; the queue registry, half-hour registry and active schedule all answered HTTP 200. Parsed 384/576 half-hours across 12 queues, publication 21:11, no tomorrow publication. Missing half-hours remain unknown rather than assumed powered. The same owned adapter was checked through the live aiohttp probe and completed in about five seconds.
- Lviv: both public menu API endpoints answered HTTP 200; rawHtml and rawMobileHtml were empty. No schedule was published through these responses. The new parser deliberately requires a dated publication and explicit interval language. Nonempty live-format verification remains necessary.
- Chernivtsi: an exploratory HTTP check returned the current schedule HTML; offline parsing identified the date 30 December, reported as-of time 22:00, all 12 groups, 576 explicit half-hours. Both page variants contained today's date, not tomorrow. The robots URL returned HTML rather than a usable policy: the production adapter refuses to fetch under that condition. Existing fallback remains separate.
- Kyiv, Kyiv oblast, Odesa and Dnipro: official DTEK robots URL returned a challenge HTML or HTTP 403. The collector/probe declines to crawl; CEK shares the Dnipro host and policy result. Do not bypass access barriers or claim current direct schedules from these sources.

Operator directory: https://sies.gov.ua/zvernennya-gromadyan/najbilsh-zapituvana-informaciya/grafiki-vidklyuchen-elektropostachannya-operatoriv-sistem-rozpodilu
Public format references (not data providers): https://github.com/fastiuk/ukraine-energy-monitor/blob/main/docs/SOURCES.md

## Safety and quality
- Each registered source is bounded, policy-checked and limited to known endpoints. Mykolaiv caches only the validated queue and time-slot reference documents for one hour. No user addresses or account data.
- Regional polling has a 120-second total deadline and a small randomized initial/poll delay; candidates are reevaluated against the actual Kyiv date at commit time. Publication gaps do not trip transport breakers.
- Availability accounts for known half-hours, including partially known hours. Existing knownHoursToday counts fully known hours; additive knownHalfHoursToday/knownHalfHoursTomorrow/expectedHalfHoursPerDay count explicit half-hour cells.
- Parser state mappings are conservative. Unknown types, missing cells, missing dates or empty responses do not mean that power is on, scheduled off, or emergency mode is active.
- Lviv and Chernivtsi tomorrow data are optional, separately dated, and rejected when today's page is returned in its place. Lviv's nonempty format is not live-verified; Chernivtsi live production access is not yet approved by the automated policy gate.

## Replay and live checks
From server: python -m unittest discover -v
From server: python probe_data_engine.py mykolaiv-oe lviv-oe chernivtsi-oe
Use the existing "Lampo Data Engine server" workflow dispatch with live_probe enabled for read-only live quality monitoring; report contains metadata only, not full schedules or credentials. A source result "unavailable" is diagnostic, not proof of an outage. No deployment is performed.
