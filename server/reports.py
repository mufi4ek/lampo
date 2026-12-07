"""Anonymous, short-lived community reports; no addresses or location data."""
import hashlib
import re
import sqlite3
import time
from contextlib import closing

WINDOW = 30 * 60
TOKEN = re.compile(r"[a-f0-9]{32}")
GROUP = re.compile(r"GPV[0-9]{1,3}(?:\.[0-9]{1,2})?")

class Reports:
    def __init__(self, database):
        self.database = str(database)
        with closing(sqlite3.connect(self.database)) as db, db:
            db.execute("""CREATE TABLE IF NOT EXISTS reports (
                region TEXT NOT NULL, subgroup TEXT NOT NULL, voter TEXT NOT NULL,
                state TEXT NOT NULL, updated INTEGER NOT NULL,
                PRIMARY KEY(region, subgroup, voter))""")
            db.execute("CREATE INDEX IF NOT EXISTS report_expiry ON reports(updated)")

    def _clean(self, db, now):
        db.execute("DELETE FROM reports WHERE updated <= ?", (now-WINDOW,))

    def record(self, region, group, token, state, now=None):
        if not TOKEN.fullmatch(token) or not GROUP.fullmatch(group) or state not in ("on","off"):
            raise ValueError("Invalid report")
        now = int(time.time() if now is None else now)
        voter = hashlib.sha256(token.encode("ascii")).hexdigest()
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            db.execute("""INSERT INTO reports VALUES (?, ?, ?, ?, ?)
                       ON CONFLICT(region,subgroup,voter) DO UPDATE SET
                       state=excluded.state, updated=excluded.updated""",
                       (region,group,voter,state,now))
            return self._counts(db,region,group)

    def clear(self, region, group, token, now=None):
        if not TOKEN.fullmatch(token) or not GROUP.fullmatch(group):
            raise ValueError("Invalid report")
        now = int(time.time() if now is None else now)
        voter = hashlib.sha256(token.encode("ascii")).hexdigest()
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            db.execute("DELETE FROM reports WHERE region=? AND subgroup=? AND voter=?", (region,group,voter))
            return self._counts(db,region,group)

    def counts(self, region, group, now=None):
        now = int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.database)) as db, db:
            self._clean(db, now)
            return self._counts(db,region,group)

    @staticmethod
    def _counts(db,region,group):
        counts = dict(db.execute("SELECT state,COUNT(*) FROM reports WHERE region=? AND subgroup=? GROUP BY state",(region,group)))
        total = sum(counts.values())
        # Do not expose a single installation's state to other users.
        return {"on":counts.get("on",0) if total>=3 else None,
                "off":counts.get("off",0) if total>=3 else None,
                "enough":total>=3,"windowMinutes":WINDOW//60}
