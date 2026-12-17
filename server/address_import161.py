"""Validate/import an explicitly reviewed complete operator CSV. Dry-run by default."""
import argparse
import csv
import hashlib
import json
import tempfile
from pathlib import Path
from urllib.parse import urlsplit
from address_index160 import AddressIndex, REGIONS

FIELDS = {"city", "street", "house", "locality_id", "group"}
MAX_BYTES = 256 * 1024 * 1024

def ingest(path, db_path, *, region, source, verified, expires, sha256, minimum, apply=False):
    if region not in REGIONS or not 1 <= minimum <= 2000000:
        raise ValueError("invalid region/minimum")
    url=urlsplit(source)
    if url.scheme!="https" or not url.hostname or url.username or url.password or url.query or url.fragment:
        raise ValueError("use a reviewed public source URL without credentials or query")
    # Copy the exact bytes into a private staging file; the hashed and parsed bytes are identical.
    with tempfile.TemporaryDirectory() as tmp:
        stage=Path(tmp)/"snapshot.csv"; digest=hashlib.sha256(); size=0
        with open(path,"rb") as src, stage.open("wb") as out:
            while chunk:=src.read(1024*1024):
                size+=len(chunk)
                if size>MAX_BYTES:raise ValueError("CSV too large")
                digest.update(chunk);out.write(chunk)
        if digest.hexdigest()!=sha256.lower():raise ValueError("checksum mismatch")
        def records():
            with stage.open(encoding="utf-8-sig",newline="") as stream:
                reader=csv.DictReader(stream,strict=True)
                if reader.fieldnames is None or len(reader.fieldnames)!=len(FIELDS) or set(reader.fieldnames)!=FIELDS:raise ValueError("unexpected CSV columns")
                for row in reader:
                    if None in row or any(v is None for v in row.values()):raise ValueError("malformed CSV row")
                    yield row
        review=AddressIndex(Path(tmp)/"review.sqlite");review.initialize()
        review.replace_region(region,records(),source=source,verified=verified,expires=expires)
        import sqlite3
        with sqlite3.connect(review.path) as db:
            count=db.execute("SELECT count(*) FROM address160").fetchone()[0]
            conflicts=db.execute("SELECT count(*) FROM (SELECT city,street,house,locality_id FROM address160 GROUP BY city,street,house,locality_id HAVING count(DISTINCT subgroup)>1)").fetchone()[0]
        if count<minimum:raise ValueError("snapshot below minimum unique record count")
        if apply and conflicts:raise ValueError("conflicting subgroup assignments; review snapshot before applying")
        if apply:
            target=AddressIndex(db_path);target.initialize()
            target.replace_region(region,records(),source=source,verified=verified,expires=expires)
        return {"region":region,"unique_records":count,"conflicting_addresses":conflicts,"sha256":digest.hexdigest(),"applied":apply}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for name in ("csv","db","region","source","verified","expires","sha256"):p.add_argument("--"+name,required=True)
    p.add_argument("--minimum",type=int,required=True)
    p.add_argument("--apply",action="store_true",help="replace the complete reviewed regional snapshot")
    args=p.parse_args()
    print(json.dumps(ingest(args.csv,args.db,region=args.region,source=args.source,verified=args.verified,expires=args.expires,sha256=args.sha256,minimum=args.minimum,apply=args.apply)))
if __name__=="__main__":main()
