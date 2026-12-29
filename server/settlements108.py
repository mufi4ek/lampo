"""Offline GeoNames settlement catalog (CC BY 4.0). No house or device coordinates."""
import argparse
import io
import os
import re
import sqlite3
import tempfile
import unicodedata
import zipfile
from datetime import date
from pathlib import Path

def norm(s):
    return " ".join(unicodedata.normalize("NFKC",s).casefold().replace("’","'").replace("ʼ","'").split())

def connect(path):
    return sqlite3.connect(Path(path).resolve().as_uri()+"?mode=ro",uri=True)

def ukrainian_names(archive, wanted):
    """Select explicitly Ukrainian, current names; never infer language from Cyrillic."""
    best={}
    today=date.today().isoformat()
    with zipfile.ZipFile(archive) as z:
        files=[i for i in z.infolist() if not i.is_dir() and i.filename.lower().endswith(".txt")
               and "readme" not in i.filename.lower() and "iso-language" not in i.filename.lower()]
        if len(files)!=1 or files[0].file_size>250*1024*1024:raise ValueError("invalid alternate names archive")
        with io.TextIOWrapper(z.open(files[0]),encoding="utf-8") as f:
            for line in f:
                p=line.rstrip("\r\n").split("\t")
                if len(p)<8 or p[2]!="uk" or p[7]=="1":continue
                try:ident=int(p[1])
                except ValueError:continue
                if ident not in wanted:continue
                if len(p)>8 and p[8] and p[8]>today:continue
                if len(p)>9 and p[9] and p[9]<today:continue
                name=p[3].strip()
                if not 0<len(name)<=120 or not re.search("[А-Яа-яІіЇїЄєҐґ]",name) or re.search("[ыэъёЫЭЪЁ]",name):continue
                rank=(p[4]!="1",p[6]=="1",p[5]=="1",name.casefold(),name)
                if ident not in best or rank<best[ident][0]:best[ident]=(rank,name)
    return {i:v[1] for i,v in best.items()}

def import_catalog(archive,admins,destination,alternates):
    admin={}
    with open(admins,encoding="utf-8") as f:
        for line in f:
            p=line.rstrip("\n").split("\t")
            if len(p)>=4 and p[0].startswith("UA."):
                try:admin[p[0][3:]]=int(p[3])
                except ValueError:continue
    wanted=set(admin.values())
    with zipfile.ZipFile(archive) as z:
        info=z.getinfo("UA.txt")
        if info.file_size>200*1024*1024:raise ValueError("oversized catalog")
        with io.TextIOWrapper(z.open(info),encoding="utf-8") as f:
            for line in f:
                p=line.rstrip("\n").split("\t")
                if len(p)==19 and p[6]=="P" and p[8]=="UA":
                    try:wanted.add(int(p[0]))
                    except ValueError:continue
    ukrainian=ukrainian_names(alternates,wanted)
    if not ukrainian:raise ValueError("no Ukrainian names in catalog")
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
                        name=ukrainian.get(ident,"")
                        names.add(name)
                        area=ukrainian.get(admin.get(p[10]),"Область не уточнена")
                        db.execute("INSERT OR IGNORE INTO places VALUES(?,?,?,?,?,?,?)",(ident,name,area,p[11],lat,lon,pop))
                        db.executemany("INSERT OR IGNORE INTO names VALUES(?,?)",[(norm(s),ident) for s in names if 0<len(s)<=120])
            count=db.execute("SELECT count(*) FROM places").fetchone()[0]
            localized=db.execute("SELECT count(*) FROM places WHERE name<>\'\'").fetchone()[0]
            if count<1000 or localized<1000:raise ValueError("incomplete Ukrainian catalog")
            print(f"Ukrainian names: {localized}/{count}; missing localized names: {count-localized}")
        os.chmod(tmp,0o644);os.replace(tmp,destination);return count
    finally:
        if os.path.exists(tmp):os.unlink(tmp)

class Settlements:
    def __init__(self,path):self.path=Path(path)
    def search(self,query):
        q=norm(query)
        if not 2<=len(q)<=100:return []
        with connect(self.path) as db:
            rows=db.execute("SELECT p.id,p.name,p.area,p.district,p.lat,p.lon,MAX(n.name=?) AS exact FROM names n JOIN places p ON p.id=n.id WHERE p.name<>'' AND n.name>=? AND n.name<? GROUP BY p.id ORDER BY exact DESC,p.pop DESC,p.name LIMIT 40",(q,q,q+"\U0010ffff")).fetchall()
        return [dict(id="gn-"+str(i),name=n,area=a,district=d,lat=lat,lon=lon,exact=bool(e)) for i,n,a,d,lat,lon,e in rows]
    def resolve(self,query,area):
        q=norm(query);region=norm(area)
        if not 2<=len(q)<=100 or not region:return None
        with connect(self.path) as db:
            rows=db.execute("SELECT DISTINCT p.id,p.name,p.area FROM names n JOIN places p ON p.id=n.id WHERE n.name=? AND p.name<>''",(q,)).fetchall()
        matches=[(i,n,a) for i,n,a in rows if norm(a)==region]
        if len(matches)!=1:return None
        i,n,a=matches[0]
        return dict(id="gn-"+str(i),name=n,area=a)
    def coverage(self):
        with connect(self.path) as db:
            total,localized=db.execute("SELECT count(*),sum(name<>'') FROM places").fetchone()
        return {"total":total,"ukrainian":localized or 0}
    def get(self,ident):
        if not re.fullmatch(r"gn-[0-9]{1,12}",ident):return None
        with connect(self.path) as db:
            row=db.execute("SELECT name,lat,lon FROM places WHERE id=?",(int(ident[3:]),)).fetchone()
        return (row[0] or "Населений пункт",row[1],row[2]) if row else None

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("archive");parser.add_argument("admins");parser.add_argument("destination")
    parser.add_argument("--alternates",required=True,help="GeoNames alternatenames/UA.zip")
    args=parser.parse_args()
    print("Settlements imported:",import_catalog(args.archive,args.admins,args.destination,args.alternates))
