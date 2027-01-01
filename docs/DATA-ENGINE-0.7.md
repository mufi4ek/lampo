# Lampo Data Engine 0.7 — operational transitions

Development branch only; no production deployment.

## Official operational source
DTEK's public official channel: https://t.me/s/dtek_ua. One bounded read shared for Kyiv city, Kyiv region, Dnipropetrovsk and Odesa, with 180-second success cache, 120-second failure cooldown and existing robots/backoff policy. No login, cookies fabricated by Lampo, or bypass.

The parser accepts only timestamped messages from the exact channel, not forwarded posts, unrelated text, future/old messages or unknown preview layouts. Conservative regional headline patterns allow explicit emergency/restoration notices; district-qualified statements can be marked uncertain but never assert a full-region emergency. The latest recognized publication is chosen independently per region. Unrecognized wording is not proof of normal operation. Telegram preview can omit older posts, and these limited patterns are not a comprehensive classifier.

## Collection
- A verified fresh emergency event can publish a notice-only snapshot before slow schedule requests.
- An official restoration/uncertain event is a persisted watermark; older schedule/notice publications cannot clear or replay it. Without a new usable schedule, the status is unknown, not an assertion that power is restored.
- If notice access fails, a cached emergency is not silently cleared by mirrors; a newer explicitly timestamped official schedule can supersede it. After expiry, confirmed mode becomes unknown.
- Source provenance, source post URL and publication timestamp are additive metadata. Existing schedule wire fields remain. No copied post body is published.
- Regional network collection has a 105-second soft budget inside the existing 120-second collector deadline, leaving time for fallback publication.
- Operator diagnostics include the new notice source; a successful read with no matching message is not a transport error.

## Verification
```sh
cd server
python -m unittest discover -v
python -m py_compile *.py
python probe_operational.py
```
The fixture tests use representative announcement formats and injected transport. Live probe from the development environment returned robots_http_403; the adapter respected that denial. Live read availability on production infrastructure is unverified. No claim that Kyiv schedules or live emergency reports are now available. The official channel is not a schedule feed.

Existing Beta clients still compare schedule publication timestamps. If a notice has an earlier publication timestamp than a locally cached schedule, the client may reject that transition; client-side event precedence needs a separate tested update. We do not falsify schedule publication timestamps to bypass this check.
