"""Export the operator-level catalog; no address database, no invented live coverage."""
import json
from pathlib import Path
from datetime import datetime,timezone
from api import OPS, FEEDS, DTEK, read
from normalize import has_today
from reliability import checked_at, suspension, source_matrix
from data_engine import sources
from coverage09 import coverage,area_index
from ua_outages import now_kyiv

def catalog():
    now=now_kyiv()
    rows=[]
    for region,op in OPS.items():
        excluded=region in ("crimea","sevastopol")
        data=None if excluded else read(region)
        observed=set()
        if data and has_today(data,now) and data.get("lastUpdateStatus",{}).get("ok") and not suspension(data) and 0<=now.timestamp()-checked_at(data)<1800:
            for day,groups in data.get("fact",{}).get("data",{}).items():
                if datetime.fromtimestamp(int(day),now.tzinfo).date()==now.date():
                    observed.update(g for g,h in groups.items() if any(v not in ("unknown","s00") for v in h.values()))
        available=not excluded and (bool(sources(region)) or region in FEEDS or (op.available and not op.by_address))
        rows.append({"coverage":coverage(region,op.groups,data,now,available,bool(sources(region))),"id":region,"operator":op.name,"status":"excluded" if excluded else "observed" if observed else "configured_only" if available else "unavailable","configured_groups":["GPV"+g for g in op.groups] if available else [],"observed_groups":sorted(observed),"official_site":op.site,"sources":source_matrix(region,op,FEEDS,DTEK) if not excluded else [],"note":op.note})
    return {"generated_at":datetime.now(timezone.utc).isoformat(),"scope":"operator group identifiers, not address assignments","regions":rows,"areaIndex":area_index(OPS)}
if __name__=="__main__":
    print(json.dumps(catalog(),ensure_ascii=False,indent=2))

