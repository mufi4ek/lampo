# Lampo Data Engine 0.16 — direct operator exchange

## Verified access state, 1 January 2027
- Kyiv city DTEK robots.txt returned an HTML protection response (not a valid crawler policy).
- Kyiv Oblast DTEK robots.txt explicitly excludes ordinary bots (User-agent: * / Disallow: /).
- The official DTEK Telegram preview remains unavailable to the automatic HTTP reader.
- Kyiv OVA publishes a real RSS feed, explicitly advertised on https://koda.gov.ua/. Read-only tests returned valid RSS with current articles; no recent recognized operational event. The energy-category feed is reachable too but less timely. No full group schedule was found in either. Official OVA guidance points to the DTEK site and chatbots for detailed schedules.
- Kyiv Digital officially synchronizes DTEK data but we have not verified an authorized bulk interface.
- The licensed fallback remains working: city 2880/2880 today; oblast 576/576 today and tomorrow. City publication 31 Dec 20:25, oblast 1 Jan 19:26; city will expire if no new publication arrives by 20:25.

## Operator-approved exchange (disabled until authorization)
The new Lampo-owned adapter `partner16.py` accepts an agreed HTTPS JSON export, not a guessed DTEK endpoint. It is attempted before web adapters, subject to the same validation, operational watermark, ranking, and time budgets. A configured administrator is attesting that the endpoint and use have been authorized by the operator; the software does not itself prove contractual authorization. If DTEK supplies a different schema, adapt the decoder after reviewing their documentation.

Configure only after DTEK provides an endpoint and permission. For city:
- LAMPO_DTEK_KYIV_AUTHORIZED=1
- LAMPO_DTEK_KYIV_URL=<operator-provided HTTPS URL>
- LAMPO_DTEK_KYIV_TOKEN=<optional authorized bearer credential>

For oblast use LAMPO_DTEK_KYIV_REGION_AUTHORIZED, _URL, _TOKEN. Store credentials in a restricted server environment, never Git or chat. The adapter does not follow redirects, query credentials are rejected, response size capped, HTTP cooldowns honored. No user address records or cookies.

Proposed schema to agree with the provider (not an assertion about an existing DTEK API):
```json
{
  "schema": "lampo-official-schedule-v1",
  "region": "kyiv-region",
  "timezone": "Europe/Kyiv",
  "mode": "scheduled",
  "days": [
    {"date": "YYYY-MM-DD", "publishedAt": "ISO-8601 with timezone",
     "groups": {"1.1": "48 half-hour digits"}}
  ]
}
```
All registered groups required for each day (60 city, 12 oblast); example above is illustrative, not a complete valid snapshot. Digits 1 = planned power, 2 = planned outage, 3 = uncertain/possible. Explicit date and publication timestamp required; never manufacture missing data. Emergency mode instead requires scope=region and a recent publishedAt, no schedule rows; a local fault is not a region-wide emergency.

## Official OVA notice bridge
`koda16.py` reads only the advertised RSS from the OVA site, applies strict title recognition, publication freshness, region, source ID and canonical article GUID. General news, explanatory articles, local failures and old headlines do not imply emergency. OVA is supplemental, not an operator schedule or a complete alert stream. Server and Android/PWA support the new notice provenance and timestamp tie rules. Enable LAMPO_KODA_NOTICES=1 only after the updated clients have been rolled out (older clients reject the new event source). Default off to preserve existing app compatibility.

## Authorization request (not sent)
City: kem@dtek.com (official contact section https://www.dtek-kem.com.ua/ua).
Oblast: krem@dtek.com (official published operator document).
Suggested subject: Запит на погоджений доступ до графіків відключень для застосунку «ЛампоСвіт».

Добрий день! Розробляю застосунок «ЛампоСвіт» (https://lampo-svit.pp.ua), який допомагає мешканцям орієнтуватися у графіках відключень електроенергії. Просимо повідомити, чи доступний погоджений API, файл JSON/CSV або інший машинозчитуваний канал для отримання актуальних графіків за групами для Києва та Київської області, із датою публікації та інформацією про застосування або скасування екстрених відключень. Готові дотримуватися встановлених правил, частоти запитів і вимог до зазначення джерела. Персональні дані споживачів не потрібні. Якщо такого каналу немає, чи можливо погодити автоматизований обмін даними? Дякую!

## Verification
0.15 CI: all three workflows green. 0.16: local Python compile, 251 server tests and 12 PWA contract tests. Android tests added; full Gradle CI pending. Real network OVA RSS and both fallback regions tested. Operator exchange transport/parser and collector scenarios tested with synthetic data only; no real authorized endpoint is configured or verified. No main merge, no VPS changes. No direct DTEK availability guarantee.
