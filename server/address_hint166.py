"""Historical address hints. Never returns a verified assignment."""
import sqlite3
from contextlib import closing
from datetime import date
from address_index160 import key, REGIONS

def historical_hint(path,region,city,street,house,*,locality_id=None,today=None):
    if region not in REGIONS:return {"status":"unknown","requiresConfirmation":True}
    day=(today or date.today()).isoformat()
    with closing(sqlite3.connect(path.resolve().as_uri()+"?mode=ro",uri=True)) as db:
        rows=db.execute("""SELECT DISTINCT locality_id,subgroup,source,verified,expires
            FROM address160 WHERE region=? AND city=? AND street=? AND house=?
            AND verified<=? AND expires<? AND (? IS NULL OR locality_id=?) LIMIT 2""",
            (region,key(city),key(street),key(house),day,day,locality_id,locality_id)).fetchall()
    if len(rows)!=1:return {"status":"ambiguous" if rows else "unknown","requiresConfirmation":True}
    loc,group,source,verified,expires=rows[0]
    return {"status":"historical_hint","suggestedGroup":group,"locality_id":loc,"source":source,
            "verified":verified,"expires":expires,"requiresConfirmation":True,"addressChecked":False}
