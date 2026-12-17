"""Staging index for reviewed public operator directories. Not connected to live API."""
import re
import sqlite3
import unicodedata
from datetime import date
from pathlib import Path

REGIONS = frozenset("kyiv kyiv-region dtek-dem dnipro cek kharkiv-oe lviv-oe odesa luhansk-leo zaporizhzhia-oe vinnytsia-oe poltava-oe prykarpattia-oe zakarpattia-oe khmelnytskyi-oe zhytomyr-oe cherkasy-oe rivne-oe mykolaiv-oe sumy-oe ternopil-oe volyn-oe kherson-oe chernihiv-oe kirovohrad-oe chernivtsi-oe sevastopol crimea".split())
def key(value):
    if not isinstance(value, str) or not 0 < len(value.strip()) <= 160:
        raise ValueError("invalid address component")
    return " ".join(unicodedata.normalize("NFC", value).casefold().replace("’", "'").replace("ʼ", "'").split())

class AddressIndex:
    def __init__(self, path):
        self.path = Path(path)
    def initialize(self):
        with sqlite3.connect(self.path) as db:
            db.execute("""CREATE TABLE IF NOT EXISTS address160 (
                region TEXT NOT NULL, city TEXT NOT NULL, street TEXT NOT NULL,
                house TEXT NOT NULL, locality_id TEXT NOT NULL, subgroup TEXT NOT NULL,
                source TEXT NOT NULL, verified TEXT NOT NULL, expires TEXT NOT NULL,
                PRIMARY KEY(region,city,street,house,locality_id,subgroup))""")
    def replace_region(self, region, rows, *, source, verified, expires):
        """Atomically replace ONE operator snapshot. Caller must review public source and license."""
        if region not in REGIONS or not isinstance(source, str) or not source.startswith("https://") or len(source)>500:
            raise ValueError("invalid region/source")
        start,end=date.fromisoformat(verified),date.fromisoformat(expires)
        if start>end or (end-start).days>90 or start>date.today():
            raise ValueError("invalid verification window")
        def records():
            count=0
            for row in rows:
                count+=1
                if count>2000000:raise ValueError("snapshot too large")
                locality_id,group=row["locality_id"],row["group"]
                if not isinstance(locality_id,str) or not re.fullmatch(r"[A-Za-z0-9_-]{1,100}",locality_id) or not isinstance(group,str) or not re.fullmatch(r"GPV[1-9][0-9]{0,3}(?:\.[1-9][0-9]?)?",group):
                    raise ValueError("invalid identifier")
                yield (region,key(row["city"]),key(row["street"]),key(row["house"]),locality_id,group,source,verified,expires)
            if not count:raise ValueError("empty snapshot")
        with sqlite3.connect(self.path) as db:
            db.execute("BEGIN IMMEDIATE")
            latest=db.execute("SELECT max(verified) FROM address160 WHERE region=?", (region,)).fetchone()[0]
            if latest and start<date.fromisoformat(latest):raise ValueError("snapshot older than installed data")
            db.execute("DELETE FROM address160 WHERE region=?", (region,))
            db.executemany("INSERT OR IGNORE INTO address160 VALUES(?,?,?,?,?,?,?,?,?)",records())
    def lookup(self,region,city,street,house,*,today=None,locality_id=None):
        if region not in REGIONS:return {"status":"unknown"}
        today=(today or date.today()).isoformat()
        with sqlite3.connect(self.path.resolve().as_uri()+"?mode=ro",uri=True) as db:
            rows=db.execute("SELECT locality_id,subgroup,source,verified,expires FROM address160 WHERE region=? AND city=? AND street=? AND house=? AND verified<=? AND expires>=? AND (? IS NULL OR locality_id=?) LIMIT 101",(region,key(city),key(street),key(house),today,today,locality_id,locality_id)).fetchall()
        if not rows:return {"status":"unknown"}
        if len(rows)!=1:return {"status":"ambiguous"}
        loc,group,source,verified,expires=rows[0]
        return {"status":"matched","locality_id":loc,"group":group,"source":source,"verified":verified,"expires":expires}
    def streets(self,region,city,prefix,*,locality_id=None,today=None,limit=30):
        """Suggestions only; no subgroup inference. Indexed prefix range, bounded result."""
        if region not in REGIONS:return []
        q=key(prefix)
        if len(q)<2:return []
        if not isinstance(limit,int) or not 1<=limit<=50:raise ValueError("invalid limit")
        today=(today or date.today()).isoformat()
        with sqlite3.connect(self.path.resolve().as_uri()+"?mode=ro",uri=True) as db:
            rows=db.execute("SELECT DISTINCT street,locality_id FROM address160 WHERE region=? AND city=? AND street>=? AND street<? AND verified<=? AND expires>=? AND (? IS NULL OR locality_id=?) ORDER BY street,locality_id LIMIT ?",(region,key(city),q,q+"\U0010ffff",today,today,locality_id,locality_id,limit)).fetchall()
        return [{"street":s,"locality_id":l} for s,l in rows]
    def coverage(self,*,today=None):
        today=(today or date.today()).isoformat()
        with sqlite3.connect(self.path.resolve().as_uri()+"?mode=ro",uri=True) as db:
            counts=dict(db.execute("SELECT region,count(*) FROM address160 WHERE verified<=? AND expires>=? GROUP BY region",(today,today)))
        return {region:counts.get(region,0) for region in sorted(REGIONS)}

    def freshness(self, *, today=None):
        """Aggregate only; never expose individual addresses."""
        day=today or date.today()
        from datetime import timedelta
        now=day.isoformat()
        soon=(day+timedelta(days=7)).isoformat()
        with sqlite3.connect(self.path.resolve().as_uri()+"?mode=ro",uri=True) as db:
            rows=db.execute("""SELECT region,count(*),sum(CASE WHEN expires<? THEN 1 ELSE 0 END),
                sum(CASE WHEN verified<=? AND expires>=? AND expires<=? THEN 1 ELSE 0 END),
                sum(CASE WHEN verified<=? AND expires>=? THEN 1 ELSE 0 END),max(verified)
                FROM address160 GROUP BY region""",(now,now,now,soon,now,now)).fetchall()
        result={r:{"total":0,"expired":0,"expiring_7d":0,"active":0,"verified":None} for r in sorted(REGIONS)}
        for r,total,expired,expiring,active,verified in rows:
            result[r]={"total":total,"expired":expired,"expiring_7d":expiring,"active":active,"verified":verified}
        return result
