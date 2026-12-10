"""Explicitly shared addresses; opaque, expiring links and separate revocation secret."""
import hashlib
import json
import re
import secrets
import sqlite3
import time
from contextlib import closing

KEY=re.compile(r"[A-Za-z0-9_-]{43}")
GROUP=re.compile(r"GPV[0-9]{1,4}(?:\.[0-9]{1,2})?")
def digest(value):
    return hashlib.sha256(value.encode()).hexdigest()

class Shares:
    def __init__(self,path):
        self.path=str(path)
        with closing(sqlite3.connect(self.path)) as db,db:
            db.execute("CREATE TABLE IF NOT EXISTS shares (id TEXT PRIMARY KEY, revoke TEXT NOT NULL, expires INTEGER NOT NULL, data TEXT NOT NULL)")
    def _clean(self,db,now):
        db.execute("DELETE FROM shares WHERE expires<=?",(now,))
    def purge(self):
        with closing(sqlite3.connect(self.path)) as db,db:self._clean(db,int(time.time()))
    def create(self,entries,valid,now=None,ttl_days=7):
        now=int(time.time() if now is None else now)
        if not isinstance(entries,list) or not 1<=len(entries)<=10:
            raise ValueError("Select 1–10 addresses")
        clean=[]
        for p in entries:
            if not isinstance(p,dict):raise ValueError("Invalid address")
            region,group=p.get("region"),p.get("group")
            if not isinstance(region,str) or not isinstance(group,str) or not GROUP.fullmatch(group) or not valid(region,group):
                raise ValueError("Invalid region or group")
            row={"region":region,"group":group}
            for k,limit in (("address",250),("name",60)):
                v=p.get(k,"")
                if not isinstance(v,str) or len(v)>limit or any(ord(c)<32 for c in v):raise ValueError("Invalid text")
                if v.strip():row[k]=v.strip()
            clean.append(row)
        token,rev=secrets.token_urlsafe(32),secrets.token_urlsafe(32)
        if type(ttl_days) is not int or ttl_days not in (0,1,7,30):raise ValueError("Invalid expiry")
        # 0 = until revoked, bounded by existing overall share capacity.
        expires=now+ttl_days*86400 if ttl_days else 253402300799
        with closing(sqlite3.connect(self.path)) as db,db:
            self._clean(db,now)
            if db.execute("SELECT count(*) FROM shares").fetchone()[0]>=10000:raise ValueError("Share capacity")
            db.execute("INSERT INTO shares VALUES(?,?,?,?)",(digest(token),digest(rev),expires,json.dumps(clean,ensure_ascii=False)))
        return {"token":token,"revoke":rev,"expires":expires}
    def get(self,token,now=None):
        if not isinstance(token,str) or not KEY.fullmatch(token):return None
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db,db:
            self._clean(db,now)
            row=db.execute("SELECT expires,data FROM shares WHERE id=?",(digest(token),)).fetchone()
            return {"expires":row[0],"entries":json.loads(row[1])} if row else None
    def revoke(self,token,rev,now=None):
        if not isinstance(token,str) or not isinstance(rev,str) or not KEY.fullmatch(token) or not KEY.fullmatch(rev):return False
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db,db:
            self._clean(db,now)
            return bool(db.execute("DELETE FROM shares WHERE id=? AND revoke=?",(digest(token),digest(rev))).rowcount)
