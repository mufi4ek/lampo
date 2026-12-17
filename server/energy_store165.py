"""Persistent staging snapshots of manually reviewed energy bulletins."""
import json
import sqlite3
from datetime import datetime, timezone, timedelta
from energy_events164 import SOURCES, normalize, instant

class EnergyStore:
    def __init__(self,path):
        self.path=path
        with sqlite3.connect(path) as db:
            db.execute("CREATE TABLE IF NOT EXISTS energy165(source TEXT PRIMARY KEY, checked TEXT NOT NULL, events TEXT NOT NULL)")
    def replace(self,source,rows,*,now=None):
        now=now or datetime.now(timezone.utc)
        if source not in SOURCES:raise ValueError("unknown source")
        events={}
        for i,row in enumerate(rows):
            if i>=500:raise ValueError("snapshot too large")
            e=normalize(row,now=now)
            if e["source"]!=source:raise ValueError("mixed source snapshot")
            old=events.get(e["id"])
            if old and old["published"]==e["published"] and old!=e:raise ValueError("conflict")
            if not old or e["published"]>old["published"]:events[e["id"]]=e
        stamp=now.astimezone(timezone.utc).isoformat()
        with sqlite3.connect(self.path) as db:
            db.execute("BEGIN IMMEDIATE")
            old=db.execute("SELECT checked FROM energy165 WHERE source=?",(source,)).fetchone()
            if old and instant(old[0])>now:raise ValueError("older snapshot")
            db.execute("INSERT OR REPLACE INTO energy165 VALUES(?,?,?)",(source,stamp,json.dumps(list(events.values()),ensure_ascii=False)))
    def status(self,*,now=None):
        now=now or datetime.now(timezone.utc)
        sources={s:{"state":"unknown","checkedAt":None} for s in SOURCES}
        events=[]
        with sqlite3.connect(self.path) as db:
            rows=db.execute("SELECT source,checked,events FROM energy165").fetchall()
        for source,checked,raw in rows:
            fresh=timedelta(0)<=now-instant(checked)<=timedelta(hours=6)
            sources[source]={"state":"fresh" if fresh else "stale","checkedAt":checked}
            if fresh:
                events.extend(e for e in json.loads(raw) if instant(e["published"])<=now<instant(e["expires"]))
        return {"sources":sources,"events":sorted(events,key=lambda e:(e["published"],e["id"]),reverse=True),"affectsHouseSchedule":False}
