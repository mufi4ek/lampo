#!/usr/bin/env bash
# Run from an extracted, reviewed Lampo server package as root.
set -Eeuo pipefail
umask 077
SRC="$(cd -- "$(dirname -- "$0")" && pwd)"
SERVICE=lampo
DST=/opt/lampo/server
PY=/opt/lampo/.venv-service/bin/python
HEALTH=https://api.lampo.pp.ua/health
[[ $EUID -eq 0 && -x "$PY" && -f "$DST/api.py" && -f "$SRC/api.py" && "$SRC" != "$DST" ]] || { echo "Run as root from extracted server package; existing Lampo installation required." >&2; exit 1; }
exec 9>/run/lock/lampo-update.lock
flock -n 9 || { echo "Another update is running" >&2; exit 1; }
PID=$(systemctl show "$SERVICE" -p MainPID --value)
[[ "$PID" =~ ^[1-9][0-9]*$ && -r "/proc/$PID/environ" ]] || { echo "Start existing Lampo first" >&2; exit 1; }
CACHE=$(tr '\0' '\n' < "/proc/$PID/environ" | sed -n 's/^LAMPA_CACHE=//p')
CACHE=${CACHE:-/var/lib/lampa}
[[ "$CACHE" = /* && -d "$CACHE" ]] || { echo "Invalid cache directory" >&2; exit 1; }
TMP=$(mktemp -d)
BACKUP=$(mktemp -d /root/lampo-backup-XXXXXXXX)
CHANGED=0
FILES=()
rollback() {
 local rc=$?
 trap - EXIT
 if (( rc != 0 && CHANGED )); then
  echo "Update failed; restoring previous code and catalog from $BACKUP" >&2
  systemctl stop "$SERVICE" || true
  for f in "${FILES[@]}"; do
   if [[ -f "$BACKUP/code/$f" ]]; then cp -a -- "$BACKUP/code/$f" "$DST/$f"; else rm -f -- "$DST/$f"; fi
  done
  if [[ -f "$BACKUP/settlements.sqlite3" ]]; then
   cp -a -- "$BACKUP/settlements.sqlite3" "$CACHE/.settlements-rollback"
   mv -f -- "$CACHE/.settlements-rollback" "$CACHE/settlements.sqlite3"
  elif [[ -f "$BACKUP/catalog-absent" ]]; then rm -f -- "$CACHE/settlements.sqlite3"; fi
  systemctl start "$SERVICE" || true
 fi
 rm -rf -- "$TMP"
 exit "$rc"
}
trap rollback EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
echo "Checking dependencies and source..."
# Preserve the installed runtime if requirements already match; otherwise stop for explicit maintenance.
if ! cmp -s "$SRC/requirements.txt" "$DST/requirements.txt"; then
 echo "Dependency list changed; review and install requirements in the service venv first." >&2
 exit 1
fi
"$PY" -m pip check
cd "$SRC"
"$PY" -m py_compile ./*.py
LAMPA_CACHE="$TMP/test-cache" "$PY" -m unittest discover
echo "Building Ukrainian settlement catalog..."
BASE=https://download.geonames.org/export/dump
curl -fsSL --retry 3 --max-time 180 "$BASE/UA.zip" -o "$TMP/UA.zip"
curl -fsSL --retry 3 --max-time 90 "$BASE/admin1CodesASCII.txt" -o "$TMP/admin.txt"
curl -fsSL --retry 3 --max-time 180 "$BASE/alternatenames/UA.zip" -o "$TMP/alternates.zip"
"$PY" "$SRC/settlements108.py" "$TMP/UA.zip" "$TMP/admin.txt" "$TMP/settlements.sqlite3" --alternates "$TMP/alternates.zip"
"$PY" -c 'from settlements108 import Settlements; import sys; c=Settlements(sys.argv[1]); print(c.coverage()); assert c.coverage()["ukrainian"]>=1000' "$TMP/settlements.sqlite3"
mkdir "$BACKUP/code"
for f in "$SRC"/*.py "$SRC/requirements.txt" "$SRC/DEPLOY.md" "$SRC/update.sh"; do
 [[ -f "$f" ]] || continue
 name=$(basename "$f"); FILES+=("$name")
 if [[ -e "$DST/$name" ]]; then cp -a -- "$DST/$name" "$BACKUP/code/$name"; fi
done
if [[ -f "$CACHE/settlements.sqlite3" ]]; then cp -a -- "$CACHE/settlements.sqlite3" "$BACKUP/"; else touch "$BACKUP/catalog-absent"; fi
echo "Backup: $BACKUP"
CHANGED=1
systemctl stop "$SERVICE"
for f in "${FILES[@]}"; do install -m 0644 -- "$SRC/$f" "$DST/$f"; done
install -m 0644 -- "$TMP/settlements.sqlite3" "$CACHE/.settlements-update"
mv -f -- "$CACHE/.settlements-update" "$CACHE/settlements.sqlite3"
systemctl start "$SERVICE"
curl -fsS --retry 10 --retry-all-errors --retry-delay 2 --max-time 10 "$HEALTH" -o "$TMP/health.json"
"$PY" -c 'import json,sys; d=json.load(open(sys.argv[1])); assert d.get("ok") and d.get("apiVersion")=="1.6.3" and d.get("settlements",{}).get("ukrainian",0)>=1000; print(json.dumps(d,ensure_ascii=False))' "$TMP/health.json"
systemctl is-active --quiet "$SERVICE"
CHANGED=0
echo "Lampo update successful."
