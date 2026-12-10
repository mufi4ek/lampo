"""Offline GeoNames settlement catalog (CC BY 4.0). No house or device coordinates."""
import argparse
import io
import os
import re
import sqlite3
import tempfile
import unicodedata
import zipfile
from pathlib import Path

def norm(s):
    return " ".join(unicodedata.normalize("NFKC",s).casefold().replace("’","'").replace("ʼ","'").split())

def connect(path):
    return sqlite3.connect(Path(path).resolve().as_uri()+"?mode=ro",uri=True)

def import_catalog(archive,admins,destination):
    admin={}
    with open(admins,encoding="utf-8") as f:
        for line in f:
            p=line.rstrip("\n").split("\t")
            if len(p)>=3 and p[0].startswith("UA."):admin[p[0][3:]]=p[1]
    destination=Path(destination);destination.parent.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(prefix=".settlements-",dir=destination.parent);os.close(fd)
    try:
        with sqlite3.connect(tmp) as db:
            db.executescript("CREATE TABLE places(id INTEGER PRIMARY KEY,name TEXT NOT NULL,area TEXT NOT NULL,district TEXT NOT NULL,lat REAL NOT NULL,lon REAL NOT NULL,pop INTEGER NOT NULL);CREATE TABLE names(name TEXT NOT NULL,id INTEGER NOT NULL,PRIMARY KEY(name,id));")
            with zipfile.ZipFile(archive) as z:
                info=z.getinfo("UA.txt")
                if info.file_size>200*1024*1024:raise ValueError("oversized catalog")
                with io.TextIOWrapper(z.open(info),encoding="utf-8") as f:
                    for line in f:
                        p=line.rstrip("\n").split("\t")
                        if len(p)!=19 or p[6]!="P" or p[8]!="UA" or p[7] in ("PPLH","PPLQ","PPLW","PPLX"):continue
                        try:
                            ident=int(p[0]);lat=round(float(p[4]),2);lon=round(float(p[5]),2);pop=int(p[14] or 0)
                        except ValueError:continue
                        if not (44<=lat<=53 and 22<=lon<=41):continue
                        names={p[1],p[2],*p[3].split(",")}
                        uk=[s for s in names if re.search("[А-Яа-яІіЇїЄєҐґ]",s) and not re.search("[ыэъёЫЭЪЁ]",s)]
                        # Prefer the primary name when Cyrillic; aliases remain searchable.
                        name=p[1] if p[1] in uk else sorted(uk,key=lambda s:(len(s),s))[0] if uk else p[1]
                        db.execute("INSERT OR IGNORE INTO places VALUES(?,?,?,?,?,?,?)",(ident,name,admin.get(p[10],p[10]),p[11],lat,lon,pop))
                        db.executemany("INSERT OR IGNORE INTO names VALUES(?,?)",[(norm(s),ident) for s in names if 0<len(s)<=120])
            count=db.execute("SELECT count(*) FROM places").fetchone()[0]
            if count<1000:raise ValueError("incomplete catalog")
        os.chmod(tmp,0o644);os.replace(tmp,destination);return count
    finally:
        if os.path.exists(tmp):os.unlink(tmp)

class Settlements:
    def __init__(self,path):self.path=Path(path)
    def search(self,query):
        q=norm(query)
        if not 2<=len(q)<=100:return []
        with connect(self.path) as db:
            rows=db.execute("SELECT p.id,p.name,p.area,p.district,p.lat,p.lon,MAX(n.name=?) AS exact FROM names n JOIN places p ON p.id=n.id WHERE n.name>=? AND n.name<? GROUP BY p.id ORDER BY exact DESC,p.pop DESC,p.name LIMIT 40",(q,q,q+"\U0010ffff")).fetchall()
        return [dict(id="gn-"+str(i),name=n,area=a,district=d,lat=lat,lon=lon,exact=bool(e)) for i,n,a,d,lat,lon,e in rows]
    def get(self,ident):
        if not re.fullmatch(r"gn-[0-9]{1,12}",ident):return None
        with connect(self.path) as db:
            row=db.execute("SELECT name,lat,lon FROM places WHERE id=?",(int(ident[3:]),)).fetchone()
        return row

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("archive");parser.add_argument("admins");parser.add_argument("destination")
    args=parser.parse_args()
    print("Settlements imported:",import_catalog(args.archive,args.admins,args.destination))
