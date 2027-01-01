# Lampo Data Engine 0.9 — regional expansion and map-ready coverage

Development branch only. No production deployment, Android release or website schedule publication.

## New owned sources

- Zaporizhzhia: https://www.zoe.com.ua/outage/ — read exact region-wide article titles, date, update clock and normalized interval rows. Latest post ID per day wins; no older replacement after a malformed latest article. Forecast and district-only headings are not treated as an entire-region update. Omitted groups in a successfully parsed complete outage list have no planned outage, following the documented source semantics. Unknown text and partial scope fail closed. Initial notices without publication time use stable first-observed time, not an invented operator timestamp.
- Poltava: https://www.poe.pl.ua/customs/newgpv-info.php — the official public schedule form reads a specified date (no addresses, accounts or authentication). The new 2027 layout has desktop/mobile grids; parse each cell's group, half-hour, state class and text. Require all 576 entries and identical grids. Require explicit target date and update timestamp; never use tomorrow's table as today's. A missing tomorrow schedule does not invalidate today. Exact endpoint and fixed form parameters only; existing robots, host delay, backoff, response cap and no redirects also apply to this read-only POST.
- Rivne: https://www.roe.vsei.ua/disconnections/ — validated subgroup header, dated rows, explicit intervals and update timestamp. Waiting, blank and ambiguous dash cells stay unknown. Only validated interval lists determine a plan, never physical power status.

Format discovery used publicly published operator pages and the existing dependency's source-format documentation (https://github.com/fastiuk/ukraine-energy-monitor/blob/main/docs/SOURCES.md). The implementations are Lampo-specific; no upstream parser code was copied.

## Live read-only probe, 1 January 2027, Kyiv local time

After implementing the parsers, probe_data_engine.py ran separately against each exact official source:

| Operator | Result | Today known half-hours | Publication | Elapsed |
|---|---|---:|---|---:|
| Zaporizhzhia | usable | 576/576 | 16:44 | 4495 ms |
| Poltava | usable | 576/576 | 16:32 | 4965 ms |
| Rivne | robots_http_503 | unverified | — | 8235 ms |

Tomorrow unavailable at the time of testing in both usable sources. Rivne parser is covered by synthetic tests, not verified live. The data supports operator schedule predictions, not household power state. No raw page, source credentials or addresses are stored in the repository. Kyiv/DTEK access remains unresolved.

## Map foundation

Existing authenticated catalog and local group export now include operator-level coverage and a coarse area index using ISO 3166-2 Ukrainian administrative-region identifiers. Kyiv city and Kyiv oblast are distinct; Dnipro and CEK remain separate operators linked to the same oblast. No polygons, household coordinates, grid infrastructure, address assignments or invented geographic operator coverage. Coverage availability is calculated from current schedule freshness/completeness, not from the existence of a parser. Area index is a join key for a future map, not a live outage map.

## Checks

    cd server
    python -m unittest discover -v
    python -m py_compile *.py
    python probe_data_engine.py zaporizhzhia-oe poltava-oe rivne-oe

170 local server tests, including 13 new cases; GitHub Actions verifies the same branch. Geographic boundaries, automatic parser repair, independent Kyiv source and complete nationwide coverage remain future work.
