"""Bounded journal of accepted schedule revisions, not HTML or user addresses."""
from contextlib import closing
import hashlib
import json
import sqlite3
import time

MAX_RECORDS=1200
MAX_PER_REGION=96
MAX_PAYLOAD=256*1024
MAX_TOTAL_BYTES=24*1024*1024
RETENTION=14*86400

def record(path,region,data,now=None):
    now=int(time.time() if now is None else now)
    # Only normalized operator group cells, publication and operating mode.
    # No raw source body, session cookies, attention text or user addresses.
    payload=json.dumps({"fact":data["fact"],"scheduleSuspended":bool(data.get("scheduleSuspended")),
                        "sourceOrigin":data.get("sourceOrigin","unknown")},
                       ensure_ascii=False,sort_keys=True,separators=(",",":")).encode()
    if len(payload)>MAX_PAYLOAD:return False
    digest=hashlib.sha256(payload).hexdigest()
    with closing(sqlite3.connect(path,timeout=.5)) as db, db:
        db.execute("CREATE TABLE IF NOT EXISTS revisions (seq INTEGER PRIMARY KEY, region TEXT NOT NULL, digest TEXT NOT NULL, recorded INTEGER NOT NULL, payload BLOB NOT NULL)")
        db.execute("CREATE INDEX IF NOT EXISTS revisions_region ON revisions(region,seq)")
        db.execute("DELETE FROM revisions WHERE recorded < ?",(now-RETENTION,))
        previous=db.execute("SELECT digest FROM revisions WHERE region=? ORDER BY seq DESC LIMIT 1",(region,)).fetchone()
        if previous and previous[0]==digest:return False
        db.execute("INSERT INTO revisions(region,digest,recorded,payload) VALUES(?,?,?,?)",(region,digest,now,payload))
        db.execute("DELETE FROM revisions WHERE region=? AND seq NOT IN (SELECT seq FROM revisions WHERE region=? ORDER BY seq DESC LIMIT ?)",(region,region,MAX_PER_REGION))
        db.execute("DELETE FROM revisions WHERE seq NOT IN (SELECT seq FROM revisions ORDER BY seq DESC LIMIT ?)",(MAX_RECORDS,))
        total=db.execute("SELECT coalesce(sum(length(payload)),0) FROM revisions").fetchone()[0]
        if total>MAX_TOTAL_BYTES:
            excess=total-MAX_TOTAL_BYTES
            for seq,size in db.execute("SELECT seq,length(payload) FROM revisions ORDER BY seq").fetchall():
                db.execute("DELETE FROM revisions WHERE seq=?",(seq,))
                excess-=size
                if excess<=0:break
        return True
