# ЛампоСвіт API 1.5.1 · build 116

Пакет містить тільки вихідний код сервера, requirements.txt і тести. Не містить
конфігурації VPS, токенів, ключів Firebase, SQLite чи кешу користувачів.

## Оновлення існуючого сервера
1. Знайдіть існуючий systemd unit і його WorkingDirectory / ExecStart
   (`systemctl list-units --type=service | grep -Ei 'lampo|lampa'`, потім
   `systemctl cat <service>`). Не замінюйте unit та EnvironmentFile.
2. Розпакуйте архів в окремий каталог. У ньому виконайте наявним Python/venv:
   `python -m py_compile api.py reports.py access.py push.py reliability.py`
   і `python -m unittest test_reports test_release075 test_normalize test_feeds test_reliability test_push085`.
   Якщо бракує залежностей, встановіть requirements.txt у наявний venv.
3. Зупиніть лише знайдений сервіс. Зробіть резервну копію його поточного
   коду і каталогу LAMPA_CACHE (типово /var/lib/lampa), включно з SQLite.
4. Скопіюйте файли .py та requirements.txt у існуючу робочу директорію сервера,
   зберігаючи власника/права; не видаляйте решту каталогу. Не копіюйте архів
   поверх кешу або venv. Не змінюйте reverse proxy, ключі та порт.
5. Запустіть той самий systemd unit. Перевірте `systemctl status <service>`,
   `journalctl -u <service> -n 50 --no-pager` і
   `curl -fsS https://api.lampo.pp.ua/health`. Очікується apiVersion 1.5.1.
6. При помилці зупиніть сервіс і відновіть резервну копію коду, за необхідності
   бази (лише після зупинки сервісу), запустіть попередню версію.

Нові поля /reports: trust, myUpdated, discrepancy, epoch.
POST /house: тільки приватний випадковий код; немає публічного каталогу будинків,
точної адреси або списку учасників. Після запуску перевірте App Check, ліміти,
FCM, повідомлення про розбіжність та видалення голосу. Схема reports.sqlite3
сумісна з попередньою версією; houses.sqlite3 створюється автоматично.
Без реальної перевірки VPS не вважайте серверний реліз прийнятим.

## Weather settlement catalog (1.5.1)
Import the country dump and official admin names once after deployment, as the owner of the Lampo cache directory. Use the actual LAMPA_CACHE if customized. The previous database remains intact on import failure. GeoNames CC BY 4.0 (https://www.geonames.org/export/).

```sh
cd /opt/lampo/server
T=$(mktemp -d)
curl -fSL --retry 3 https://download.geonames.org/export/dump/UA.zip -o "$T/UA.zip"
curl -fSL --retry 3 https://download.geonames.org/export/dump/admin1CodesASCII.txt -o "$T/admin1CodesASCII.txt"
curl -fSL --retry 3 https://download.geonames.org/export/dump/alternatenames/UA.zip -o "$T/alternates.zip"
/opt/lampo/.venv-service/bin/python settlements108.py "$T/UA.zip" "$T/admin1CodesASCII.txt" /var/lib/lampa/settlements.sqlite3 --alternates "$T/alternates.zip"
rm -r "$T"
```
The app searches settlements by name; an explicit selection is needed when names are ambiguous. MET Norway uses rounded settlement coordinates from the catalog, not home addresses. No restart necessary after atomic import. Verify actual catalog count and weather endpoint with an authorized app.

Ukrainian labels use explicit current `uk` alternate names only; other-language aliases remain searchable. Missing Ukrainian names are excluded from search, not guessed. The importer reports localized coverage. Reimport an existing catalog after upgrading.

Build 115: `/health` reports total and Ukrainian-labeled settlement counts. `/weather/resolve` accepts exact settlement name and oblast and returns a unique match or null. No guessed weather location.

## One-command update (build 116)
After extracting the server package, run `bash update.sh` as root. The script expects an existing active `lampo` unit and matching installed requirements file. It validates dependencies, tests code in an isolated cache, imports localized GeoNames data, backs up code and the previous settlement catalog, restarts the service and rolls back code/catalog on a failed health check. It does not replace user SQLite databases, unit settings, secrets or the Python environment. Inspect backups in /root. If requirements differ, review and install them separately before running the installer (dependency changes are not automatically rolled back).
For local regional diagnostics run `cd /opt/lampo/server && /opt/lampo/.venv-service/bin/python diagnose_regions.py` with the same LAMPA_CACHE as the service. This is read-only and shows cached/current state and source capabilities, not user addresses or credentials. Actual provider coverage must be checked on VPS.

Build 119 creates address-votes.sqlite3 automatically. Back up its metadata secret along with the database; do not publish or export the raw database. Beta voting requires individual device tokens; no shared-token voting. Votes expire after 90 days. No user location or names collected by this feature; exact address is sent in POST only with explicit consent for writes. Keep request body logging disabled.

## 1.5.5 / build 133 — operator monitoring

API version is now 1.5.5. The updater includes operator_monitor.py and its tests. Set a **separate random secret of at least 32 characters** named LAMPO_OPERATOR_ADMIN_TOKEN in the existing service's protected EnvironmentFile (do not put it in Git, APK, browser JS or a URL). If not configured the panel returns 503. Reload the unit if its definition changed and restart the service. Access over the existing HTTPS reverse proxy at /admin/operators (HTTP Basic username admin, password the secret). JSON /admin/operators.json accepts the same Basic credential or Authorization: Bearer. If the proxy does not forward these routes or Authorization, configure it explicitly or use a private local connection; never expose plaintext credentials over public HTTP. Prefer an additional reverse-proxy access restriction. No write endpoints. Close the private browser session after use.

The panel refreshes every 60 seconds, shows operator and attempted-source status independently, latest successful usable graph, last attempt, publication marker, elapsed seconds, consecutive failures, sanitized errors, stale or interrupted states. Sources skipped because a preferred source worked are not artificially queried. The database operator-monitor.sqlite3 is created in LAMPA_CACHE; include it in backups if diagnostic history is needed. Existing schedule/usage/report databases and app credentials are unchanged. Verify authentication (401 without credential when configured), HTML and JSON, successful collector cycles and a real fallback or test fixture after deployment. No live VPS acceptance is implied by CI.

## 1.6.2 / build 142 — notification formatting
API health version is 1.6.2. Deploy with update.sh to update push.py and keep Android local and Firebase wording consistent. Existing FCM subscription, event identifiers, authentication and cache database schemas are unchanged. Verify the installed APK and server together; never disable notification permissions or App Check to test.

## 1.6.3 API / Android 1.6.8 build 149 — reliable push
Additive SQLite push_outbox table and index are created automatically on startup. Back up the cache databases with the service stopped before deployment. Existing clients and notification event keys remain compatible. The updater checks API version 1.6.3. Validate restart/retry, real-device delivery and monitoring before production rollout. No server changes are required for rollback to 1.6.2; the old code ignores the new table (pending notifications will not be drained by that version).

## API 1.6.4 / Android 1.6.9 build 150
Bounded process-local regional JSON cache; checks file identity, no fallback to deleted/corrupt files. Existing ETag/checkedAt contract remains unchanged. Push cycle reuses identical subscription calculations and adds expiry indexes; unchanged snapshots are not rewritten. No destructive schema changes. Measure CPU/RSS and latency on VPS before production acceptance.
