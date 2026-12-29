"""Opt-in building-level subgroup confirmations. No resident directory or live power state."""
import hashlib
import hmac
import json
import re
import secrets
import sqlite3
import time
from contextlib import closing
from settlements108 import Settlements
AREAS={"kyiv":"м. Київ","kyiv-region":"Київська область","odesa":"Одеська область","dnipro":"Дніпропетровська область","cek":"Дніпропетровська область","vinnytsia-oe":"Вінницька область","volyn-oe":"Волинська область","zhytomyr-oe":"Житомирська область","zakarpattia-oe":"Закарпатська область","zaporizhzhia-oe":"Запорізька область","prykarpattia-oe":"Івано-Франківська область","kirovohrad-oe":"Кіровоградська область","lviv-oe":"Львівська область","mykolaiv-oe":"Миколаївська область","poltava-oe":"Полтавська область","rivne-oe":"Рівненська область","sumy-oe":"Сумська область","ternopil-oe":"Тернопільська область","kharkiv-oe":"Харківська область","khmelnytskyi-oe":"Хмельницька область","cherkasy-oe":"Черкаська область","chernivtsi-oe":"Чернівецька область","chernihiv-oe":"Чернігівська область","dtek-dem":"Донецька область","luhansk-leo":"Луганська область","kherson-oe":"Херсонська область"}


TTL=90*86400
GROUP=re.compile(r"GPV[0-9]{1,4}(?:\.[0-9]{1,2})?")
HOUSE=re.compile(r"[0-9][0-9а-яіїєґa-z /-]{0,29}",re.I)

class AddressVotes:
    def __init__(self,path):
        self.path=str(path)
        with closing(sqlite3.connect(self.path)) as db,db:
            db.execute("CREATE TABLE IF NOT EXISTS metadata (id INTEGER PRIMARY KEY CHECK(id=1), secret TEXT NOT NULL)")
            db.execute("INSERT OR IGNORE INTO metadata VALUES(1,?)",(secrets.token_hex(32),))
            self.secret=bytes.fromhex(db.execute("SELECT secret FROM metadata WHERE id=1").fetchone()[0])
            db.execute("CREATE TABLE IF NOT EXISTS votes (address TEXT NOT NULL, voter TEXT NOT NULL, subgroup TEXT NOT NULL, updated INTEGER NOT NULL, PRIMARY KEY(address,voter))")
            db.execute("CREATE INDEX IF NOT EXISTS vote_expiry ON votes(updated)")
            db.execute("CREATE INDEX IF NOT EXISTS vote_device ON votes(voter,updated)")
    def digest(self,value):
        return hmac.new(self.secret,value.encode(),hashlib.sha256).hexdigest()
    def verified_key(self,catalog,region,city,street,house):
        # Identical settlement names in an oblast must never merge into one building.
        area=AREAS.get(region)
        if not area or not isinstance(city,str) or not 1<=len(city)<=120:raise ValueError("Unknown settlement")
        place=catalog.resolve(city,area)
        if not place and region=="kyiv":place=catalog.resolve(city,"Київ")
        if not place:raise ValueError("Ambiguous or unknown settlement")
        return self.key(region,place["id"],street,house)
    def key(self,region,city,street,house):
        if not all(isinstance(x,str) and 0<len(x.strip())<=120 and not any(ord(c)<32 for c in x) for x in (region,city,street,house)):
            raise ValueError("Invalid address")
        if not HOUSE.fullmatch(house.strip()) or not re.search(r"[^\W\d_]",city) or not re.search(r"[^\W\d_]",street):
            raise ValueError("Building number required")
        # Keep street type and punctuation distinct: avenue and street may share a name.
        import unicodedata
        def norm(x):return " ".join(unicodedata.normalize("NFKC",x).casefold().replace("’","'").replace("ʼ","'").split())
        return self.digest(json.dumps([region,norm(city),norm(street),norm(house)],ensure_ascii=False))
    def purge(self,now=None):
        now=int(time.time() if now is None else now)
        with closing(sqlite3.connect(self.path)) as db,db:
            db.execute("DELETE FROM votes WHERE updated<=?",(now-TTL,))
    def query(self,key,identity,action="read",group="",now=None):
        now=int(time.time() if now is None else now)
        if action not in ("read","vote","clear"):raise ValueError("Invalid action")
        voter=self.digest("device:"+identity) if identity else None
        if action!="read" and not voter:raise PermissionError()
        if action=="vote" and not GROUP.fullmatch(group):raise ValueError("Invalid group")
        with closing(sqlite3.connect(self.path)) as db,db:
            if action=="vote":
                db.execute("BEGIN IMMEDIATE")
                own=db.execute("SELECT 1 FROM votes WHERE address=? AND voter=?",(key,voter)).fetchone()
                if not own and db.execute("SELECT count(*) FROM votes WHERE voter=? AND updated>?",(voter,now-TTL)).fetchone()[0]>=20:
                    raise ValueError("Device address limit")
                if not own and db.execute("SELECT count(*) FROM votes").fetchone()[0]>=500000:
                    raise ValueError("Database capacity")
                db.execute("INSERT INTO votes VALUES(?,?,?,?) ON CONFLICT(address,voter) DO UPDATE SET subgroup=excluded.subgroup,updated=excluded.updated",(key,voter,group,now))
            elif action=="clear":
                db.execute("DELETE FROM votes WHERE address=? AND voter=?",(key,voter))
            counts=dict(db.execute("SELECT subgroup,count(*) FROM votes WHERE address=? AND updated>? GROUP BY subgroup",(key,now-TTL)))
            own=db.execute("SELECT subgroup FROM votes WHERE address=? AND voter=? AND updated>?",(key,voter,now-TTL)).fetchone() if voter else None
            total=sum(counts.values())
            best=max(counts,key=counts.get) if counts else None
            share=counts.get(best,0)/total if total else 0
            trust="high" if total>=15 and share>=.9 else "confirmed" if total>=5 and share>=.8 else "conflict" if total>=5 else "insufficient"
            # Don't expose small building-level counts or individual reports.
            visible=total>=5
            return {"counts":counts if visible else {},"total":total if visible else None,"recommended":best if trust in ("high","confirmed") else None,"trust":trust if visible else "insufficient","myGroup":own[0] if own else None,"canVote":bool(voter)}
