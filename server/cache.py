#!/usr/bin/env python3
"""Fetch public regional schedules; publish compact JSON atomically."""
import json
import pathlib
import sys
import tempfile
import os
import urllib.request
from datetime import datetime
from zoneinfo import ZoneInfo

REGIONS = ("kyiv-region", "kyiv", "odesa", "dnipro")
BASE = "https://raw.githubusercontent.com/uapowerguardkit/outage-data-ua/main/data/"
OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "/var/www/lampa")
OUT.mkdir(parents=True, exist_ok=True)
ZONE = ZoneInfo("Europe/Kyiv")

def stamp(obj):
    return datetime.strptime(obj["fact"]["update"], "%d.%m.%Y %H:%M")

def refresh(region):
    req = urllib.request.Request(BASE + region + ".json", headers={"User-Agent": "Lampa-cache/1.0"})
    with urllib.request.urlopen(req, timeout=20) as res:
        raw = res.read(2 * 1024 * 1024 + 1)
    if len(raw) > 2 * 1024 * 1024:
        raise ValueError("Oversized response")
    obj = json.loads(raw)
    fact = obj["fact"]
    if obj["regionId"] != region or not fact["data"]:
        raise ValueError("Invalid schedule")
    if not any(datetime.fromtimestamp(int(key), ZONE).date() == datetime.now(ZONE).date() for key in fact["data"]):
        raise ValueError("No schedule for today")
    compact = {"regionId": region, "fact": {"update": fact.get("update") or fact["updateFact"], "data": fact["data"]}, "attention": obj.get("attention"), "lastUpdateStatus": obj.get("lastUpdateStatus")}
    if (obj.get("lastUpdateStatus") or {}).get("status") == "error":
        raise ValueError("Upstream update failed")
    path = OUT / (region + ".json")
    if path.exists():
        previous = json.loads(path.read_text())
        if stamp(previous) > stamp(compact):
            raise ValueError("Older schedule")
        if previous == compact:
            return
    with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", dir=OUT, delete=False) as f:
        json.dump(compact, f, ensure_ascii=False, separators=(",", ":"))
        temp = f.name
    try:
        os.chmod(temp, 0o644)
        os.replace(temp, path)
    finally:
        if os.path.exists(temp):
            os.unlink(temp)

failed = False
for region in REGIONS:
    try:
        refresh(region)
        print(region, "OK")
    except Exception as e:
        failed = True
        print(region, str(e), file=sys.stderr)
sys.exit(int(failed))
