"""Read-only end-to-end Kyiv city/oblast fallback probe, metadata only."""
import asyncio,json,time
from datetime import datetime
import aiohttp
from normalize import KYIV
from feeds import fetch_mirror,constrain_groups
from data_engine import candidate_error
from reliability import status_summary
from adaptive_core import validate
from kyiv13 import REGIONS
from operator_monitor import error_code

async def probe(session,region):
    started=time.monotonic();now=datetime.now(KYIV);groups=REGIONS[region][1]
    out={"region":region}
    try:
        data=constrain_groups(await asyncio.wait_for(fetch_mirror(session,region,now),60),region,groups)
        now=datetime.now(KYIV);reason=validate(data,region,groups,now) or candidate_error(data,None,now)
        if reason:out.update(result="unavailable",reason=reason)
        else:
            data["checkedAt"]=int(now.timestamp())
            out.update(result="usable",source=data["source"],sourceOrigin=data["sourceOrigin"],publication=data["fact"]["update"],dataStatus=status_summary(data,groups,now))
    except Exception as exc:out.update(result="unavailable",reason=error_code(exc))
    out["elapsedMs"]=round((time.monotonic()-started)*1000)
    return out

async def main():
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=15),trust_env=True) as session:
        for job in asyncio.as_completed([probe(session,r) for r in REGIONS]):
            print(json.dumps(await job,ensure_ascii=False),flush=True)
if __name__=="__main__":asyncio.run(main())
