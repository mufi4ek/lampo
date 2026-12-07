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
            db.execute("CREATE TABLE IF NOT EXISTS usage_days (day INTEGER NOT NULL, id TEXT NOT NULL, is_new INTEGER NOT NULL, PRIMARY KEY(day,id))")
            db.execute("CREATE INDEX IF NOT EXISTS usage_days_id ON usage_days(id)")
    def record(self,token,version,now=None):
        if not isinstance(token,str) or not re.fullmatch("[a-f0-9]{32}",token) or not isinstance(version,str) or not re.fullmatch(r"[0-9]{1,5}\.[0-9]{1,5}\.[0-9]{1,5}",version):
            raise ValueError("Invalid usage")
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("DELETE FROM usage WHERE last < ?",(now-90*86400,))
            db.execute("DELETE FROM usage_days WHERE day < ?",(now//86400-89,))
            ident=hashlib.sha256(token.encode()).hexdigest()
            old=db.execute("SELECT first FROM usage WHERE id=?",(ident,)).fetchone()
            first=old[0] if old else now
            db.execute("INSERT INTO usage VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET last=excluded.last,version=excluded.version",(ident,now,now,version))
            db.execute("INSERT OR IGNORE INTO usage_days VALUES (?,?,?)",(now//86400,ident,int(first//86400==now//86400)))
    def remove(self,token):
        if not isinstance(token,str) or not re.fullmatch("[a-f0-9]{32}",token):raise ValueError("Invalid token")
        ident=hashlib.sha256(token.encode()).hexdigest()
        with closing(sqlite3.connect(self.path)) as db,db:
            db.execute("DELETE FROM usage WHERE id=?",(ident,))
            db.execute("DELETE FROM usage_days WHERE id=?",(ident,))
    def stats(self,now=None):
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("DELETE FROM usage WHERE last < ?",(now-90*86400,))
            db.execute("DELETE FROM usage_days WHERE day < ?",(now//86400-89,))
            days=[{"day":day,"active":active,"new":new,"returning":active-new} for day,active,new in db.execute("SELECT day,count(*),sum(is_new) FROM usage_days GROUP BY day ORDER BY day DESC LIMIT 30")]
            count=lambda cutoff: db.execute("SELECT count(*) FROM usage WHERE last >= ?",(now-cutoff,)).fetchone()[0]
            return {"online":count(300),"daily":count(86400),"weekly":count(7*86400),"monthly":count(30*86400),"retained":count(90*86400),"versions":dict(db.execute("SELECT version,count(*) FROM usage GROUP BY version")),"days":days}
