# Lampo Data Engine 0.12 — reliability and discovery

No main merge, VPS deployment or new Android build.

- Fix Development tests workflow, which failed on 0.11 because Pillow was missing. Both CI workflows now install Pillow; the dedicated engine workflow continues to install Tesseract too.
- Cache only successful Sumy OCR results by SHA-256 of freshly downloaded bytes, verified target day and group scope (8 entries). Always check transport and publication metadata before reuse. Failed images are never cached and raw PNGs are not retained.
- Reject conflicting duplicate post identity and dates found solely in hidden script/style/template content.
- Separate todayFreshness and tomorrowFreshness in the API, including Kyiv-midnight rollover and observed-day scope. A partial explicit publication map cannot masquerade as legacy shared metadata. Preserve old fact.update wire format for client compatibility; older clients may still conservatively label a valid rollover cache stale until the next accepted publication.
- Notify structural image changes through the existing monitor; missing OCR installation and robots denials are not schema errors.
- Parallelize read-only owned-source probes with at most 3 concurrent tasks.
- Add probe_discovery12.py, an allowlisted, metadata-only diagnostic for official public endpoints. Reachable page ≠ verified schedule; discovery never adds an active adapter.

## Live check (1 January 2027)

| Source | Result | Today slots |
|---|---|---:|
| Sumy | usable, 5.568 s | 576/576 |
| Zaporizhzhia | usable, 3.882 s | 576/576 |
| Poltava | usable, 3.891 s | 576/576 |

Tomorrow was unavailable at the time of those probes. These are group plans, not verified household power.

Exploration of official operator entrypoints (government directory: https://sies.gov.ua/zvernennya-gromadyan/najbilsh-zapituvana-informaciya/grafiki-vidklyuchen-elektropostachannya-operatoriv-sistemi-rozpodilu): Volyn website and iframe accessible, its data API policy unavailable; Zakarpattia, canonical Vinnytsia and Ternopil robots HTTP 403; Zhytomyr disallowed; Chernihiv robots HTTP 503; Kirovohrad address form accessible but no verified regional plan; Khmelnytskyi accessible list lacked current GPV. Volyn and Kirovohrad public Telegram previews were also denied. No access controls bypassed and no new production adapters activated.

## Verification

208 local server tests (13 additional cases), Python compile and 11 PWA tests. CI for this revision runs after push. Source availability is time-sensitive.

Run discovery independently of production:
    cd server
    python probe_discovery12.py
