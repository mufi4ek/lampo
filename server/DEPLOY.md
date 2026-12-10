# ЛампоСвіт API 1.0.0 · build 101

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
   `curl -fsS https://api.lampo.pp.ua/health`. Очікується apiVersion 1.0.0.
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
