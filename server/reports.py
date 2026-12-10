"""Anonymous, short-lived community reports; no addresses or location data."""
import hashlib
import re
import sqlite3
import time
from contextlib import closing

WINDOW = 30 * 60
TOKEN = re.compile(r"[a-f0-9]{32}")
GROUP = re.compile(r"GPV[0-9]{1,4}(?:\.[0-9]{1,2})?")

class Reports:
    def __init__(self, database, threshold=3, public_counts=False):
        # LAMPO_PUBLIC_COUNTS_125
        self.threshold = threshold
        self.public_counts = public_counts
        self.database = str(database)
        with closing(sqlite3.connect(self.database)) as db, db:
            db.execute("""CREATE TABLE IF NOT EXISTS reports (
                region TEXT NOT NULL, subgroup TEXT NOT NULL, voter TEXT NOT NULL,
                state TEXT NOT NULL, updated INTEGER NOT NULL,
                PRIMARY KEY(region, subgroup, voter))""")
            db.execute("CREATE INDEX IF NOT EXISTS report_expiry ON reports(updated)")
            db.execute("CREATE INDEX IF NOT EXISTS report_group_freshness ON reports(region,subgroup,updated)")
            if "epoch" not in {row[1] for row in db.execute("PRAGMA table_info(reports)")}:
                db.execute("ALTER TABLE reports ADD COLUMN epoch TEXT NOT NULL DEFAULT ''")

    def _clean(self, db, now):
        db.execute("DELETE FROM reports WHERE updated <= ?", (now-WINDOW,))

    def purge(self):
        with closing(sqlite3.connect(self.database)) as db,db:self._clean(db,int(time.time()))

    def _interval(self,db,region,group,epoch):
        db.execute("DELETE FROM reports WHERE region=? AND subgroup=? AND epoch<>?",(region,group,epoch))

    def record(self, region, group, token, state, now=None, epoch=""):
        if not TOKEN.fullmatch(token) or not GROUP.fullmatch(group) or state not in ("on","off"):
            raise ValueError("Invalid report")
        now = int(time.time() if now is None else now)
        voter = hashlib.sha256(token.encode("ascii")).hexdigest()
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            self._interval(db,region,group,epoch)
            db.execute("""INSERT INTO reports(region,subgroup,voter,state,updated,epoch) VALUES (?, ?, ?, ?, ?, ?)
                       ON CONFLICT(region,subgroup,voter) DO UPDATE SET
                       state=excluded.state, updated=excluded.updated, epoch=excluded.epoch""",
                       (region,group,voter,state,now,epoch))
            return self._counts(db,region,group,voter,now=now)

    def clear(self, region, group, token, now=None, epoch=""):
        if not TOKEN.fullmatch(token) or not GROUP.fullmatch(group):
            raise ValueError("Invalid report")
        now = int(time.time() if now is None else now)
        voter = hashlib.sha256(token.encode("ascii")).hexdigest()
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            self._interval(db,region,group,epoch)
            db.execute("DELETE FROM reports WHERE region=? AND subgroup=? AND voter=?", (region,group,voter))
            return self._counts(db,region,group,voter,now=now)

    def counts(self, region, group, now=None, epoch="", token=None):
        now = int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            self._interval(db,region,group,epoch)
            return self._counts(db,region,group,hashlib.sha256(token.encode("ascii")).hexdigest() if isinstance(token,str) and TOKEN.fullmatch(token) else None,now=now)

    def _counts(self,db,region,group,voter=None,now=None):
        now=int(time.time() if now is None else now)
        counts = dict(db.execute("SELECT state,COUNT(*) FROM reports WHERE region=? AND subgroup=? GROUP BY state",(region,group)))
        total = sum(counts.values())
        # Do not expose a single installation's state to other users.
        own=db.execute("SELECT state,updated FROM reports WHERE region=? AND subgroup=? AND voter=?",(region,group,voter)).fetchone() if voter else None
        agreement=max(counts.values(),default=0)/total if total else 0
        fresh=dict(db.execute("SELECT state,COUNT(*) FROM reports WHERE region=? AND subgroup=? AND updated>? GROUP BY state",(region,group,now-600)))
        majority=max(counts,key=counts.get) if counts else ""
        trust="high" if total>=5 and agreement>=0.8 and fresh.get(majority,0)>=5 else "medium" if total>=3 and agreement>=0.67 else "low"
        return {"myState":own[0] if own else "", "myUpdated":own[1] if own else None, "trust":trust if total>=self.threshold else "insufficient",
                "on":counts.get("on",0) if self.public_counts or total>=self.threshold else None,
                "off":counts.get("off",0) if self.public_counts or total>=self.threshold else None,
                "enough":total>=self.threshold,"windowMinutes":WINDOW//60,
                "lastUpdated":db.execute("SELECT MAX(updated) FROM reports WHERE region=? AND subgroup=?",(region,group)).fetchone()[0] if total>=self.threshold else None}
