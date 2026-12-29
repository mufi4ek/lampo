"""Read-only local regional diagnostics; no tokens or household data in output."""
import json
from api import OPS, FEEDS, DTEK, read
from normalize import has_today
from reliability import checked_at, suspension, source_matrix
from ua_outages import now_kyiv

def main():
    now=now_kyiv()
    result=[]
    for region,op in OPS.items():
        if region in ("crimea","sevastopol"):
            continue
        data=read(region)
        age=round(now.timestamp()-checked_at(data)) if checked_at(data)>0 else None
        current=bool(data and has_today(data,now) and data.get("lastUpdateStatus",{}).get("ok") and not suspension(data) and age is not None and 0<=age<1800)
        result.append(dict(region=region,current=current,cached=data is not None,checked_age_seconds=age,
                           suspended=suspension(data),address_directory=op.lookup is not None,
                           sources=source_matrix(region,op,FEEDS,DTEK)))
    print(json.dumps(result,ensure_ascii=False,indent=2))

if __name__=="__main__":
    main()
