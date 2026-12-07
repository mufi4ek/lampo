"""Opt-in installation counters; never store addresses or IPs."""
import hashlib
import re
import sqlite3
import time
from contextlib import closing

class Usage:
    def __init__(self,path):
        self.path=str(path)
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("CREATE TABLE IF NOT EXISTS usage (id TEXT PRIMARY KEY, first INTEGER NOT NULL, last INTEGER NOT NULL, version TEXT NOT NULL)")
    def record(self,token,version,now=None):
        if not isinstance(token,str) or not re.fullmatch("[a-f0-9]{32}",token) or not isinstance(version,str) or not re.fullmatch(r"[0-9]{1,5}\.[0-9]{1,5}\.[0-9]{1,5}",version):
            raise ValueError("Invalid usage")
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("DELETE FROM usage WHERE last < ?",(now-90*86400,))
            db.execute("INSERT INTO usage VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET last=excluded.last,version=excluded.version",(hashlib.sha256(token.encode()).hexdigest(),now,now,version))
    def stats(self,now=None):
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("DELETE FROM usage WHERE last < ?",(now-90*86400,))
            count=lambda cutoff: db.execute("SELECT count(*) FROM usage WHERE last >= ?",(now-cutoff,)).fetchone()[0]
            return {"online":count(300),"daily":count(86400),"weekly":count(7*86400),"monthly":count(30*86400),"retained":count(90*86400),"versions":dict(db.execute("SELECT version,count(*) FROM usage GROUP BY version"))}
